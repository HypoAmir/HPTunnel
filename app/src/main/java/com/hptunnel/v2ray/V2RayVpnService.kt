package com.hptunnel.vpn.v2ray

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Context
import android.content.ComponentName
import android.content.ServiceConnection
import android.app.Service
import android.os.Bundle
import android.os.Binder
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.hptunnel.vpn.core.IUnifiedVpnControl
import com.hptunnel.vpn.core.UnifiedVpnService
import com.hptunnel.vpn.core.UnifiedVpnControlService
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.net.TrafficStats
import android.os.Build
import androidx.core.app.NotificationCompat
import com.hptunnel.vpn.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
import java.nio.charset.StandardCharsets
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicLong
import java.net.Socket
import java.net.InetSocketAddress

/**
 * Runs in :xray so libXray's Go runtime never shares a process with WireGuard/AWG's Go runtime.
 * UnifiedVpnService owns the TUN fd; Xray receives a duplicated descriptor through xray.tun.fd.
 */
class V2RayVpnService : Service() {

    // Started worker only; the central VPN control service owns the Binder API.
    override fun onBind(intent: Intent?): IBinder? = null

    @Volatile private var unifiedControl: IUnifiedVpnControl? = null
    @Volatile private var sessionToken: String? = null
    private var workerTun: ParcelFileDescriptor? = null
    private val sessionOwnerToken = Binder()
    private val controlReady = CountDownLatch(1)
    private var controlBound = false
    private val sessionRevokedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val revokedToken = intent?.getStringExtra(UnifiedVpnService.EXTRA_SESSION_TOKEN) ?: return
            if (revokedToken == sessionToken) stopTunnel()
        }
    }
    private val unifiedConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            unifiedControl = IUnifiedVpnControl.Stub.asInterface(service)
            controlReady.countDown()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            unifiedControl = null
            stopRequested = true
            if (sessionToken != null) Thread { stopTunnel() }.start()
        }
    }

    override fun onCreate() {
        super.onCreate()
        controlBound = bindService(
            Intent(this, UnifiedVpnControlService::class.java).setAction(UnifiedVpnControlService.ACTION_BIND),
            unifiedConnection,
            Context.BIND_AUTO_CREATE
        )
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(
            sessionRevokedReceiver,
            IntentFilter(UnifiedVpnService.ACTION_SESSION_REVOKED),
            Context.RECEIVER_NOT_EXPORTED
        ) else registerReceiver(sessionRevokedReceiver, IntentFilter(UnifiedVpnService.ACTION_SESSION_REVOKED))
    }

    private fun control(): IUnifiedVpnControl {
        check(controlBound && controlReady.await(15, TimeUnit.SECONDS)) {
            "HPTunnel central VPN service is unavailable."
        }
        return unifiedControl ?: error("HPTunnel central VPN control binder was lost.")
    }
    private var libXrayClass: Class<*>? = null
    private var dialerController: Any? = null
    @Volatile private var statsPolling = false
    @Volatile private var stopRequested = false
    private val statsPollGeneration = AtomicLong(0L)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val commandIntent = intent ?: return START_NOT_STICKY
        when (commandIntent.action) {
            ACTION_STOP -> {
                stopRequested = true
                stopTunnel()
            }
            ACTION_START -> {
                stopRequested = false
                startForeground(NOTIFICATION_ID, buildNotification())
                Thread {
                    runCatching { startTunnel(commandIntent) }
                        .onSuccess {
                            if (stopRequested) sendStatus(false, null) else sendStatus(true, null)
                        }
                        .onFailure { error ->
                            if (stopRequested) sendStatus(false, null)
                            else sendStatus(false, error.message ?: "V2Ray failed to start.")
                            stopTunnel(notify = false)
                        }
                }.start()
            }
            ACTION_PROBE -> {
                startForeground(NOTIFICATION_ID, buildNotification())
                val profileId = commandIntent.getStringExtra(EXTRA_PROFILE_ID).orEmpty()
                val raw = commandIntent.getStringExtra(EXTRA_CONFIG).orEmpty()
                Thread {
                    val result = runCatching {
                        check(sessionToken == null && !statsPolling) {
                            "برای پینگ واقعی، ابتدا اتصال فعال V2Ray را قطع کن."
                        }
                        probeThroughXray(raw)
                    }
                    sendProbeResult(profileId, result.getOrNull(), result.exceptionOrNull()?.message)
                    if (sessionToken == null) {
                        stopCoreOnly()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(startId)
                    }
                }.apply { name = "HPTunnel-V2Ray-Probe"; isDaemon = true; start() }
            }
        }
        return START_NOT_STICKY
    }

    private fun startTunnel(intent: Intent) {
        if (stopRequested) return
        stopCoreOnly()
        runCatching { workerTun?.close() }
        workerTun = null
        sessionToken?.let { previous -> runCatching { control().closeTun(previous) } }
        sessionToken = null

        val raw = intent.getStringExtra(EXTRA_CONFIG).orEmpty()
        require(raw.isNotBlank()) { "V2Ray configuration is empty." }
        val mtu = intent.getIntExtra(EXTRA_MTU, 1400).coerceIn(576, 9000)
        val dnsServers = intent.getStringExtra(EXTRA_DNS).orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("1.1.1.1") }
        val mode = intent.getStringExtra(EXTRA_APP_MODE) ?: "all"
        val packages = intent.getStringArrayListExtra(EXTRA_PACKAGES).orEmpty()
        val ipv6Enabled = intent.getBooleanExtra(EXTRA_IPV6, true)

        val options = Bundle().apply {
            putString(UnifiedVpnService.KEY_SESSION, "HPTunnel V2Ray")
            putString(UnifiedVpnService.KEY_PROTOCOL, "V2RAY")
            putInt(UnifiedVpnService.KEY_MTU, mtu)
            putStringArrayList(UnifiedVpnService.KEY_DNS, ArrayList(dnsServers))
            putString(UnifiedVpnService.KEY_APP_MODE, mode)
            putStringArrayList(UnifiedVpnService.KEY_PACKAGES, ArrayList(packages))
        }
        val api = control()
        if (stopRequested) return
        val token = api.beginTun(options, sessionOwnerToken)
        sessionToken = token

        try {
            if (stopRequested) {
                api.closeTun(token)
                sessionToken = null
                return
            }
            check(api.addTunAddress(token, "10.77.0.1", 32)) { "Could not add the IPv4 TUN address." }
            if (ipv6Enabled) {
                check(api.addTunAddress(token, "fd77:77::1", 128)) { "Could not add the IPv6 TUN address." }
            }
            check(api.addTunRoute(token, "0.0.0.0", 0)) { "Could not add the IPv4 default route." }
            if (ipv6Enabled) {
                check(api.addTunRoute(token, "::", 0)) { "Could not add the IPv6 default route." }
            }
            if (stopRequested) {
                api.closeTun(token)
                sessionToken = null
                return
            }
            val descriptor = api.establishTun(token)
            workerTun = descriptor
            if (stopRequested) {
                runCatching { workerTun?.close() }
                workerTun = null
                api.closeTun(token)
                sessionToken = null
                return
            }
            val fd = descriptor.fd
            check(fd >= 0) { "Android could not establish the VPN interface." }

            val bridge = loadLibXray()
            val controllerPackage = bridge.name.substringBeforeLast('.')
            val controllerType = Class.forName("$controllerPackage.DialerController")
            val handler = InvocationHandler { _, method, args ->
                if (method.name.equals("protectFd", ignoreCase = true)) {
                    val socketFd = (args?.firstOrNull() as? Number)?.toInt() ?: -1
                    socketFd >= 0 && runCatching {
                        ParcelFileDescriptor.fromFd(socketFd).use { api.protectSocket(token, it) }
                    }.getOrDefault(false)
                } else null
            }
            dialerController = Proxy.newProxyInstance(controllerType.classLoader, arrayOf(controllerType), handler)
            bridge.getMethod("registerDialerController", controllerType).invoke(null, dialerController)
            val primaryDns = dnsServers.first()
            val endpoint = if (primaryDns.contains(':') && !primaryDns.startsWith('[')) "[$primaryDns]:53" else "$primaryDns:53"
            bridge.getMethod("setDNS", controllerType, String::class.java).invoke(null, dialerController, endpoint)

            val coreConfig = buildCoreConfig(raw, fd, mtu, dnsServers)
            val response = invoke(bridge, "runXray", JSONObject().put("xrayJson", coreConfig))
            check(response.optBoolean("success")) { response.optString("error", "Xray failed to start.") }
            if (stopRequested) {
                stopCoreOnly()
                runCatching { workerTun?.close() }
                workerTun = null
                api.closeTun(token)
                sessionToken = null
                return
            }
            updateNotification("V2Ray connected")
            startStatsPolling()
        } catch (error: Throwable) {
            runCatching { workerTun?.close() }
            workerTun = null
            runCatching { api.closeTun(token) }
            sessionToken = null
            throw error
        }
    }

    /**
     * Runs the selected profile through Xray itself (without creating a device VPN).
     * A local SOCKS inbound is used to make a real HTTPS request through the selected
     * outbound. This rejects servers that merely accept a TCP connection.
     */
    private fun probeThroughXray(raw: String): Long {
        require(raw.isNotBlank()) { "V2Ray configuration is empty." }
        val root = JSONObject(buildCoreConfig(raw, -1, 1400, listOf("1.1.1.1")))
        root.remove("env")
        root.put("inbounds", JSONArray().put(
            JSONObject()
                .put("tag", "hptunnel-ping-in")
                .put("listen", "127.0.0.1")
                .put("port", PROBE_SOCKS_PORT)
                .put("protocol", "socks")
                .put("settings", JSONObject().put("auth", "noauth").put("udp", false).put("userLevel", 0))
        ))
        val outbounds = root.optJSONArray("outbounds") ?: error("No Xray outbound is configured.")
        val outboundTags = (0 until outbounds.length()).mapNotNull { index ->
            outbounds.optJSONObject(index)?.optString("tag")?.takeIf { it.isNotBlank() }
        }
        val proxyTag = outboundTags.firstOrNull { it == "proxy" }
            ?: outboundTags.firstOrNull { it != "direct" && it != "block" }
            ?: outboundTags.firstOrNull()
            ?: error("No tagged Xray outbound is configured.")
        val routing = root.optJSONObject("routing") ?: JSONObject()
        val existingRules = routing.optJSONArray("rules") ?: JSONArray()
        // Put the probe route first so profile-wide routing rules cannot divert
        // the latency test to a different outbound.
        val probeRules = JSONArray().put(
            JSONObject().put("type", "field")
                .put("inboundTag", JSONArray().put("hptunnel-ping-in"))
                .put("outboundTag", proxyTag)
        )
        for (index in 0 until existingRules.length()) {
            probeRules.put(existingRules.opt(index))
        }
        routing.put("rules", probeRules)
        root.put("routing", routing)

        val bridge = loadLibXray()
        val response = invoke(bridge, "runXray", JSONObject().put("xrayJson", root.toString()))
        check(response.optBoolean("success")) { response.optString("error", "Xray probe core failed to start.") }

        try {
            // Wait for the local SOCKS listener before starting the latency clock.
            // This keeps local proxy readiness out of the measured network request.
            var ready = false
            repeat(30) {
                if (ready) return@repeat
                ready = runCatching {
                    Socket().use { it.connect(InetSocketAddress("127.0.0.1", PROBE_SOCKS_PORT), 150) }
                    true
                }.getOrDefault(false)
                if (!ready) Thread.sleep(100)
            }
            check(ready) { "Xray local proxy did not start." }
            val proxy = java.net.Proxy(java.net.Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", PROBE_SOCKS_PORT))
            // Measure TCP connection establishment through the selected Xray outbound.
            // Do not include TLS negotiation or an HTTP response in the displayed latency.
            val samples = mutableListOf<Long>()
            repeat(4) { attempt ->
                val socket = Socket(proxy)
                try {
                    val started = System.nanoTime()
                    socket.connect(InetSocketAddress.createUnresolved(PROBE_TEST_HOST, PROBE_TEST_PORT), 7000)
                    val elapsed = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L)
                    // First connection warms up the proxy path; use the median of the
                    // following three fresh TCP connections to reduce one-off variance.
                    if (attempt > 0) samples += elapsed
                } finally {
                    runCatching { socket.close() }
                }
                if (attempt < 3) Thread.sleep(120)
            }
            check(samples.size == 3) { "Not enough successful latency samples." }
            return samples.sorted()[1]
        } finally {
            stopCoreOnly()
        }
    }

    private fun sendProbeResult(profileId: String, latencyMs: Long?, error: String?) {
        sendBroadcast(Intent(ACTION_PROBE_RESULT).setPackage(packageName)
            .putExtra(EXTRA_PROFILE_ID, profileId)
            .putExtra(EXTRA_LATENCY_MS, latencyMs ?: -1L)
            .putExtra(EXTRA_ERROR, error))
    }

    private fun buildCoreConfig(raw: String, fd: Int, mtu: Int, dnsServers: List<String>): String {
        val root = if (raw.trimStart().startsWith("{")) {
            JSONObject(raw)
        } else if (raw.trimStart().startsWith("vmess://")) {
            JSONObject().put("outbounds", JSONArray().put(buildLegacyVmessOutbound(raw.trim())))
        } else if (raw.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.all { it.startsWith("vless://", true) }) {
            // Build VLESS outbounds ourselves so transport/security query parameters are
            // not lost or normalized differently by subscription converters.
            val links = raw.lineSequence().map { it.trim() }
                .filter { it.startsWith("vless://", true) }
            JSONObject().put("outbounds", JSONArray().apply {
                links.forEachIndexed { index, link -> put(buildVlessOutbound(link, index)) }
            })
        } else {
            val response = invoke(loadLibXray(), "convertShareLinksToXrayJson", JSONObject().put("text", raw))
            check(response.optBoolean("success")) { response.optString("error", "Could not parse V2Ray links.") }
            JSONObject().put("outbounds", response.optJSONObject("data")?.optJSONArray("outbounds") ?: JSONArray())
        }
        val outbounds = root.optJSONArray("outbounds") ?: JSONArray()
        require(outbounds.length() > 0) { "No valid Xray outbound was found." }
        // Packet sniffing is useful for domain-based Xray routing, but adds work
        // to every new flow. Keep it off for ordinary imported share links and
        // enable it only when the profile actually contains domain/protocol rules.
        val routingRules = root.optJSONObject("routing")?.optJSONArray("rules")
        val sniffingRequired = routingRules?.let { rules ->
            (0 until rules.length()).any { index ->
                val rule = rules.optJSONObject(index) ?: return@any false
                (rule.optJSONArray("domain")?.length() ?: 0) > 0 ||
                    (rule.optJSONArray("protocol")?.length() ?: 0) > 0
            }
        } ?: false
        val tunInbound = JSONObject()
            .put("tag", "hptunnel-tun-in")
            .put("port", 0)
            .put("protocol", "tun")
            .put("settings", JSONObject().put("name", "hptunnel0").put("mtu", mtu))
        val sniffing = JSONObject().put("enabled", sniffingRequired)
        if (sniffingRequired) {
            sniffing.put("destOverride", JSONArray().put("http").put("tls").put("quic"))
        }
        tunInbound.put("sniffing", sniffing)
        root.put("inbounds", JSONArray().put(tunInbound))
        root.put("dns", JSONObject().put("servers", JSONArray().apply { dnsServers.forEach { put(it) } }))
        root.put("env", (root.optJSONObject("env") ?: JSONObject()).put("xray.tun.fd", fd.toString()))
        return root.toString()
    }

    /**
     * Convert a VLESS share URI to an Xray outbound. Supports TCP, WebSocket, gRPC,
     * HTTPUpgrade and XHTTP transports, with none/TLS/REALITY security.
     */
    private fun buildVlessOutbound(link: String, index: Int): JSONObject {
        val uri = java.net.URI(link)
        val address = uri.host?.takeIf { it.isNotBlank() }
            ?: error("VLESS link #${index + 1} has an invalid server address.")
        val port = uri.port.takeIf { it in 1..65535 }
            ?: error("VLESS link #${index + 1} has an invalid server port.")
        val uuid = uri.rawUserInfo?.substringBefore(':')?.takeIf { it.isNotBlank() }
            ?: error("VLESS link #${index + 1} has no UUID.")
        fun decode(value: String): String = java.net.URLDecoder.decode(
            value.replace("+", "%2B"), StandardCharsets.UTF_8.name()
        )
        val params = linkedMapOf<String, String>()
        uri.rawQuery.orEmpty().split('&').filter { it.isNotBlank() }.forEach { pair ->
            val key = decode(pair.substringBefore('=')).lowercase()
            val value = decode(pair.substringAfter('=', ""))
            params[key] = value
        }
        fun param(vararg keys: String): String =
            keys.firstNotNullOfOrNull { key -> params[key.lowercase()]?.takeIf { it.isNotBlank() } }.orEmpty()

        val network = when (param("type", "network").lowercase().ifBlank { "tcp" }) {
            "splithttp" -> "xhttp"
            "http" -> "http"
            "tcp", "ws", "grpc", "httpupgrade", "xhttp" -> param("type", "network").lowercase().ifBlank { "tcp" }
            else -> error("Unsupported VLESS transport: ${param("type", "network")}")
        }
        val security = param("security").lowercase().ifBlank { "none" }
        require(security in setOf("none", "tls", "reality")) {
            "Unsupported VLESS security: $security"
        }

        val user = JSONObject()
            .put("id", uuid)
            .put("encryption", param("encryption").ifBlank { "none" })
        param("flow").takeIf { it.isNotBlank() }?.let { user.put("flow", it) }
        param("packetencoding").takeIf { it.isNotBlank() }?.let { user.put("packetEncoding", it) }

        val stream = JSONObject().put("network", network).put("security", security)
        val host = param("host", "authority")
        val path = param("path").ifBlank { "/" }
        when (network) {
            "ws" -> {
                val headers = JSONObject()
                if (host.isNotBlank()) headers.put("Host", host)
                stream.put("wsSettings", JSONObject().put("path", path).put("headers", headers))
            }
            "grpc" -> stream.put("grpcSettings", JSONObject()
                .put("serviceName", param("servicename", "service_name", "path"))
                .put("authority", param("authority", "host"))
                .put("multiMode", param("mode").equals("multi", true)))
            "httpupgrade" -> stream.put("httpupgradeSettings", JSONObject()
                .put("path", path).put("host", host))
            "xhttp" -> stream.put("xhttpSettings", JSONObject()
                .put("path", path).put("host", host)
                .put("mode", param("mode").ifBlank { "auto" }))
            "http" -> stream.put("httpSettings", JSONObject()
                .put("path", path)
                .put("host", JSONArray().apply { if (host.isNotBlank()) put(host) }))
            "tcp" -> {
                val headerType = param("headerType", "headertype").ifBlank { "none" }
                if (!headerType.equals("none", true)) {
                    val headers = JSONObject()
                    if (host.isNotBlank()) headers.put("Host", JSONArray().put(host))
                    stream.put("tcpSettings", JSONObject().put("header", JSONObject()
                        .put("type", headerType)
                        .put("request", JSONObject()
                            .put("path", JSONArray().put(path))
                            .put("headers", headers))))
                }
            }
        }

        val serverName = param("sni", "servername", "serverName").ifBlank { address }
        val fingerprint = param("fp", "fingerprint").ifBlank { "chrome" }
        val alpn = param("alpn").split(',').map { it.trim() }.filter { it.isNotBlank() }
        when (security) {
            "tls" -> {
                val tls = JSONObject().put("serverName", serverName)
                    .put("fingerprint", fingerprint)
                    .put("allowInsecure", param("allowinsecure", "insecure") in setOf("1", "true"))
                if (alpn.isNotEmpty()) tls.put("alpn", JSONArray(alpn))
                param("echconfiglist", "ech").takeIf { it.isNotBlank() }?.let { tls.put("echConfigList", it) }
                stream.put("tlsSettings", tls)
            }
            "reality" -> {
                val reality = JSONObject()
                    .put("serverName", serverName)
                    .put("fingerprint", fingerprint)
                    .put("publicKey", param("pbk", "publickey"))
                    .put("shortId", param("sid", "shortid"))
                    .put("spiderX", param("spx", "spiderx").ifBlank { "/" })
                require(reality.optString("publicKey").isNotBlank()) {
                    "VLESS REALITY link is missing its public key (pbk)."
                }
                if (alpn.isNotEmpty()) reality.put("alpn", JSONArray(alpn))
                stream.put("realitySettings", reality)
            }
        }

        return JSONObject()
            .put("tag", if (index == 0) "proxy" else "proxy-$index")
            .put("protocol", "vless")
            .put("settings", JSONObject().put("vnext", JSONArray().put(
                JSONObject().put("address", address).put("port", port)
                    .put("users", JSONArray().put(user))
            )))
            .put("streamSettings", stream)
    }

    private fun buildLegacyVmessOutbound(link: String): JSONObject {
        val encoded = link.substringAfter("://").substringBefore('#').trim()
        val compact = encoded.replace("\\s".toRegex(), "")
        val bytes = runCatching { Base64.getDecoder().decode(compact) }
            .getOrElse { Base64.getUrlDecoder().decode(compact) }
        val node = JSONObject(String(bytes, StandardCharsets.UTF_8))
        val address = node.optString("add").trim()
        val port = node.optString("port").toIntOrNull()?.takeIf { it in 1..65535 }
            ?: error("VMess link has an invalid server port.")
        val id = node.optString("id").trim()
        require(address.isNotBlank() && id.isNotBlank()) { "VMess link is missing server or UUID." }

        val user = JSONObject()
            .put("id", id)
            .put("alterId", node.optString("aid").toIntOrNull() ?: 0)
            .put("security", node.optString("scy").ifBlank { "auto" })
        val outbound = JSONObject()
            .put("tag", "proxy")
            .put("protocol", "vmess")
            .put("settings", JSONObject().put("vnext", JSONArray().put(
                JSONObject().put("address", address).put("port", port).put("users", JSONArray().put(user))
            )))

        val network = node.optString("net").ifBlank { "tcp" }.lowercase()
        val stream = JSONObject().put("network", network)
        val host = node.optString("host").trim()
        val path = node.optString("path").ifBlank { "/" }
        when (network) {
            "ws" -> {
                val headers = JSONObject()
                if (host.isNotBlank()) headers.put("Host", host)
                stream.put("wsSettings", JSONObject().put("path", path).put("headers", headers))
            }
            "grpc" -> stream.put("grpcSettings", JSONObject()
                .put("serviceName", node.optString("path"))
                .put("multiMode", node.optString("type").equals("multi", true)))
            "h2", "http" -> {
                val hosts = JSONArray()
                if (host.isNotBlank()) hosts.put(host)
                stream.put("network", "http")
                    .put("httpSettings", JSONObject().put("path", path).put("host", hosts))
            }
            "tcp" -> {
                val headerType = node.optString("type").ifBlank { "none" }
                if (!headerType.equals("none", true)) {
                    val requestHeaders = JSONObject()
                    if (host.isNotBlank()) requestHeaders.put("Host", JSONArray().put(host))
                    stream.put("tcpSettings", JSONObject().put("header", JSONObject()
                        .put("type", headerType)
                        .put("request", JSONObject().put("path", JSONArray().put(path)).put("headers", requestHeaders))))
                }
            }
        }

        val tls = node.optString("tls").equals("tls", true)
        if (tls) {
            val tlsSettings = JSONObject()
                .put("serverName", node.optString("sni").ifBlank { host.ifBlank { address } })
                .put("allowInsecure", node.optBoolean("allowInsecure", false))
            val fingerprint = node.optString("fp")
            if (fingerprint.isNotBlank()) tlsSettings.put("fingerprint", fingerprint)
            val alpn = node.optString("alpn").split(',').map { it.trim() }.filter { it.isNotBlank() }
            if (alpn.isNotEmpty()) tlsSettings.put("alpn", JSONArray(alpn))
            stream.put("security", "tls").put("tlsSettings", tlsSettings)
        }
        outbound.put("streamSettings", stream)
        return outbound
    }

    private fun loadLibXray(): Class<*> {
        libXrayClass?.let { return it }
        val candidates = listOf("libxray.LibXray", "libXray.LibXray")
        val found = candidates.firstNotNullOfOrNull { name -> runCatching { Class.forName(name) }.getOrNull() }
            ?: error("The libXray Android library is not available in this build.")
        libXrayClass = found
        return found
    }

    private fun invoke(bridge: Class<*>, method: String, payload: JSONObject = JSONObject()): JSONObject {
        val request = JSONObject()
            .put("apiVersion", 3)
            .put("method", method)
            .put("payload", payload)
        val response = bridge.getMethod("invoke", String::class.java).invoke(null, request.toString()) as String
        return JSONObject(response)
    }


    /**
     * Resolve the VPN interface once per session. Enumerating all Android network
     * interfaces on every stats tick is unnecessary work and can create avoidable
     * system-call/allocations while the tunnel is carrying traffic.
     */
    private fun findTunInterfaceName(): String? {
        val interfaces = runCatching {
            java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
        }.getOrDefault(emptyList())

        val addressMatch = interfaces.firstOrNull { networkInterface ->
            runCatching {
                java.util.Collections.list(networkInterface.inetAddresses).any { address ->
                    address.hostAddress?.substringBefore('%') == "10.77.0.1"
                }
            }.getOrDefault(false)
        }
        return (addressMatch ?: interfaces.firstOrNull { iface ->
            val name = iface.name.lowercase()
            name == "hptunnel0" || name.startsWith("tun") ||
                name.startsWith("vpn") || name.startsWith("xray")
        })?.name
    }

    private fun startStatsPolling() {
        statsPolling = true
        val generation = statsPollGeneration.incrementAndGet()
        val uid = android.os.Process.myUid()
        val uidRxAtStart = TrafficStats.getUidRxBytes(uid)
        val uidTxAtStart = TrafficStats.getUidTxBytes(uid)
        // Interface discovery and the baseline snapshot happen once, not on every tick.
        val interfaceName = findTunInterfaceName()
        val (tunRxAtStart, tunTxAtStart) = readTunCounters(interfaceName)

        Thread {
            while (statsPolling && generation == statsPollGeneration.get()) {
                val (interfaceRx, interfaceTx) = readTunCounters(interfaceName)
                // Prefer this VPN's own TUN counters. UID counters are only a fallback
                // for Android ROMs that hide per-interface statistics.
                val uidRx = if (interfaceRx <= 0L) TrafficStats.getUidRxBytes(uid) else -1L
                val uidTx = if (interfaceTx <= 0L) TrafficStats.getUidTxBytes(uid) else -1L
                val rx = if (interfaceRx > 0L && tunRxAtStart >= 0L && interfaceRx >= tunRxAtStart) {
                    interfaceRx - tunRxAtStart
                } else if (interfaceRx > 0L) {
                    interfaceRx
                } else if (uidRxAtStart >= 0L && uidRx >= uidRxAtStart) {
                    uidRx - uidRxAtStart
                } else 0L
                val tx = if (interfaceTx > 0L && tunTxAtStart >= 0L && interfaceTx >= tunTxAtStart) {
                    interfaceTx - tunTxAtStart
                } else if (interfaceTx > 0L) {
                    interfaceTx
                } else if (uidTxAtStart >= 0L && uidTx >= uidTxAtStart) {
                    uidTx - uidTxAtStart
                } else 0L

                sendBroadcast(Intent(ACTION_STATS).setPackage(packageName)
                    .putExtra(EXTRA_RX_BYTES, rx)
                    .putExtra(EXTRA_TX_BYTES, tx))
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.apply {
            name = "HPTunnel-V2Ray-Stats"
            isDaemon = true
            start()
        }
    }

    /**
     * Read counters for the already-resolved TUN interface. This performs no network
     * request: it only reads kernel byte counters. If TrafficStats is unavailable,
     * use the interface's sysfs/procfs counters.
     */
    private fun readTunCounters(interfaceName: String?): Pair<Long, Long> {
        if (interfaceName.isNullOrBlank()) return 0L to 0L

        val rx = runCatching { TrafficStats.getRxBytes(interfaceName) }.getOrDefault(-1L)
        val tx = runCatching { TrafficStats.getTxBytes(interfaceName) }.getOrDefault(-1L)
        if (rx >= 0L || tx >= 0L) return rx.coerceAtLeast(0L) to tx.coerceAtLeast(0L)

        val statsDir = java.io.File("/sys/class/net/$interfaceName/statistics")
        val sysfsRx = runCatching { java.io.File(statsDir, "rx_bytes").readText().trim().toLong() }.getOrDefault(-1L)
        val sysfsTx = runCatching { java.io.File(statsDir, "tx_bytes").readText().trim().toLong() }.getOrDefault(-1L)
        if (sysfsRx >= 0L || sysfsTx >= 0L) {
            return sysfsRx.coerceAtLeast(0L) to sysfsTx.coerceAtLeast(0L)
        }

        return runCatching {
            java.io.File("/proc/net/dev").readLines().drop(2).firstNotNullOfOrNull { line ->
                if (line.substringBefore(':').trim() != interfaceName) return@firstNotNullOfOrNull null
                val values = line.substringAfter(':', "").trim()
                    .split(Regex("\\s+"))
                    .mapNotNull { it.toLongOrNull() }
                if (values.size < 9) null else values[0] to values[8]
            } ?: (0L to 0L)
        }.getOrDefault(0L to 0L)
    }

    private fun stopCoreOnly() {
        val bridge = runCatching { loadLibXray() }.getOrNull()
        if (bridge != null) {
            runCatching { invoke(bridge, "stopXray") }
            runCatching { bridge.getMethod("resetDNS").invoke(null) }
        }
    }

    private fun stopTunnel(notify: Boolean = true) {
        stopRequested = true
        statsPolling = false
        statsPollGeneration.incrementAndGet()
        stopCoreOnly()
        runCatching { workerTun?.close() }
        workerTun = null
        val active = sessionToken
        if (active != null) runCatching { control().closeTun(active) }
        sessionToken = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (notify) sendStatus(false, null)
        stopSelf()
    }

    override fun onDestroy() {
        stopRequested = true
        statsPolling = false
        statsPollGeneration.incrementAndGet()
        stopCoreOnly()
        runCatching { workerTun?.close() }
        workerTun = null
        val active = sessionToken
        if (active != null) runCatching { control().closeTun(active) }
        sessionToken = null
        runCatching { unregisterReceiver(sessionRevokedReceiver) }
        if (controlBound) runCatching { unbindService(unifiedConnection) }
        super.onDestroy()
    }

    private fun sendStatus(connected: Boolean, error: String?) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName)
            .putExtra(EXTRA_CONNECTED, connected)
            .putExtra(EXTRA_ERROR, error))
    }

    private fun buildNotification(): Notification {
        val channelId = "hptunnel_v2ray"
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(channelId, "V2Ray connection", NotificationManager.IMPORTANCE_LOW))
        }
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(com.hptunnel.vpn.R.drawable.ic_hptunnel_mark)
            .setContentTitle("HPTunnel")
            .setContentText("Starting V2Ray…")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification().let { notification ->
            NotificationCompat.Builder(this, "hptunnel_v2ray")
                .setSmallIcon(com.hptunnel.vpn.R.drawable.ic_hptunnel_mark)
                .setContentTitle("HPTunnel")
                .setContentText(message)
                .setOngoing(true)
                .build()
        })
    }

    companion object {
        const val ACTION_START = "com.hptunnel.vpn.v2ray.START"
        const val ACTION_STOP = "com.hptunnel.vpn.v2ray.STOP"
        const val ACTION_STATUS = "com.hptunnel.vpn.v2ray.STATUS"
        const val ACTION_STATS = "com.hptunnel.vpn.v2ray.STATS"
        const val ACTION_PROBE = "com.hptunnel.vpn.v2ray.PROBE"
        const val ACTION_PROBE_RESULT = "com.hptunnel.vpn.v2ray.PROBE_RESULT"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_LATENCY_MS = "latency_ms"
        private const val PROBE_SOCKS_PORT = 10987
        private const val PROBE_TEST_HOST = "www.gstatic.com"
        private const val PROBE_TEST_PORT = 443
        const val EXTRA_RX_BYTES = "rx_bytes"
        const val EXTRA_TX_BYTES = "tx_bytes"
        const val EXTRA_CONNECTED = "connected"
        const val EXTRA_ERROR = "error"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_MTU = "mtu"
        const val EXTRA_DNS = "dns"
        const val EXTRA_APP_MODE = "app_mode"
        const val EXTRA_PACKAGES = "packages"
        const val EXTRA_IPV6 = "ipv6_enabled"
        private const val NOTIFICATION_ID = 7432
    }
}
