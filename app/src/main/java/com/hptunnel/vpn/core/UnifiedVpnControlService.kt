package com.hptunnel.vpn.core

import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.RemoteException

/**
 * Same-UID control bridge for protocol workers.
 *
 * UnifiedVpnService must keep BIND_VPN_SERVICE so Android can authorize it. That
 * permission is system-only, so app workers bind to this non-exported bridge.
 * The bridge starts the actual VpnService and forwards the AIDL control calls.
 */
class UnifiedVpnControlService : Service() {
    private fun startVpnOwner(): IUnifiedVpnControl {
        if (UnifiedVpnService.isReady()) return UnifiedVpnService.awaitControl(1_000)
        val intent = Intent(this, UnifiedVpnService::class.java)
            .setAction(UnifiedVpnService.ACTION_START_OWNER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
        return UnifiedVpnService.awaitControl(10_000)
    }

    private fun currentVpnOwner(): IUnifiedVpnControl =
        UnifiedVpnService.currentControl()
            ?: throw RemoteException("The HPTunnel VPN owner is not running.")

    private val forwardingBinder = object : IUnifiedVpnControl.Stub() {
        override fun beginTun(options: Bundle, ownerToken: IBinder?): String =
            startVpnOwner().beginTun(options, ownerToken)

        override fun addTunAddress(sessionToken: String, address: String, prefix: Int): Boolean =
            currentVpnOwner().addTunAddress(sessionToken, address, prefix)

        override fun addTunRoute(sessionToken: String, address: String, prefix: Int): Boolean =
            currentVpnOwner().addTunRoute(sessionToken, address, prefix)

        override fun addTunDnsServer(sessionToken: String, address: String): Boolean =
            currentVpnOwner().addTunDnsServer(sessionToken, address)

        override fun addTunSearchDomain(sessionToken: String, domain: String): Boolean =
            currentVpnOwner().addTunSearchDomain(sessionToken, domain)

        override fun addTunExcludeRoute(sessionToken: String, address: String, prefix: Int): Boolean =
            currentVpnOwner().addTunExcludeRoute(sessionToken, address, prefix)

        override fun allowTunFamily(sessionToken: String, family: Int): Boolean =
            currentVpnOwner().allowTunFamily(sessionToken, family)

        override fun setTunMtu(sessionToken: String, mtu: Int): Boolean =
            currentVpnOwner().setTunMtu(sessionToken, mtu)

        override fun setTunSessionName(sessionToken: String, name: String): Boolean =
            currentVpnOwner().setTunSessionName(sessionToken, name)

        override fun setTunBlocking(sessionToken: String, blocking: Boolean): Boolean =
            currentVpnOwner().setTunBlocking(sessionToken, blocking)

        override fun establishTun(sessionToken: String): ParcelFileDescriptor =
            currentVpnOwner().establishTun(sessionToken)

        override fun duplicateTun(sessionToken: String): ParcelFileDescriptor =
            currentVpnOwner().duplicateTun(sessionToken)

        override fun protectSocket(sessionToken: String, socketFd: ParcelFileDescriptor): Boolean =
            currentVpnOwner().protectSocket(sessionToken, socketFd)

        override fun isTunEstablished(sessionToken: String): Boolean =
            UnifiedVpnService.currentControl()?.isTunEstablished(sessionToken) == true

        override fun closeTun(sessionToken: String) {
            UnifiedVpnService.currentControl()?.closeTun(sessionToken)
        }
    }

    override fun onBind(intent: Intent?): IBinder = forwardingBinder

    companion object {
        const val ACTION_BIND = "com.hptunnel.vpn.core.BIND_UNIFIED_VPN_CONTROL"
    }
}
