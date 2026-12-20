package com.hptunnel.vpn.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
            options: NetworkCoreOptions
        ): ProtocolSession {
            events += "start:$protocol"
            return session
        }
    }

    @Test
    fun switchingProtocolsStopsPreviousSessionBeforeStartingNext() = runBlocking {
        val events = mutableListOf<String>()
        val first = FakeSession(onStop = { events += "stop:WIREGUARD" })
        val second = FakeSession()
        val core = UnifiedNetworkCore(
            adapters = listOf(
                FakeAdapter(NetworkProtocol.WIREGUARD, first, events),
                FakeAdapter(NetworkProtocol.OPENVPN, second, events)
            )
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
        )

        core.connect(NetworkProtocol.WIREGUARD, "wg-profile", NetworkCoreOptions())
        val switchFailure = runCatching {
            core.connect(NetworkProtocol.OPENVPN, "ovpn-profile", NetworkCoreOptions())
        }.exceptionOrNull()
        assertNotNull(switchFailure)

        assertEquals(listOf("start:WIREGUARD"), events)
        assertEquals(CoreConnectionState.FAILED, core.status().state)
        assertNotNull(core.readStats())
    }

    @Test
    fun externalWorkerDeathClearsSessionAndAllowsProtocolSwitch() = runBlocking {
        val events = mutableListOf<String>()
        val first = FakeSession(onStop = { events += "stop:WIREGUARD" })
        val second = FakeSession()
        val core = UnifiedNetworkCore(
            adapters = listOf(
                FakeAdapter(NetworkProtocol.WIREGUARD, first, events),
                FakeAdapter(NetworkProtocol.OPENVPN, second, events)
            )
        )

        core.connect(NetworkProtocol.WIREGUARD, "wg-profile", NetworkCoreOptions())
        core.onSessionEnded(NetworkProtocol.WIREGUARD, "worker died")
        assertEquals(CoreConnectionState.FAILED, core.status().state)

        core.connect(NetworkProtocol.OPENVPN, "ovpn-profile", NetworkCoreOptions())
        assertEquals(listOf("start:WIREGUARD", "start:OPENVPN"), events)
        assertEquals(CoreConnectionState.CONNECTED, core.status().state)
        assertEquals(NetworkProtocol.OPENVPN, core.status().protocol)
    }

    @Test
    fun staleWorkerDeathForAnotherProtocolIsIgnored() = runBlocking {
        val core = UnifiedNetworkCore(
            adapters = listOf(
                FakeAdapter(NetworkProtocol.WIREGUARD, FakeSession(), mutableListOf()),
                FakeAdapter(NetworkProtocol.OPENVPN, FakeSession(), mutableListOf())
            )
        )
        core.connect(NetworkProtocol.OPENVPN, "ovpn-profile", NetworkCoreOptions())
        core.onSessionEnded(NetworkProtocol.WIREGUARD, "stale event")
        assertEquals(CoreConnectionState.CONNECTED, core.status().state)
        assertEquals(NetworkProtocol.OPENVPN, core.status().protocol)
    }

    @Test
    fun failedDisconnectRetainsSessionForRetry() = runBlocking {
        val events = mutableListOf<String>()
        val session = FakeSession(failStop = true)
        val core = UnifiedNetworkCore(
            adapters = listOf(FakeAdapter(NetworkProtocol.V2RAY, session, events))
        )

        core.connect(NetworkProtocol.V2RAY, "vmess-profile", NetworkCoreOptions())
        val disconnectFailure = runCatching { core.disconnect() }.exceptionOrNull()
        assertNotNull(disconnectFailure)

        assertEquals(CoreConnectionState.FAILED, core.status().state)
        assertEquals(12L, core.readStats().receivedBytes)
    }
}
