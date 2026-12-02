package com.hptunnel.vpn.openvpn

object OpenVpnNative {
    init { System.loadLibrary("hptunnel_openvpn") }
    external fun nativeCorePlatform(): String
    fun isCoreAvailable(): Boolean = runCatching { nativeCorePlatform().isNotBlank() }.getOrDefault(false)
}
