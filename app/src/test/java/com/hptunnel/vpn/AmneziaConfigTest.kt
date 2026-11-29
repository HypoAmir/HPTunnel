package com.hptunnel.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmneziaConfigTest {
    @Test fun standardWireGuardIsClassifiedAsWireGuard() {
        val config = """[Interface]
PrivateKey = redacted
[Peer]
PublicKey = redacted
Endpoint = example.com:51820"""
        assertEquals(AmneziaConfig.Family.WIREGUARD, AmneziaConfig.detect(config).family)
    }

    @Test fun awgLegacyParametersAreDetected() {
        val config = """[Interface]
PrivateKey = redacted
Jc = 4
Jmin = 40
Jmax = 80
S1 = 16
[Peer]
PublicKey = redacted"""
        val detection = AmneziaConfig.detect(config)
        assertEquals(AmneziaConfig.Family.AMNEZIAWG, detection.family)
        assertEquals("1.x/2.x", detection.versionHint)
        assertTrue(detection.awgParameters.contains("Jc"))
    }

    @Test fun awg31ParametersAreDetected() {
        val config = """[Interface]
PrivateKey = redacted
HeaderProtectionKey = redacted
RandomTrailers = on
[Peer]
PublicKey = redacted"""
        val detection = AmneziaConfig.detect(config)
        assertEquals(AmneziaConfig.Family.AMNEZIAWG, detection.family)
        assertEquals("3.x", detection.versionHint)
    }
}
