package com.hptunnel.vpn.openvpn

/**
 * Loads the embedded OpenVPN 3 Core native library.
 *
 * The initial native milestone exposes a harmless platform probe so CI and
 * the app can verify that the pinned C++ core is linked and loadable before
 * the VpnService/TUN callbacks are introduced.
 */
object OpenVpnNative {
    init {
        System.loadLibrary("hptunnel_openvpn")
    }

    external fun nativeCorePlatform(): String

    fun isCoreAvailable(): Boolean = runCatching {
        nativeCorePlatform().isNotBlank()
    }.getOrDefault(false)
}
