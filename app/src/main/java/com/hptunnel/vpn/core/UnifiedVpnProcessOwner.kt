package com.hptunnel.vpn.core

import android.os.Binder
import android.os.IBinder

/**
 * Process-lifetime owner token for protocol engines running beside UnifiedVpnService.
 * The process owns both this Binder and the VPN service, so process death tears down
 * both together. Isolated workers (such as Xray in :xray) use their own Binder token.
 */
object UnifiedVpnProcessOwner {
    val binder: IBinder = Binder()
}
