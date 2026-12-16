package com.hptunnel.vpn

import android.content.Context
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TunnelStats(val rxBytes: Long, val txBytes: Long, val lastHandshakeMillis: Long?)

/**
 * Dual-backend controller:
 * - Standard WireGuard configs use the official WireGuard backend.
 * - AmneziaWG configs use the embedded AmneziaWG backend.
 * - AUTO detects explicit AmneziaWG parameters; saved overrides can force a family.
 */
class WireGuardController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val wgBackend: com.wireguard.android.backend.Backend by lazy {
        com.wireguard.android.backend.GoBackend(appContext)
    }

    // The AmneziaWG library version bundled in this project exposes a Context-only constructor.
    private val awgBackend: org.amnezia.awg.backend.Backend by lazy {
        org.amnezia.awg.backend.GoBackend(appContext)
    }

    private val wgTunnel = object : com.wireguard.android.backend.Tunnel {
        override fun getName(): String = "hptunnel"
        override fun onStateChange(newState: com.wireguard.android.backend.Tunnel.State) {}
    }

    // This version of the AWG Tunnel interface only requires these two methods.
    private val awgTunnel = object : org.amnezia.awg.backend.Tunnel {
        override fun getName(): String = "hptunnel"
        override fun onStateChange(newState: org.amnezia.awg.backend.Tunnel.State) {}
    }

    @Volatile private var activeFamily: AmneziaConfig.Family? = null

    fun connect(
        configText: String,
        protocol: TunnelProtocol = TunnelProtocol.AUTO,
        options: TunnelOptions = TunnelOptions(),
        onResult: (Result<Unit>) -> Unit
    ) {
        scope.launch {
            val result = runCatching {
                val effectiveConfig = applyTunnelOptions(configText, options)
                require(effectiveConfig.contains("[Interface]") && effectiveConfig.contains("[Peer]")) {
                    "This does not look like a WireGuard/AmneziaWG configuration."
                }
                val family = AmneziaConfig.resolve(effectiveConfig, protocol)

                // Bring down any previous tunnel first.
                disconnectInternal()

                when (family) {
                    AmneziaConfig.Family.AMNEZIAWG -> {
                        val config = try {
                            org.amnezia.awg.config.Config.parse(
                                ByteArrayInputStream(effectiveConfig.toByteArray(Charsets.UTF_8))
                            )
                        } catch (e: org.amnezia.awg.config.BadConfigException) {
                            activeFamily = null
                            throw IllegalArgumentException(describeAwgConfigError(e), e)
                        } catch (e: Exception) {
                            activeFamily = null
                            throw IllegalArgumentException(
                                "AmneziaWG config parsing failed (${e.javaClass.simpleName}).", e
                            )
                        }

                        try {
                            awgBackend.setState(
                                awgTunnel,
                                org.amnezia.awg.backend.Tunnel.State.UP,
                                config
                            )
                            activeFamily = AmneziaConfig.Family.AMNEZIAWG
                        } catch (e: Exception) {
                            activeFamily = null
                            throw IllegalStateException(
                                "AmneziaWG engine start failed: ${e.message ?: e.javaClass.simpleName}", e
                            )
                        }
                    }

                    AmneziaConfig.Family.WIREGUARD -> {
                        try {
                            val config = com.wireguard.config.Config.parse(
                                ByteArrayInputStream(effectiveConfig.toByteArray(Charsets.UTF_8))
                            )
                            wgBackend.setState(
                                wgTunnel,
                                com.wireguard.android.backend.Tunnel.State.UP,
                                config
                            )
                            activeFamily = AmneziaConfig.Family.WIREGUARD
                        } catch (e: Exception) {
                            activeFamily = null
                            throw IllegalStateException(
                                "WireGuard engine failed: ${e.message ?: e.javaClass.simpleName}", e
                            )
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }


    /**
     * Applies user overrides only to the [Interface] section. DNS/MTU remain inherited
     * from the imported profile when their fields are blank. App routing is controlled
     * by the selected include/exclude list and is understood by both bundled backends.
     */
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

    /** Converts the structured parser error into a useful message without exposing credentials. */
    private fun describeAwgConfigError(
        error: org.amnezia.awg.config.BadConfigException
    ): String {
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

    fun disconnect(onResult: (Result<Unit>) -> Unit) {
        scope.launch {
            val result = runCatching { disconnectInternal() }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    private fun disconnectInternal() {
        when (activeFamily) {
            AmneziaConfig.Family.AMNEZIAWG -> {
                awgBackend.setState(
                    awgTunnel,
                    org.amnezia.awg.backend.Tunnel.State.DOWN,
                    null
                )
            }

            AmneziaConfig.Family.WIREGUARD -> {
                wgBackend.setState(
                    wgTunnel,
                    com.wireguard.android.backend.Tunnel.State.DOWN,
                    null
                )
            }

            null -> Unit
        }
        activeFamily = null
    }

    fun readStats(onResult: (Result<TunnelStats>) -> Unit) {
        scope.launch {
            val result = runCatching {
                when (activeFamily) {
                    AmneziaConfig.Family.AMNEZIAWG -> {
                        val stats = awgBackend.getStatistics(awgTunnel)
                        val latestHandshake = stats.peers().mapNotNull { key ->
                            stats.peer(key)?.latestHandshakeEpochMillis?.takeIf { it > 0L }
                        }.maxOrNull()
                        TunnelStats(stats.totalRx(), stats.totalTx(), latestHandshake)
                    }

                    AmneziaConfig.Family.WIREGUARD -> {
                        val stats = wgBackend.getStatistics(wgTunnel)
                        val latestHandshake = stats.peers().mapNotNull { key ->
                            stats.peer(key)?.latestHandshakeEpochMillis?.takeIf { it > 0L }
                        }.maxOrNull()
                        TunnelStats(stats.totalRx(), stats.totalTx(), latestHandshake)
                    }

                    null -> error("Tunnel is not connected")
                }
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    /** Currently active protocol family, or null if disconnected. */
    fun activeProtocol(): AmneziaConfig.Family? = activeFamily
}
