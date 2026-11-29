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
 * - Standard WireGuard configs → official com.wireguard.android.backend.GoBackend
 * - AUTO detects explicit AmneziaWG parameters and otherwise selects WireGuard.
 * - A saved per-profile override can force either backend for ambiguous profiles.
 */
class WireGuardController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Standard WireGuard backend
    private val wgBackend: com.wireguard.android.backend.Backend =
        com.wireguard.android.backend.GoBackend(appContext)

    // AmneziaWG backend (full obfuscation via awg-go)
    private val awgBackend: org.amnezia.awg.backend.Backend by lazy {
        org.amnezia.awg.backend.GoBackend(
            appContext,
            object : org.amnezia.awg.backend.TunnelActionHandler {
                override fun runPreUp(scripts: Collection<String>) {}
                override fun runPostUp(scripts: Collection<String>) {}
                override fun runPreDown(scripts: Collection<String>) {}
                override fun runPostDown(scripts: Collection<String>) {}
            }
        )
    }

    private val wgTunnel = object : com.wireguard.android.backend.Tunnel {
        override fun getName(): String = "hptunnel"
        override fun onStateChange(newState: com.wireguard.android.backend.Tunnel.State) {}
    }

    private val awgTunnel = object : org.amnezia.awg.backend.Tunnel {
        override fun getName(): String = "hptunnel"
        override fun onStateChange(newState: org.amnezia.awg.backend.Tunnel.State) {}
        override fun isIpv4ResolutionPreferred(): Boolean = true
        override fun isMetered(): Boolean = false
    }

    @Volatile private var activeFamily: AmneziaConfig.Family? = null

    fun connect(configText: String, protocol: TunnelProtocol = TunnelProtocol.AUTO, onResult: (Result<Unit>) -> Unit) {
        scope.launch {
            val result = runCatching {
                require(configText.contains("[Interface]") && configText.contains("[Peer]")) {
                    "This does not look like a WireGuard/AmneziaWG configuration."
                }
                val family = AmneziaConfig.resolve(configText, protocol)

                // Bring down any previous tunnel first
                disconnectInternal()

                when (family) {
                    AmneziaConfig.Family.AMNEZIAWG -> {
                        // Full AmneziaWG: parse with AWG Config (keeps Jc/S1/H1/… etc.)
                        // and run through native awg-go engine.
                        val config = try {
                            org.amnezia.awg.config.Config.parse(
                                ByteArrayInputStream(configText.toByteArray(Charsets.UTF_8))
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
                                ByteArrayInputStream(configText.toByteArray(Charsets.UTF_8))
                            )
                            wgBackend.setState(
                                wgTunnel,
                                com.wireguard.android.backend.Tunnel.State.UP,
                                config
                            )
                            activeFamily = AmneziaConfig.Family.WIREGUARD
                        } catch (e: Exception) {
                            activeFamily = null
                            throw IllegalStateException("WireGuard engine failed: ${e.message ?: e.javaClass.simpleName}", e)
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }


    /** Converts the library's structured parse error into a useful, key-safe message. */
    private fun describeAwgConfigError(
        error: org.amnezia.awg.config.BadConfigException
    ): String {
        val section = error.section.getName()
        val locationName = error.location.getName()
        val rawText = error.text?.toString()?.trim().orEmpty()
        // The parser may attach the entire offending KEY = VALUE line. Never show VALUE:
        // it could contain a PrivateKey, PresharedKey, or another credential.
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
                awgBackend.setState(awgTunnel, org.amnezia.awg.backend.Tunnel.State.DOWN, null)
            }
            AmneziaConfig.Family.WIREGUARD -> {
                wgBackend.setState(wgTunnel, com.wireguard.android.backend.Tunnel.State.DOWN, null)
            }
            null -> { /* nothing active */ }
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
