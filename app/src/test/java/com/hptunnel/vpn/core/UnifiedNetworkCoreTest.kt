package com.hptunnel.vpn.core

import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class UnifiedNetworkCoreTest {
    private class FakeSession(
        private val onStop: () -> Unit = {},
        private val failStop: Boolean = false
    ) : ProtocolSession {
        override suspend fun stop() {
            onStop()
            if (failStop) error("stop failed")
        }

        override suspend fun readStats() = NetworkTrafficStats(
            receivedBytes = 12,
            transmittedBytes = 34
        )
    }

    private class FakeAdapter(
        override val protocol: NetworkProtocol,
        private val session: ProtocolSession,
        private val events: MutableList<String>
    ) : ProtocolAdapter {
        override suspend fun start(
            profile: String,
            options: NetworkCoreOptions,
            control: IUnifiedVpnControl
        ): ProtocolSession {
            events += "start:$protocol"
            return session
        }
    }

    private fun unusedControl(): IUnifiedVpnControl =
        Proxy.newProxyInstance(
            IUnifiedVpnControl::class.java.classLoader,
            arrayOf(IUnifiedVpnControl::class.java)
        ) { _, _, _ -> null } as IUnifiedVpnControl

    @Test
    fun switchingProtocolsStopsPreviousSessionBeforeStartingNext() = runBlocking {
        val events = mutableListOf<String>()
        val first = FakeSession(onStop = { events += "stop:WIREGUARD" })
        val second = FakeSession()
        val core = UnifiedNetworkCore(
            adapters = listOf(
                FakeAdapter(NetworkProtocol.WIREGUARD, first, events),
                FakeAdapter(NetworkProtocol.OPENVPN, second, events)
            ),
            control = unusedControl()
        )

        core.connect(NetworkProtocol.WIREGUARD, "wg-profile", NetworkCoreOptions())
        core.connect(NetworkProtocol.OPENVPN, "ovpn-profile", NetworkCoreOptions())

        assertEquals(
            listOf("start:WIREGUARD", "stop:WIREGUARD", "start:OPENVPN"),
            events
        )
        assertEquals(CoreConnectionState.CONNECTED, core.status().state)
        assertEquals(NetworkProtocol.OPENVPN, core.status().protocol)
    }

    @Test
    fun failedPreviousStopPreventsStartingReplacementAndKeepsSessionRecoverable() = runBlocking {
        val events = mutableListOf<String>()
        val first = FakeSession(failStop = true)
        val replacement = FakeSession()
        val core = UnifiedNetworkCore(
            adapters = listOf(
                FakeAdapter(NetworkProtocol.WIREGUARD, first, events),
                FakeAdapter(NetworkProtocol.OPENVPN, replacement, events)
            ),
            control = unusedControl()
        )

        core.connect(NetworkProtocol.WIREGUARD, "wg-profile", NetworkCoreOptions())
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                core.connect(NetworkProtocol.OPENVPN, "ovpn-profile", NetworkCoreOptions())
            }
        }

        assertEquals(listOf("start:WIREGUARD"), events)
        assertEquals(CoreConnectionState.FAILED, core.status().state)
        assertNotNull(core.readStats())
    }

    @Test
    fun failedDisconnectRetainsSessionForRetry() = runBlocking {
        val events = mutableListOf<String>()
        val session = FakeSession(failStop = true)
        val core = UnifiedNetworkCore(
            adapters = listOf(FakeAdapter(NetworkProtocol.V2RAY, session, events)),
            control = unusedControl()
        )

        core.connect(NetworkProtocol.V2RAY, "vmess-profile", NetworkCoreOptions())
        assertThrows(IllegalStateException::class.java) {
            runBlocking { core.disconnect() }
        }

        assertEquals(CoreConnectionState.FAILED, core.status().state)
        assertEquals(12L, core.readStats().receivedBytes)
    }
}
