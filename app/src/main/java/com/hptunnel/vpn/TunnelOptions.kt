package com.hptunnel.vpn

/** Per-engine settings applied to the generated tunnel configuration at connection time. */
data class TunnelOptions(
    val dnsServers: String = "",
    val mtu: Int? = null,
    val includedApplications: Set<String> = emptySet(),
    val excludedApplications: Set<String> = emptySet()
) {
    init {
        require(includedApplications.isEmpty() || excludedApplications.isEmpty()) {
            "Only include or exclude app mode can be active at once."
        }
        require(mtu == null || (mtu >= 576 && mtu <= 9000)) { "MTU must be between 576 and 9000." }
    }
}
