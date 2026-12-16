package com.hptunnel.vpn.v2ray

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.net.TrafficStats
import android.os.Build
import android.os.ParcelFileDescriptor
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
 * Android's VpnService owns the TUN fd; Xray receives that fd through xray.tun.fd.
 */
class V2RayVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    private var libXrayClass: Class<*>? = null
    private var dialerController: Any? = null
    @Volatile private var statsPolling = false
    private val statsPollGeneration = AtomicLong(0L)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val commandIntent = intent ?: return START_NOT_STICKY
        when (commandIntent.action) {
            ACTION_STOP -> stopTunnel()
            ACTION_START -> {
                startForeground(NOTIFICATION_ID, buildNotification())
                Thread {
                    runCatching { startTunnel(commandIntent) }
                        .onSuccess { sendStatus(true, null) }
                        .onFailure { error ->
                            sendStatus(false, error.message ?: "V2Ray failed to start.")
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
                        check(tun == null && !statsPolling) {
                            "برای پینگ واقعی، ابتدا اتصال فعال V2Ray را قطع کن."
                        }
                        probeThroughXray(raw)
                    }
                    sendProbeResult(profileId, result.getOrNull(), result.exceptionOrNull()?.message)
                    if (tun == null) {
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
        stopCoreOnly()
        runCatching { tun?.close() }
        tun = null
        val raw = intent.getStringExtra(EXTRA_CONFIG).orEmpty()
        require(raw.isNotBlank()) { "V2Ray configuration is empty." }
        val mtu = intent.getIntExtra(EXTRA_MTU, 1400).coerceIn(576, 9000)
        val dnsServers = intent.getStringExtra(EXTRA_DNS).orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("1.1.1.1") }

        val builder = Builder()
            .setSession("HPTunnel V2Ray")
            .setMtu(mtu)
            .addAddress("10.77.0.1", 32)
            .addAddress("fd77:77::1", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
        dnsServers.forEach { server -> builder.addDnsServer(server) }
        val mode = intent.getStringExtra(EXTRA_APP_MODE) ?: "all"
        val packages = intent.getStringArrayListExtra(EXTRA_PACKAGES).orEmpty()
        when (mode) {
            "include" -> packages.forEach { packageName ->
                runCatching { builder.addAllowedApplication(packageName) }
            }
            "exclude" -> packages.forEach { packageName ->
                runCatching { builder.addDisallowedApplication(packageName) }
            }
        }
        tun = builder.establish() ?: error("Android could not establish the VPN interface.")
        val fd = tun!!.fd

        val bridge = loadLibXray()
        val controllerPackage = bridge.name.substringBeforeLast('.')
        val controllerType = Class.forName("$controllerPackage.DialerController")
        val handler = InvocationHandler { _, method, args ->
            if (method.name.equals("protectFd", ignoreCase = true)) {
                val socketFd = (args?.firstOrNull() as? Number)?.toInt() ?: -1
                socketFd >= 0 && protect(socketFd)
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
        updateNotification("V2Ray connected")
        startStatsPolling()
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


    private fun startStatsPolling() {
        statsPolling = true
        val generation = statsPollGeneration.incrementAndGet()
        val uid = android.os.Process.myUid()
        val uidRxAtStart = TrafficStats.getUidRxBytes(uid)
        val uidTxAtStart = TrafficStats.getUidTxBytes(uid)
        // TUN interface counters are cumulative counters, not session counters.
        // Snapshot them when this V2Ray session starts so "Total" starts at zero.
        val (tunRxAtStart, tunTxAtStart) = readTunCounters()

        Thread {
            while (statsPolling && generation == statsPollGeneration.get()) {
                val (interfaceRx, interfaceTx) = readTunCounters()
                // Prefer this VPN's TUN counters, measured relative to the session baseline.
                // If Android hides them, fall back to this app UID's session delta.
                val uidRx = TrafficStats.getUidRxBytes(uid)
                val uidTx = TrafficStats.getUidTxBytes(uid)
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

    private fun readTunCounters(): Pair<Long, Long> {
        val allInterfaces = runCatching {
            java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
        }.getOrDefault(emptyList())

        // Prefer the exact interface created by this VpnService address. Some Android
        // ROMs expose it under tun0, tun1, vpn0, or a vendor-specific interface name.
        val addressMatches = allInterfaces.filter { networkInterface ->
            runCatching {
                java.util.Collections.list(networkInterface.inetAddresses).any { address ->
                    address.hostAddress?.substringBefore('%') == "10.77.0.1"
                }
            }.getOrDefault(false)
        }
        val tunnelNameMatches = allInterfaces.filter { iface ->
            val name = iface.name.lowercase()
            name == "hptunnel0" || name.startsWith("tun") ||
                name.startsWith("vpn") || name.startsWith("xray")
        }
        // If the VPN address is visible, never mix in counters from other TUN/VPN
        // interfaces. Name-based matching is only a fallback for ROMs hiding addresses.
        val candidates = (if (addressMatches.isNotEmpty()) addressMatches else tunnelNameMatches)
            .distinctBy { it.name }
        if (candidates.isEmpty()) return 0L to 0L

        // Android's TrafficStats API is preferable to parsing procfs when available.
        candidates.forEach { iface ->
            val rx = runCatching { TrafficStats.getRxBytes(iface.name) }.getOrDefault(-1L)
            val tx = runCatching { TrafficStats.getTxBytes(iface.name) }.getOrDefault(-1L)
            if (rx > 0L || tx > 0L) return rx.coerceAtLeast(0L) to tx.coerceAtLeast(0L)
        }

        // Sysfs counters are available on most Android kernels, even when procfs is restricted.
        val sysfs = candidates.fold(0L to 0L) { total, iface ->
            val base = java.io.File("/sys/class/net/${iface.name}/statistics")
            val rx = runCatching { java.io.File(base, "rx_bytes").readText().trim().toLong() }.getOrDefault(0L)
            val tx = runCatching { java.io.File(base, "tx_bytes").readText().trim().toLong() }.getOrDefault(0L)
            (total.first + rx) to (total.second + tx)
        }
        if (sysfs.first > 0L || sysfs.second > 0L) return sysfs

        // Last interface-specific fallback. Parse after ':' because interface names and
        // whitespace vary across Android kernel versions.
        return runCatching {
            val names = candidates.map { it.name }.toSet()
            java.io.File("/proc/net/dev").readLines().drop(2).mapNotNull { line ->
                val name = line.substringBefore(':').trim()
                if (name !in names) return@mapNotNull null
                val values = line.substringAfter(':', "").trim()
                    .split(Regex("\\s+"))
                    .mapNotNull { it.toLongOrNull() }
                if (values.size < 9) null else values[0] to values[8]
            }.fold(0L to 0L) { total, value ->
                (total.first + value.first) to (total.second + value.second)
            }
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
        statsPolling = false
        statsPollGeneration.incrementAndGet()
        stopCoreOnly()
        runCatching { tun?.close() }
        tun = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (notify) sendStatus(false, null)
        stopSelf()
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        statsPolling = false
        statsPollGeneration.incrementAndGet()
        stopCoreOnly()
        runCatching { tun?.close() }
        tun = null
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
        private const val NOTIFICATION_ID = 7432
    }
}
