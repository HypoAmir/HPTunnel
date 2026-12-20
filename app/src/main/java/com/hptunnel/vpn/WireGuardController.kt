package com.hptunnel.vpn

import android.content.ComponentName
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Binder
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.hptunnel.vpn.core.IUnifiedVpnControl
import com.hptunnel.vpn.core.UnifiedVpnService
import com.hptunnel.vpn.core.UnifiedVpnControlService
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class TunnelStats(val rxBytes: Long, val txBytes: Long, val lastHandshakeMillis: Long?)

private data class NativeTunnelProfile(
    val userspaceConfig: String,
    val addresses: List<Pair<String, Int>>,
    val dnsServers: List<String>,
    val searchDomains: List<String>,
    val mtu: Int,
    val allowedRoutes: List<Pair<String, Int>>,
    val hasDefaultRoute: Boolean,
    val peerCount: Int,
    val includedApplications: Set<String>,
    val excludedApplications: Set<String>
)

/**
 * WireGuard and AmneziaWG protocol adapters that run inside the unified HPTunnel
 * runtime. The central UnifiedVpnService owns the only Android TUN; native Go
 * receives a duplicated descriptor and its sockets are protected through Binder.
 */
class WireGuardController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()
    // The central VPN owner closes this session automatically if this controller process dies.
    private val sessionOwnerToken = Binder()

    // Constructors load the official native libraries. We intentionally do not call
    // either backend's setState(), because that path creates its own VpnService/TUN.
    private val wgLibraryLoader by lazy { com.wireguard.android.backend.GoBackend(appContext) }
    private val awgLibraryLoader by lazy { org.amnezia.awg.backend.GoBackend(appContext) }

    private val controlLock = Any()
    @Volatile private var unifiedControl: IUnifiedVpnControl? = null
    @Volatile private var sessionToken: String? = null
    private var controlBound = false
    private var controlReady = CountDownLatch(1)
    private var revocationReceiverRegistered = false

    private val revocationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val revokedToken = intent?.getStringExtra(UnifiedVpnService.EXTRA_SESSION_TOKEN) ?: return
            if (revokedToken == sessionToken) scope.launch { lifecycleMutex.withLock { disconnectInternal() } }
        }
    }

    private val unifiedConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            unifiedControl = IUnifiedVpnControl.Stub.asInterface(service)
            controlReady.countDown()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            unifiedControl = null
            if (activeHandle >= 0 || sessionToken != null) {
                scope.launch { lifecycleMutex.withLock { disconnectInternal() } }
            }
        }
    }

    @Volatile private var activeFamily: AmneziaConfig.Family? = null
    @Volatile private var activeHandle: Int = -1

    private fun control(): IUnifiedVpnControl {
        registerRevocationReceiver()
        val ready = synchronized(controlLock) {
            unifiedControl?.let { return it }
            if (!controlBound) {
                controlReady = CountDownLatch(1)
                controlBound = appContext.bindService(
                    Intent(appContext, UnifiedVpnControlService::class.java).setAction(UnifiedVpnControlService.ACTION_BIND),
                    unifiedConnection,
                    Context.BIND_AUTO_CREATE
                )
                check(controlBound) { "Could not bind to HPTunnel's central VPN service." }
            }
            controlReady
        }
        check(ready.await(15, TimeUnit.SECONDS)) { "HPTunnel's central VPN service did not become ready." }
        return unifiedControl ?: error("HPTunnel's central VPN control connection was lost.")
    }

    private fun registerRevocationReceiver() {
        synchronized(controlLock) {
            if (revocationReceiverRegistered) return
            val filter = IntentFilter(UnifiedVpnService.ACTION_SESSION_REVOKED)
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(revocationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(revocationReceiver, filter)
            }
            revocationReceiverRegistered = true
        }
    }

    private fun releaseControl() {
        synchronized(controlLock) {
            if (revocationReceiverRegistered) {
                runCatching { appContext.unregisterReceiver(revocationReceiver) }
                revocationReceiverRegistered = false
            }
            if (controlBound) runCatching { appContext.unbindService(unifiedConnection) }
            controlBound = false
            unifiedControl = null
            controlReady = CountDownLatch(1)
        }
    }

    fun connect(
        configText: String,
        protocol: TunnelProtocol = TunnelProtocol.AUTO,
        options: TunnelOptions = TunnelOptions(),
        onResult: (Result<Unit>) -> Unit
    ) {
        scope.launch {
            val result = lifecycleMutex.withLock {
                runCatching {
                val effectiveConfig = applyTunnelOptions(configText, options)
                require(effectiveConfig.contains("[Interface]") && effectiveConfig.contains("[Peer]")) {
                    "This does not look like a WireGuard/AmneziaWG configuration."
                }
                val family = AmneziaConfig.resolve(effectiveConfig, protocol)

                disconnectInternal()

                val profile = when (family) {
                    AmneziaConfig.Family.WIREGUARD -> {
                        wgLibraryLoader
                        val config = com.wireguard.config.Config.parse(
                            ByteArrayInputStream(effectiveConfig.toByteArray(Charsets.UTF_8))
                        )
                        awaitWireGuardEndpoints(config.getPeers())
                        NativeTunnelProfile(
                            userspaceConfig = config.toWgUserspaceString(),
                            addresses = config.getInterface().getAddresses().map { it.getAddress().hostAddress to it.getMask() },
                            dnsServers = config.getInterface().getDnsServers().map { it.hostAddress },
                            searchDomains = config.getInterface().getDnsSearchDomains().toList(),
                            mtu = config.getInterface().getMtu().orElse(1280),
                            allowedRoutes = config.getPeers().flatMap { peer -> peer.getAllowedIps().map { it.getAddress().hostAddress to it.getMask() } },
                            hasDefaultRoute = config.getPeers().any { peer -> peer.getAllowedIps().any { it.getMask() == 0 } },
                            peerCount = config.getPeers().size,
                            includedApplications = config.getInterface().getIncludedApplications().toSet(),
                            excludedApplications = config.getInterface().getExcludedApplications().toSet()
                        )
                    }
                    AmneziaConfig.Family.AMNEZIAWG -> {
                        awgLibraryLoader
                        val config = try {
                            org.amnezia.awg.config.Config.parse(
                                ByteArrayInputStream(effectiveConfig.toByteArray(Charsets.UTF_8))
                            )
                        } catch (error: org.amnezia.awg.config.BadConfigException) {
                            throw IllegalArgumentException(describeAwgConfigError(error), error)
                        }
                        awaitAmneziaEndpoints(config.getPeers())
                        NativeTunnelProfile(
                            userspaceConfig = config.toAwgUserspaceString(),
                            addresses = config.getInterface().getAddresses().map { it.getAddress().hostAddress to it.getMask() },
                            dnsServers = config.getInterface().getDnsServers().map { it.hostAddress },
                            searchDomains = config.getInterface().getDnsSearchDomains().toList(),
                            mtu = config.getInterface().getMtu().orElse(1280),
                            allowedRoutes = config.getPeers().flatMap { peer -> peer.getAllowedIps().map { it.getAddress().hostAddress to it.getMask() } },
                            hasDefaultRoute = config.getPeers().any { peer -> peer.getAllowedIps().any { it.getMask() == 0 } },
                            peerCount = config.getPeers().size,
                            includedApplications = config.getInterface().getIncludedApplications().toSet(),
                            excludedApplications = config.getInterface().getExcludedApplications().toSet()
                        )
                    }
                }

                val api = control()
                val appMode = when {
                    profile.includedApplications.isNotEmpty() -> UnifiedVpnService.APP_MODE_INCLUDE
                    profile.excludedApplications.isNotEmpty() -> UnifiedVpnService.APP_MODE_EXCLUDE
                    else -> UnifiedVpnService.APP_MODE_ALL
                }
                require(profile.includedApplications.isEmpty() || profile.excludedApplications.isEmpty()) {
                    "A tunnel cannot include and exclude applications at the same time."
                }
                val packages = when (appMode) {
                    UnifiedVpnService.APP_MODE_INCLUDE -> profile.includedApplications
                    UnifiedVpnService.APP_MODE_EXCLUDE -> profile.excludedApplications
                    else -> emptySet()
                }
                val builderOptions = Bundle().apply {
                    putString(UnifiedVpnService.KEY_SESSION, "HPTunnel")
                    putString(UnifiedVpnService.KEY_PROTOCOL, family.name)
                    putInt(UnifiedVpnService.KEY_MTU, profile.mtu.coerceIn(576, 9000))
                    putStringArrayList(UnifiedVpnService.KEY_DNS, ArrayList(profile.dnsServers))
                    putString(UnifiedVpnService.KEY_APP_MODE, appMode)
                    putStringArrayList(UnifiedVpnService.KEY_PACKAGES, ArrayList(packages))
                    putBoolean(UnifiedVpnService.KEY_METERED, false)
                }
                val token = api.beginTun(builderOptions, sessionOwnerToken)
                sessionToken = token

                try {
                    profile.addresses.forEach { (address, prefix) ->
                        check(api.addTunAddress(token, address, prefix)) { "Could not add tunnel address $address/$prefix." }
                    }
                    profile.searchDomains.forEach { domain ->
                        check(api.addTunSearchDomain(token, domain)) { "Could not add DNS search domain." }
                    }
                    profile.allowedRoutes.forEach { (address, prefix) ->
                        check(api.addTunRoute(token, address, prefix)) { "Could not add route $address/$prefix." }
                    }
                    if (!(profile.hasDefaultRoute && profile.peerCount == 1)) {
                        check(api.allowTunFamily(token, android.system.OsConstants.AF_INET))
                        check(api.allowTunFamily(token, android.system.OsConstants.AF_INET6))
                    }
                    check(api.setTunMtu(token, profile.mtu.coerceIn(576, 9000)))
                    check(api.setTunBlocking(token, true))

                    val tunDescriptor = api.establishTun(token)
                    if (unifiedControl == null) {
                        runCatching { tunDescriptor.close() }
                        error("Central VPN control disconnected during TUN setup.")
                    }
                    val tunFd = tunDescriptor.detachFd()
                    val handle = try {
                        nativeTurnOn(family, tunFd, profile.userspaceConfig)
                    } catch (error: Throwable) {
                        runCatching { ParcelFileDescriptor.adoptFd(tunFd).close() }
                        throw error
                    }
                    if (handle < 0) {
                        runCatching { ParcelFileDescriptor.adoptFd(tunFd).close() }
                        throw IllegalStateException("$family native engine failed to start (code $handle).")
                    }
                    if (unifiedControl == null) {
                        runCatching { nativeTurnOff(family, handle) }
                        throw IllegalStateException("Central VPN control disconnected during native startup.")
                    }

                    activeHandle = handle
                    activeFamily = family
                    listOf(false, true).forEach { ipv6 ->
                        val socketFd = nativeSocket(family, handle, ipv6)
                        if (socketFd >= 0) {
                            val protected = ParcelFileDescriptor.fromFd(socketFd).use {
                                api.protectSocket(token, it)
                            }
                            check(protected) {
                                "Android could not exclude the ${if (ipv6) "IPv6" else "IPv4"} tunnel transport socket from the VPN. The connection was stopped to prevent a routing loop."
                            }
                        }
                    }
                } catch (error: Throwable) {
                    runCatching { api.closeTun(token) }
                    sessionToken = null
                    releaseControl()
                    throw error
                }
                }.onFailure {
                    runCatching { disconnectInternal() }
                }
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    private fun awaitWireGuardEndpoints(peers: Iterable<com.wireguard.config.Peer>) {
        repeat(10) { attempt ->
            val unresolved = peers.mapNotNull { it.getEndpoint().orElse(null) }
                .firstOrNull { it.getResolved().orElse(null) == null }
            if (unresolved == null) return
            if (attempt == 9) throw IllegalStateException(
                "Could not resolve VPN endpoint: ${unresolved.getHost()}"
            )
            Thread.sleep(1000)
        }
    }

    private fun awaitAmneziaEndpoints(peers: Iterable<org.amnezia.awg.config.Peer>) {
        repeat(10) { attempt ->
            val unresolved = peers.mapNotNull { it.getEndpoint().orElse(null) }
                .firstOrNull { it.getResolved().orElse(null) == null }
            if (unresolved == null) return
            if (attempt == 9) throw IllegalStateException(
                "Could not resolve VPN endpoint: ${unresolved.getHost()}"
            )
            Thread.sleep(1000)
        }
    }

    private fun nativeTurnOn(family: AmneziaConfig.Family, fd: Int, config: String): Int =
        when (family) {
            AmneziaConfig.Family.WIREGUARD ->
                invokeWireGuardNative("wgTurnOn", arrayOf(String::class.java, Int::class.javaPrimitiveType!!, String::class.java),
                    "hptunnel", fd, config) as Int
            AmneziaConfig.Family.AMNEZIAWG ->
                invokeAmneziaNative("awgTurnOn", arrayOf(String::class.java, Int::class.javaPrimitiveType!!, String::class.java),
                    "hptunnel", fd, config) as Int
        }

    private fun nativeTurnOff(family: AmneziaConfig.Family, handle: Int) {
        when (family) {
            AmneziaConfig.Family.WIREGUARD ->
                invokeWireGuardNative("wgTurnOff", arrayOf(Int::class.javaPrimitiveType!!), handle)
            AmneziaConfig.Family.AMNEZIAWG ->
                invokeAmneziaNative("awgTurnOff", arrayOf(Int::class.javaPrimitiveType!!), handle)
        }
    }

    private fun nativeSocket(family: AmneziaConfig.Family, handle: Int, ipv6: Boolean): Int =
        when (family) {
            AmneziaConfig.Family.WIREGUARD ->
                (invokeWireGuardNative(if (ipv6) "wgGetSocketV6" else "wgGetSocketV4",
                    arrayOf(Int::class.javaPrimitiveType!!), handle) as Number).toInt()
            AmneziaConfig.Family.AMNEZIAWG ->
                (invokeAmneziaNative(if (ipv6) "awgGetSocketV6" else "awgGetSocketV4",
                    arrayOf(Int::class.javaPrimitiveType!!), handle) as Number).toInt()
        }

    private fun nativeConfig(family: AmneziaConfig.Family, handle: Int): String? =
        when (family) {
            AmneziaConfig.Family.WIREGUARD ->
                invokeWireGuardNative("wgGetConfig", arrayOf(Int::class.javaPrimitiveType!!), handle) as? String
            AmneziaConfig.Family.AMNEZIAWG ->
                invokeAmneziaNative("awgGetConfig", arrayOf(Int::class.javaPrimitiveType!!), handle) as? String
        }

    private fun invokeWireGuardNative(name: String, parameterTypes: Array<Class<*>>, vararg args: Any?): Any? {
        val method = com.wireguard.android.backend.GoBackend::class.java.getDeclaredMethod(name, *parameterTypes)
        method.isAccessible = true
        return method.invoke(null, *args)
    }

    private fun invokeAmneziaNative(name: String, parameterTypes: Array<Class<*>>, vararg args: Any?): Any? {
        val method = org.amnezia.awg.GoBackend::class.java.getMethod(name, *parameterTypes)
        return method.invoke(null, *args)
    }

    private fun parseNativeStats(raw: String): TunnelStats {
        var rx = 0L
        var tx = 0L
        var handshakeSeconds = 0L
        var latestHandshake = 0L
        raw.lineSequence().forEach { line ->
            when {
                line.startsWith("rx_bytes=") -> rx += line.substringAfter('=').toLongOrNull() ?: 0L
                line.startsWith("tx_bytes=") -> tx += line.substringAfter('=').toLongOrNull() ?: 0L
                line.startsWith("last_handshake_time_sec=") ->
                    handshakeSeconds = line.substringAfter('=').toLongOrNull() ?: 0L
                line.startsWith("last_handshake_time_nsec=") -> {
                    val nanos = line.substringAfter('=').toLongOrNull() ?: 0L
                    latestHandshake = maxOf(latestHandshake, handshakeSeconds * 1000L + nanos / 1_000_000L)
                }
            }
        }
        return TunnelStats(rx, tx, latestHandshake.takeIf { it > 0L })
    }

    fun disconnect(onResult: (Result<Unit>) -> Unit) {
        scope.launch {
            val result = lifecycleMutex.withLock { runCatching { disconnectInternal() } }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    private fun disconnectInternal() {
        val family = activeFamily
        val handle = activeHandle
        activeFamily = null
        activeHandle = -1
        if (family != null && handle >= 0) runCatching { nativeTurnOff(family, handle) }

        val token = sessionToken
        sessionToken = null
        if (token != null) runCatching { unifiedControl?.closeTun(token) }
        releaseControl()
    }

    fun readStats(onResult: (Result<TunnelStats>) -> Unit) {
        scope.launch {
            val result = lifecycleMutex.withLock {
                runCatching {
                val family = activeFamily ?: error("Tunnel is not connected")
                val handle = activeHandle.takeIf { it >= 0 } ?: error("Tunnel is not connected")
                val raw = nativeConfig(family, handle) ?: error("Could not read native tunnel statistics.")
                parseNativeStats(raw)
                }
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    /** Currently active protocol family, or null if disconnected. */
    fun activeProtocol(): AmneziaConfig.Family? = activeFamily

    private fun applyTunnelOptions(configText: String, options: TunnelOptions): String {
        val start = configText.indexOf("[Interface]", ignoreCase = true)
        require(start >= 0) { "Missing [Interface] section." }
        val next = Regex("(?m)^\\s*\\[[^]]+\\]").find(configText, start + "[Interface]".length)
        val end = next?.range?.first ?: configText.length
        val block = configText.substring(start, end)
        val dns = options.dnsServers.split(',', ';', '\n')
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val lines = block.lines().filterNot { line ->
            val key = line.substringBefore("=", "").trim().lowercase()
            key == "includedapplications" || key == "excludedapplications" ||
                (key == "dns" && dns.isNotEmpty()) ||
                (key == "mtu" && options.mtu != null)
        }.toMutableList()
        if (dns.isNotEmpty()) lines += "DNS = " + dns.joinToString(", ")
        options.mtu?.let { lines += "MTU = $it" }

        when {
            options.includedApplications.isNotEmpty() ->
                lines += "IncludedApplications = " + options.includedApplications.sorted().joinToString(", ")
            options.excludedApplications.isNotEmpty() ->
                lines += "ExcludedApplications = " + options.excludedApplications.sorted().joinToString(", ")
        }

        val replacement = lines.joinToString("\n").trimEnd() + "\n"
        return configText.substring(0, start) + replacement + configText.substring(end)
    }

    private fun describeAwgConfigError(error: org.amnezia.awg.config.BadConfigException): String {
        val section = error.section.getName()
        val locationName = error.location.getName()
        val rawText = error.text?.toString()?.trim().orEmpty()
        val safeKey = rawText.substringBefore('=', rawText)
            .trim()
            .takeIf { it.isNotEmpty() && it.length <= 48 && it.none(Char::isWhitespace) }
        val location = locationName.ifBlank { safeKey ?: "configuration" }
        val reason = error.reason.name.replace('_', ' ').lowercase()
        return "Invalid AmneziaWG config: $section / $location ($reason)."
    }
}
