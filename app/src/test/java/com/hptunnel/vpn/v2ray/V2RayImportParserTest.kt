package com.hptunnel.vpn.v2ray

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.util.Base64

class V2RayImportParserTest {
    @Test
    fun parsesVlessShareLink() {
        val profile = V2RayImportParser.parse("vless://12345678-1234-1234-1234-123456789012@example.com:443?security=reality#Node%20One").single()
        assertEquals("vless", profile.protocol)
        assertEquals("example.com", profile.server)
        assertEquals(443, profile.port)
        assertEquals("Node One", profile.name)
    }

    @Test
    fun parsesLegacyVmessQrLink() {
        val payload = """{"add":"vmess.example","port":"8443","id":"uuid","ps":"Legacy VMess"}"""
        val link = "vmess://" + Base64.getEncoder().withoutPadding().encodeToString(payload.toByteArray())
        val profile = V2RayImportParser.parse(link).single()
        assertEquals("vmess", profile.protocol)
        assertEquals("vmess.example", profile.server)
        assertEquals(8443, profile.port)
        assertEquals("Legacy VMess", profile.name)
    }

    @Test
    fun parsesBase64Subscription() {
        val links = "vless://id@one.example:443#One\ntrojan://password@two.example:443#Two"
        val subscription = Base64.getEncoder().encodeToString(links.toByteArray())
        val profiles = V2RayImportParser.parse(subscription)
        assertEquals(2, profiles.size)
        assertEquals("one.example", profiles[0].server)
        assertEquals("two.example", profiles[1].server)
    }

    @Test
    fun parsesBase64WrappedXrayJson() {
        val json = """{"outbounds":[{"protocol":"vless","tag":"proxy"}]}"""
        val encoded = Base64.getEncoder().encodeToString(json.toByteArray())
        val profile = V2RayImportParser.parse(encoded).single()
        assertEquals("json", profile.protocol)
        assertNotNull(profile.raw)
        assertEquals(json, profile.raw)
    }

    @Test
    fun calculatesRemainingSubscriptionQuota() {
        val info = SubscriptionInfo.parse("upload=100; download=200; total=1000; expire=1900000000")
        assertEquals(700L, info.remainingBytes)
        assertEquals(0.7f, info.remainingFraction!!, 0.0001f)
        assertEquals(1900000000L, info.expireEpochSeconds)
    }
}
