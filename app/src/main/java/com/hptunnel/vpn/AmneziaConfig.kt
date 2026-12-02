package com.hptunnel.vpn

/**
 * Classifies WireGuard vs AmneziaWG configuration files.
 *
 * AmneziaWG keys (Jc, Jmin, Jmax, S1–S4, H1–H4, I1–I5, and AWG 3.x fields)
 * are preserved and passed to the native awg-go engine via
 * org.amnezia.awg.backend.GoBackend for full obfuscation support.
 *
 * stripToWireGuard() remains available for diagnostics / comparison only.
 */
enum class TunnelProtocol { AUTO, WIREGUARD, AMNEZIAWG, OPENVPN }

object AmneziaConfig {
    enum class Family { WIREGUARD, AMNEZIAWG }

    fun resolve(configText: String, preference: TunnelProtocol): Family = when (preference) {
        TunnelProtocol.WIREGUARD -> Family.WIREGUARD
        TunnelProtocol.AMNEZIAWG -> Family.AMNEZIAWG
        TunnelProtocol.AUTO -> detect(configText).family
        TunnelProtocol.OPENVPN -> throw IllegalArgumentException("OpenVPN profiles must be handled by the OpenVPN 3 engine.")
    }

    data class Detection(
        val family: Family,
        val versionHint: String?,
        val awgParameters: Set<String>
    )

    // AmneziaWG 1.x / 2.x obfuscation parameters
    private val awgV1V2Keys = setOf(
        "Jc", "Jmin", "Jmax", "S1", "S2", "S3", "S4",
        "H1", "H2", "H3", "H4", "I1", "I2", "I3", "I4", "I5"
    )

    // AmneziaWG 3.x additional parameters
    private val awgV3Keys = setOf(
        "HeaderProtectionKey", "ContentPaddingAddition", "RekeyAfterTime",
        "RekeyTimeout", "RejectAfterTime", "KeepaliveTimeout",
        "MaxHandshakeAttempts", "RandomTrailers", "DisableCookies"
    )

    private val allAwgKeys = awgV1V2Keys + awgV3Keys

    fun detect(configText: String): Detection {
        val keys = configText.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() && !it.startsWith('[') && '=' in it }
            .map { it.substringBefore('=').trim() }
            .toSet()
        val found = allAwgKeys.intersect(keys)
        val hint = when {
            keys.any { it in awgV3Keys } -> "3.x"
            found.isNotEmpty() -> "1.x/2.x"
            else -> null
        }
        return Detection(
            family = if (found.isEmpty()) Family.WIREGUARD else Family.AMNEZIAWG,
            versionHint = hint,
            awgParameters = found
        )
    }

    /**
     * Remove Amnezia-only key lines; keep sections and standard WireGuard keys.
     * Used only for diagnostics / side-by-side comparison — the live tunnel
     * always uses the full Amnezia backend when AWG keys are present.
     */
    fun stripToWireGuard(configText: String): String {
        return configText.lineSequence().mapNotNull { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith('#') || trimmed.startsWith('[')) {
                return@mapNotNull line
            }
            if ('=' !in trimmed) return@mapNotNull line
            val key = trimmed.substringBefore('=').trim()
            if (key in allAwgKeys) null else line
        }.joinToString("\n")
    }
}
