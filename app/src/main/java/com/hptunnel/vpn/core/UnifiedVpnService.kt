package com.hptunnel.vpn.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.hptunnel.vpn.MainActivity
import com.hptunnel.vpn.R

/**
 * The single Android VPN/TUN owner for HPTunnel.
 *
 * Protocol workers receive duplicated descriptors through IUnifiedVpnControl;
 * they do not establish another Android VPN interface. The original descriptor
 * remains owned by this service and is closed only by closeTun()/revocation.
 *
 * This service is introduced as the migration boundary. Existing protocol
 * integrations must be moved to this descriptor contract before their legacy
 * VpnService registrations can be removed.
 */
class UnifiedVpnService : VpnService() {
    private val tunLock = Any()
    private var tun: ParcelFileDescriptor? = null

    private val control = object : IUnifiedVpnControl.Stub() {
        override fun establish(options: Bundle): ParcelFileDescriptor = synchronized(tunLock) {
            tun?.let { return@synchronized ParcelFileDescriptor.dup(it.fileDescriptor) }

            startForeground(NOTIFICATION_ID, buildNotification("Preparing secure connection"))

            val mtu = options.getInt(KEY_MTU, DEFAULT_MTU).coerceIn(576, 9000)
            val dnsServers = options.getStringArrayList(KEY_DNS)
                ?.map(String::trim)
                ?.filter(String::isNotEmpty)
                ?.distinct()
                .orEmpty()
                .ifEmpty { listOf(DEFAULT_DNS) }
            val ipv6Enabled = options.getBoolean(KEY_IPV6, true)
            val appMode = options.getString(KEY_APP_MODE, APP_MODE_ALL)
            val packages = options.getStringArrayList(KEY_PACKAGES).orEmpty()

            require(appMode in setOf(APP_MODE_ALL, APP_MODE_INCLUDE, APP_MODE_EXCLUDE)) {
                "Invalid application routing mode."
            }
            require(appMode == APP_MODE_ALL || packages.isNotEmpty()) {
                "Application routing requires at least one selected package."
            }

            val builder = Builder()
                .setSession(options.getString(KEY_SESSION) ?: "HPTunnel")
                .setMtu(mtu)
                .addAddress(IPV4_ADDRESS, 32)
                .addRoute("0.0.0.0", 0)

            if (ipv6Enabled) {
                builder.addAddress(IPV6_ADDRESS, 128)
                builder.addRoute("::", 0)
            }
            dnsServers.forEach(builder::addDnsServer)

            when (appMode) {
                APP_MODE_INCLUDE -> packages.forEach(builder::addAllowedApplication)
                APP_MODE_EXCLUDE -> packages.forEach(builder::addDisallowedApplication)
            }

            val established = builder.establish()
                ?: throw IllegalStateException("Android refused to establish the HPTunnel VPN interface.")
            tun = established
            updateNotification("HPTunnel network interface active")

            try {
                ParcelFileDescriptor.dup(established.fileDescriptor)
            } catch (error: Throwable) {
                closeTunLocked()
                throw error
            }
        }

        override fun duplicateTun(): ParcelFileDescriptor = synchronized(tunLock) {
            val active = tun ?: throw IllegalStateException("HPTunnel TUN is not established.")
            ParcelFileDescriptor.dup(active.fileDescriptor)
        }

        override fun protectSocket(socketFd: Int): Boolean = protect(socketFd)

        override fun isTunEstablished(): Boolean = synchronized(tunLock) { tun != null }

        override fun closeTun() {
            synchronized(tunLock) { closeTunLocked() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return if (intent?.action == SERVICE_INTERFACE) super.onBind(intent) else control
    }

    override fun onRevoke() {
        synchronized(tunLock) { closeTunLocked() }
        super.onRevoke()
    }

    override fun onDestroy() {
        synchronized(tunLock) { closeTunLocked() }
        super.onDestroy()
    }

    private fun closeTunLocked() {
        runCatching { tun?.close() }
        tun = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(message: String): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "HPTunnel connection", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_hptunnel_mark)
            .setContentTitle("HPTunnel")
            .setContentText(message)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(message))
    }

    companion object {
        const val ACTION_BIND = "com.hptunnel.vpn.core.BIND_UNIFIED_VPN"
        const val KEY_SESSION = "session"
        const val KEY_MTU = "mtu"
        const val KEY_DNS = "dns_servers"
        const val KEY_IPV6 = "ipv6_enabled"
        const val KEY_APP_MODE = "app_mode"
        const val KEY_PACKAGES = "packages"

        const val APP_MODE_ALL = "all"
        const val APP_MODE_INCLUDE = "include"
        const val APP_MODE_EXCLUDE = "exclude"

        private const val CHANNEL_ID = "hptunnel_unified_vpn"
        private const val NOTIFICATION_ID = 7430
        private const val DEFAULT_MTU = 1400
        private const val DEFAULT_DNS = "1.1.1.1"
        private const val IPV4_ADDRESS = "10.77.0.1"
        private const val IPV6_ADDRESS = "fd77:77::1"
    }
}
