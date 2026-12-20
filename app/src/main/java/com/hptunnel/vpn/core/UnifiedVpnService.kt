package com.hptunnel.vpn.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.IpPrefix
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import androidx.core.app.NotificationCompat
import com.hptunnel.vpn.MainActivity
import com.hptunnel.vpn.R
import java.net.InetAddress
import java.util.UUID

/**
 * The single Android VPN/TUN owner for HPTunnel.
 *
 * Protocol workers receive duplicated descriptors through IUnifiedVpnControl;
 * they do not establish another Android VPN interface. The original descriptor
 * remains owned by this service and is closed only by its matching session token.
 */
class UnifiedVpnService : VpnService() {
    private val tunLock = Any()
    private var tunBuilder: Builder? = null
    private var tun: ParcelFileDescriptor? = null
    private var activeSessionToken: String? = null
    private var activeSessionProtocol: String? = null
    private var activeOwnerToken: IBinder? = null
    private var activeOwnerDeathRecipient: IBinder.DeathRecipient? = null

    private val control = object : IUnifiedVpnControl.Stub() {
        override fun beginTun(options: Bundle, ownerToken: IBinder?): String = synchronized(tunLock) {
            check(activeSessionToken == null && tun == null && tunBuilder == null) {
                "Another HPTunnel VPN session already owns the TUN interface."
            }
            val token = UUID.randomUUID().toString()
            val sessionProtocol = options.getString(KEY_PROTOCOL)
            val sessionName = options.getString(KEY_SESSION) ?: "HPTunnel"
            val mtu = options.getInt(KEY_MTU, DEFAULT_MTU).coerceIn(576, 9000)
            val appMode = options.getString(KEY_APP_MODE, APP_MODE_ALL)
            val packages = options.getStringArrayList(KEY_PACKAGES).orEmpty()
            val builder = Builder().setSession(sessionName).setMtu(mtu)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !options.getBoolean(KEY_METERED, true)) builder.setMetered(false)
            setUnderlyingNetworks(null)
            try {
                require(sessionProtocol != null && sessionProtocol in setOf("WIREGUARD", "AMNEZIAWG", "V2RAY", "OPENVPN")) {
                    "A supported HPTunnel protocol identity is required for every TUN session."
                }
                require(appMode in setOf(APP_MODE_ALL, APP_MODE_INCLUDE, APP_MODE_EXCLUDE)) {
                    "Invalid application routing mode."
                }
                require(appMode == APP_MODE_ALL || packages.isNotEmpty()) {
                    "Application routing requires at least one selected package."
                }
                when (appMode) {
                    APP_MODE_INCLUDE -> packages.forEach { builder.addAllowedApplication(it) }
                    APP_MODE_EXCLUDE -> packages.forEach { builder.addDisallowedApplication(it) }
                }
                options.getStringArrayList(KEY_DNS).orEmpty()
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .distinct()
                    .forEach { builder.addDnsServer(it) }
            } catch (error: Exception) {
                if (activeSessionToken == null) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    readyLatch = java.util.concurrent.CountDownLatch(1)
                    stopSelf()
                }
                throw IllegalArgumentException("Could not configure HPTunnel VPN policy: ${error.message}", error)
            }

            tunBuilder = builder
            activeSessionToken = token
            activeSessionProtocol = sessionProtocol
            if (ownerToken != null) {
                val deathRecipient = IBinder.DeathRecipient {
                    synchronized(tunLock) {
                        if (activeSessionToken == token) {
                            sendBroadcast(
                                Intent(ACTION_OWNER_DIED)
                                    .setPackage(packageName)
                                    .putExtra(EXTRA_SESSION_TOKEN, token)
                                    .putExtra(EXTRA_PROTOCOL, activeSessionProtocol)
                            )
                            closeTunLocked(token)
                        }
                    }
                }
                try {
                    ownerToken.linkToDeath(deathRecipient, 0)
                    activeOwnerToken = ownerToken
                    activeOwnerDeathRecipient = deathRecipient
                } catch (error: Throwable) {
                    closeTunLocked(token)
                    throw error
                }
            }
            token
        }

        override fun addTunAddress(token: String, address: String, prefix: Int): Boolean =
            withBuilder(token) { it.addAddress(address, prefix); true }

        override fun addTunRoute(token: String, address: String, prefix: Int): Boolean =
            withBuilder(token) { it.addRoute(address, prefix); true }

        override fun addTunDnsServer(token: String, address: String): Boolean =
            withBuilder(token) { it.addDnsServer(address); true }

        override fun addTunSearchDomain(token: String, domain: String): Boolean =
            withBuilder(token) { it.addSearchDomain(domain); true }

        override fun addTunExcludeRoute(token: String, address: String, prefix: Int): Boolean =
            withBuilder(token) {
                if (Build.VERSION.SDK_INT < 33) return@withBuilder false
                it.excludeRoute(IpPrefix(InetAddress.getByName(address), prefix))
                true
            }

        override fun allowTunFamily(token: String, family: Int): Boolean =
            withBuilder(token) { it.allowFamily(family); true }

        override fun setTunMtu(token: String, mtu: Int): Boolean =
            withBuilder(token) { it.setMtu(mtu.coerceIn(576, 9000)); true }

        override fun setTunSessionName(token: String, name: String): Boolean =
            withBuilder(token) { it.setSession(name.take(128)); true }

        override fun setTunBlocking(token: String, blocking: Boolean): Boolean =
            withBuilder(token) { it.setBlocking(blocking); true }

        override fun establishTun(token: String): ParcelFileDescriptor = synchronized(tunLock) {
            requireActiveToken(token)
            val builder = tunBuilder ?: error("HPTunnel TUN builder is not initialized.")
            startForeground(NOTIFICATION_ID, buildNotification("Preparing secure connection"))
            val established = builder.establish()
                ?: throw IllegalStateException("Android refused to establish the HPTunnel VPN interface.")
            tun = established
            tunBuilder = null
            updateNotification("HPTunnel network interface active")
            try {
                ParcelFileDescriptor.dup(established.fileDescriptor)
            } catch (error: Throwable) {
                closeTunLocked(token)
                throw error
            }
        }

        override fun duplicateTun(token: String): ParcelFileDescriptor = synchronized(tunLock) {
            requireActiveToken(token)
            val active = tun ?: throw IllegalStateException("HPTunnel TUN is not established.")
            ParcelFileDescriptor.dup(active.fileDescriptor)
        }

        override fun protectSocket(token: String, socketFd: ParcelFileDescriptor): Boolean =
            synchronized(tunLock) {
                try {
                    activeSessionToken == token && protect(socketFd.fd)
                } finally {
                    runCatching { socketFd.close() }
                }
            }

        override fun isTunEstablished(token: String): Boolean =
            synchronized(tunLock) { activeSessionToken == token && tun != null }

        override fun closeTun(token: String) {
            synchronized(tunLock) { closeTunLocked(token) }
        }
    }

    private inline fun <T> withBuilder(token: String, operation: (Builder) -> T): T =
        synchronized(tunLock) {
            requireActiveToken(token)
            val builder = tunBuilder ?: throw IllegalStateException("HPTunnel TUN builder is not initialized.")
            operation(builder)
        }

    private fun requireActiveToken(token: String) {
        check(activeSessionToken == token) { "HPTunnel VPN session token is no longer active." }
    }

    private fun closeTunLocked(token: String) {
        if (activeSessionToken != token) return
        runCatching { tun?.close() }
        tun = null
        tunBuilder = null
        val owner = activeOwnerToken
        val deathRecipient = activeOwnerDeathRecipient
        activeOwnerToken = null
        activeOwnerDeathRecipient = null
        if (owner != null && deathRecipient != null) {
            runCatching { owner.unlinkToDeath(deathRecipient, 0) }
        }
        activeSessionToken = null
        activeSessionProtocol = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        readyLatch = java.util.concurrent.CountDownLatch(1)
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.action == SERVICE_INTERFACE) super.onBind(intent) else null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("HPTunnel network core ready"))
        readyLatch.countDown()
        return START_NOT_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        currentInstance = this
        readyLatch = java.util.concurrent.CountDownLatch(1)
    }

    override fun onRevoke() {
        val revoked = synchronized(tunLock) { activeSessionToken to activeSessionProtocol }
        val token = revoked.first
        if (token != null) {
            sendBroadcast(
                Intent(ACTION_SESSION_REVOKED)
                    .setPackage(packageName)
                    .putExtra(EXTRA_SESSION_TOKEN, token)
                    .putExtra(EXTRA_PROTOCOL, revoked.second)
            )
            synchronized(tunLock) { closeTunLocked(token) }
        }
        super.onRevoke()
    }

    override fun onDestroy() {
        synchronized(tunLock) { activeSessionToken?.let(::closeTunLocked) }
        if (currentInstance === this) currentInstance = null
        readyLatch = java.util.concurrent.CountDownLatch(1)
        super.onDestroy()
    }

    private fun buildNotification(message: String): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "HPTunnel connection", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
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
        const val ACTION_START_OWNER = "com.hptunnel.vpn.core.START_UNIFIED_VPN_OWNER"
        @Volatile private var currentInstance: UnifiedVpnService? = null
        @Volatile private var readyLatch = java.util.concurrent.CountDownLatch(1)

        internal fun currentControl(): IUnifiedVpnControl? = currentInstance?.control

        internal fun isReady(): Boolean = currentInstance != null && readyLatch.count == 0L

        internal fun awaitControl(timeoutMillis: Long): IUnifiedVpnControl {
            check(readyLatch.await(timeoutMillis, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                "HPTunnel VPN service did not enter foreground in time."
            }
            return currentControl() ?: error("HPTunnel VPN service is unavailable.")
        }
        const val ACTION_SESSION_REVOKED = "com.hptunnel.vpn.core.SESSION_REVOKED"
        const val ACTION_OWNER_DIED = "com.hptunnel.vpn.core.OWNER_DIED"
        const val EXTRA_PROTOCOL = "protocol"
        const val KEY_PROTOCOL = "protocol"
        const val EXTRA_SESSION_TOKEN = "session_token"
        const val KEY_SESSION = "session"
        const val KEY_MTU = "mtu"
        const val KEY_DNS = "dns_servers"
        const val KEY_APP_MODE = "app_mode"
        const val KEY_PACKAGES = "packages"
        const val KEY_METERED = "metered"
        const val APP_MODE_ALL = "all"
        const val APP_MODE_INCLUDE = "include"
        const val APP_MODE_EXCLUDE = "exclude"
        private const val CHANNEL_ID = "hptunnel_unified_vpn"
        private const val NOTIFICATION_ID = 7430
        private const val DEFAULT_MTU = 1400
    }
}
