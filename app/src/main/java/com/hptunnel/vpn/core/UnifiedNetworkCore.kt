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
 * This is the first migration seam. Existing backends are not silently replaced here;
 * each backend must be migrated and tested behind this contract before its old service
 * or VPN interface can be removed.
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
    val ipv6Enabled: Boolean = true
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
 * The descriptor is supplied by the unified VPN-service layer. Adapters must not
 * establish a second Android VPN interface.
 */
interface ProtocolAdapter {
    val protocol: NetworkProtocol

    suspend fun start(
        profile: String,
        options: NetworkCoreOptions,
        control: IUnifiedVpnControl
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
 * The Android VPN service/TUN owner and concrete protocol adapters are integrated
 * in subsequent migration steps; this class is deliberately not wired into the UI
 * until every adapter has a tested implementation.
 */
class UnifiedNetworkCore(
    adapters: Collection<ProtocolAdapter>,
    private val control: IUnifiedVpnControl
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

    suspend fun connect(
        protocol: NetworkProtocol,
        profile: String,
        options: NetworkCoreOptions,
        tun: ParcelFileDescriptor
    ) = lifecycleMutex.withLock {
        require(profile.isNotBlank()) { "The imported profile is empty." }
        val adapter = adaptersByProtocol[protocol]
            ?: error("Protocol adapter is not registered: $protocol")

        currentStatus = NetworkCoreStatus(
            state = CoreConnectionState.CONNECTING,
            protocol = protocol
        )

        runCatching {
            activeSession?.stop()
            activeSession = null
            adapter.start(profile, options, control)
        }.onSuccess { session ->
            activeSession = session
            currentStatus = NetworkCoreStatus(
                state = CoreConnectionState.CONNECTED,
                protocol = protocol,
                sinceEpochMillis = System.currentTimeMillis()
            )
        }.onFailure { error ->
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
        currentStatus = currentStatus.copy(state = CoreConnectionState.DISCONNECTING)
        try {
            session?.stop()
        } finally {
            activeSession = null
            currentStatus = NetworkCoreStatus(CoreConnectionState.DISCONNECTED)
        }
    }

    suspend fun readStats(): NetworkTrafficStats {
        val session = activeSession ?: error("No active HPTunnel session.")
        return session.readStats()
    }
}
