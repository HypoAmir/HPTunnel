package com.hptunnel.vpn.core

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * HPTunnel's single connection coordinator.
 *
 * There is one active session and one owner of its lifecycle. Protocol adapters are
 * compatibility boundaries only: they translate a profile and perform the protocol-
 * specific handshake/encapsulation required by the wire protocol. They must not create
 * their own independent routing, DNS policy, app-selection policy, or statistics model.
 *
 * Protocol-specific implementations remain compatibility adapters. Android VPN
 * ownership and TUN construction are centralized separately in UnifiedVpnService.
 */
enum class NetworkProtocol {
    WIREGUARD,
    AMNEZIAWG,
    V2RAY,
    OPENVPN
}

enum class CoreConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    FAILED
}

data class NetworkCoreOptions(
    val mtu: Int? = null,
    val dnsServers: List<String> = emptyList(),
    val allowedApplications: Set<String> = emptySet(),
    val disallowedApplications: Set<String> = emptySet(),
    val ipv6Enabled: Boolean = true,
    /** Ephemeral engine-specific values (credentials/settings); never persisted by the core. */
    val protocolOptions: Map<String, String> = emptyMap()
) {
    init {
        require(mtu == null || mtu in 576..9000) { "MTU must be between 576 and 9000." }
        require(allowedApplications.isEmpty() || disallowedApplications.isEmpty()) {
            "Allowed and disallowed application lists cannot both be set."
        }
    }
}

data class NetworkTrafficStats(
    val receivedBytes: Long,
    val transmittedBytes: Long,
    val latencyMillis: Long? = null,
    val packetLossPercent: Double? = null
)

data class NetworkCoreStatus(
    val state: CoreConnectionState,
    val protocol: NetworkProtocol? = null,
    val sinceEpochMillis: Long? = null,
    val error: String? = null
)

/**
 * A protocol compatibility adapter. Implementations must preserve the imported
 * protocol's semantics and must not mutate the user's original profile.
 *
 * Adapters configure and obtain their TUN descriptor through the token-scoped
 * control API internally. They must not establish a second Android VPN interface.
 */
interface ProtocolAdapter {
    val protocol: NetworkProtocol

    suspend fun start(
        profile: String,
        options: NetworkCoreOptions
    ): ProtocolSession
}

interface ProtocolSession {
    suspend fun stop()
    suspend fun readStats(): NetworkTrafficStats
}

/**
 * Serializes connection lifecycle so HPTunnel can never intentionally run two
 * competing VPN sessions at once. A single active protocol session is exposed to
 * the rest of the app, regardless of the imported profile format.
 *
 * The Android activity supplies concrete adapters that bridge the existing native
 * protocol workers into this serialized lifecycle coordinator.
 */
class UnifiedNetworkCore(
    adapters: Collection<ProtocolAdapter>
) {
    private val lifecycleMutex = Mutex()
    private val adaptersByProtocol = adapters.associateBy { it.protocol }

    @Volatile
    private var activeSession: ProtocolSession? = null

    @Volatile
    private var currentStatus = NetworkCoreStatus(CoreConnectionState.DISCONNECTED)

    init {
        require(adaptersByProtocol.size == adapters.size) {
            "Only one adapter may be registered for each protocol."
        }
    }

    fun status(): NetworkCoreStatus = currentStatus

    /**
     * Reconciles an out-of-band worker death or Android VPN revocation with the
     * serialized lifecycle. A stale event from another protocol is ignored.
     */
    suspend fun onSessionEnded(protocol: NetworkProtocol, error: String? = null) = lifecycleMutex.withLock {
        if (currentStatus.protocol != protocol) return@withLock
        activeSession = null
        currentStatus = if (error == null) {
            NetworkCoreStatus(CoreConnectionState.DISCONNECTED)
        } else {
            NetworkCoreStatus(
                state = CoreConnectionState.FAILED,
                protocol = protocol,
                error = error
            )
        }
    }

    suspend fun connect(
        protocol: NetworkProtocol,
        profile: String,
        options: NetworkCoreOptions
    ) = lifecycleMutex.withLock {
        require(profile.isNotBlank()) { "The imported profile is empty." }
        val adapter = adaptersByProtocol[protocol]
            ?: error("Protocol adapter is not registered: $protocol")

        val previousSession = activeSession
        if (previousSession != null) {
            currentStatus = currentStatus.copy(state = CoreConnectionState.DISCONNECTING)
            try {
                previousSession.stop()
            } catch (error: Throwable) {
                currentStatus = NetworkCoreStatus(
                    state = CoreConnectionState.FAILED,
                    protocol = currentStatus.protocol,
                    error = "Could not stop the previous session: ${error.message ?: error.javaClass.simpleName}"
                )
                throw error
            }
            activeSession = null
        }

        currentStatus = NetworkCoreStatus(
            state = CoreConnectionState.CONNECTING,
            protocol = protocol
        )

        try {
            val session = adapter.start(profile, options)
            activeSession = session
            currentStatus = NetworkCoreStatus(
                state = CoreConnectionState.CONNECTED,
                protocol = protocol,
                sinceEpochMillis = System.currentTimeMillis()
            )
        } catch (error: Throwable) {
            activeSession = null
            currentStatus = NetworkCoreStatus(
                state = CoreConnectionState.FAILED,
                protocol = protocol,
                error = error.message ?: error.javaClass.simpleName
            )
            throw error
        }
    }

    suspend fun disconnect() = lifecycleMutex.withLock {
        val session = activeSession
        if (session == null) {
            currentStatus = NetworkCoreStatus(CoreConnectionState.DISCONNECTED)
            return@withLock
        }
        currentStatus = currentStatus.copy(state = CoreConnectionState.DISCONNECTING)
        try {
            session.stop()
            activeSession = null
            currentStatus = NetworkCoreStatus(CoreConnectionState.DISCONNECTED)
        } catch (error: Throwable) {
            currentStatus = NetworkCoreStatus(
                state = CoreConnectionState.FAILED,
                protocol = currentStatus.protocol,
                error = "Could not stop the active session: ${error.message ?: error.javaClass.simpleName}"
            )
            throw error
        }
    }

    suspend fun readStats(): NetworkTrafficStats = lifecycleMutex.withLock {
        val session = activeSession ?: error("No active HPTunnel session.")
        session.readStats()
    }
}
