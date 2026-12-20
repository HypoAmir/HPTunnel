package com.hptunnel.vpn.openvpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Context
import android.content.ComponentName
import android.content.ServiceConnection
import android.app.Service
import android.os.Bundle
import android.os.Binder
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.hptunnel.vpn.core.IUnifiedVpnControl
import com.hptunnel.vpn.core.UnifiedVpnService
import com.hptunnel.vpn.core.UnifiedVpnControlService
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.net.TrafficStats
import android.os.Build
import androidx.core.app.NotificationCompat
import com.hptunnel.vpn.MainActivity
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

class OpenVpnVpnService : Service() {

    // Started worker only; TUN and control Binder ownership stay in UnifiedVpnService.
    override fun onBind(intent: Intent?): IBinder? = null
    init { System.loadLibrary("hptunnel_openvpn") }
    @Volatile private var unifiedControl: IUnifiedVpnControl? = null
    @Volatile private var sessionToken: String? = null
    private val controlReady = CountDownLatch(1)
    // The central VPN owner closes this TUN session if the OpenVPN worker process dies.
    private val sessionOwnerToken = Binder()
    private var controlBound = false
    private val sessionRevokedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val revokedToken = intent?.getStringExtra(UnifiedVpnService.EXTRA_SESSION_TOKEN) ?: return
            if (revokedToken != sessionToken) return
            if (nativeHandle != 0L) nativeStop(nativeHandle) else stopTunnel()
        }
    }
    private val unifiedConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            unifiedControl = IUnifiedVpnControl.Stub.asInterface(service)
            controlReady.countDown()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            unifiedControl = null
            stopRequested = true
            val handle = nativeHandle
            if (handle != 0L) Thread { runCatching { nativeStop(handle) } }.start()
            else if (sessionToken != null) Thread { stopTunnel() }.start()
        }
    }

    override fun onCreate() {
        super.onCreate()
        controlBound = bindService(
            Intent(this, UnifiedVpnControlService::class.java).setAction(UnifiedVpnControlService.ACTION_BIND),
            unifiedConnection,
            Context.BIND_AUTO_CREATE
        )
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(
            sessionRevokedReceiver,
            IntentFilter(UnifiedVpnService.ACTION_SESSION_REVOKED),
            Context.RECEIVER_NOT_EXPORTED
        ) else registerReceiver(sessionRevokedReceiver, IntentFilter(UnifiedVpnService.ACTION_SESSION_REVOKED))
    }

    private fun control(): IUnifiedVpnControl {
        check(controlBound && controlReady.await(15, TimeUnit.SECONDS)) {
            "HPTunnel central VPN service is unavailable."
        }
        return unifiedControl ?: error("HPTunnel central VPN control binder was lost.")
    }

    private fun token(): String =
        sessionToken ?: error("OpenVPN has not initialized its central TUN session.")
    @Volatile private var nativeHandle = 0L
    @Volatile private var nativeStarting = false
    @Volatile private var stopRequested = false
    @Volatile private var statsPolling = false
    @Volatile private var statsGeneration = 0
    private val tunnelAddresses = ConcurrentHashMap.newKeySet<String>()
    private var customDns: List<String> = emptyList()
    private var customMtu: Int = 0
    private var ipv6Enabled: Boolean = true
    private var redirectGateway: Boolean = true
    private var blockOutsideDns: Boolean = true
    private var appMode: String = "all"
    private var routedPackages: ArrayList<String> = arrayListOf()
    external fun nativeStart(profile: String, username: String, password: String): Long
    external fun nativeStop(handle: Long)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRequested = true
                if (nativeHandle != 0L) nativeStop(nativeHandle)
                else if (!nativeStarting) stopTunnel()
            }
            ACTION_START -> {
                stopRequested = false
                nativeStarting = true
                startForeground(7433, notification("Starting OpenVPN…"))
                val profile = intent.getStringExtra(EXTRA_PROFILE).orEmpty()
                customDns = intent.getStringExtra(EXTRA_DNS).orEmpty().split(',').map(String::trim).filter(String::isNotBlank)
                customMtu = intent.getIntExtra(EXTRA_MTU, 0)
                ipv6Enabled = intent.getBooleanExtra(EXTRA_IPV6, true)
                redirectGateway = intent.getBooleanExtra(EXTRA_REDIRECT, true)
                blockOutsideDns = intent.getBooleanExtra(EXTRA_BLOCK_DNS, true)
                appMode = intent.getStringExtra(EXTRA_APP_MODE).orEmpty().ifBlank { "all" }
                routedPackages = intent.getStringArrayListExtra(EXTRA_PACKAGES) ?: arrayListOf()
                Thread {
                    val username = intent.getStringExtra(EXTRA_USERNAME).orEmpty()
                    val password = intent.getStringExtra(EXTRA_PASSWORD).orEmpty()
                    val result = runCatching { nativeStart(profile, username, password) }
                    nativeStarting = false
                    result.onSuccess { handle ->
                        if (handle == 0L) {
                            if (stopRequested) stopTunnel()
                            else { sendStatus(false, "OpenVPN could not initialize the profile."); stopTunnel() }
                        } else if (stopRequested) nativeStop(handle)
                        else nativeHandle = handle
                    }.onFailure {
                        if (stopRequested) stopTunnel()
                        else { sendStatus(false, it.message ?: "OpenVPN failed."); stopTunnel() }
                    }
                }.start()
            }
        }
        return START_NOT_STICKY
    }

    fun nativeTunBuilderNew(): Boolean {
        if (stopRequested) return false
        return runCatching {
            val options = Bundle().apply {
                putString(UnifiedVpnService.KEY_SESSION, "HPTunnel OpenVPN")
                putString(UnifiedVpnService.KEY_PROTOCOL, "OPENVPN")
                putInt(UnifiedVpnService.KEY_MTU, customMtu.takeIf { it in 576..9000 } ?: 1400)
                putString(UnifiedVpnService.KEY_APP_MODE, appMode)
                putStringArrayList(UnifiedVpnService.KEY_PACKAGES, routedPackages)
            }
            val api = control()
            val active = api.beginTun(options, sessionOwnerToken)
            sessionToken = active
            customDns.forEach { address ->
                if (!address.contains(':') || ipv6Enabled) {
                    check(api.addTunDnsServer(active, address))
                    if (blockOutsideDns) check(api.addTunRoute(active, address, if (address.contains(':')) 128 else 32))
                }
            }
            true
        }.onFailure {
            val active = sessionToken
            if (active != null) runCatching { control().closeTun(active) }
            sessionToken = null
        }.getOrDefault(false)
    }

    fun nativeTunAddAddress(ip: String, prefix: Int, ipv6: Boolean): Boolean = runCatching {
        if (ipv6 && !ipv6Enabled) return true
        val added = control().addTunAddress(token(), ip, prefix.coerceIn(0, if (ipv6) 128 else 32))
        if (added) tunnelAddresses.add(ip.substringBefore("%"))
        added
    }.getOrDefault(false)

    fun nativeTunRerouteGateway(v4: Boolean, v6: Boolean): Boolean = runCatching {
        if (!redirectGateway) return true
        val api = control()
        val active = token()
        if (v4 && !api.addTunRoute(active, "0.0.0.0", 0)) return false
        if (v6 && ipv6Enabled && !api.addTunRoute(active, "::", 0)) return false
        true
    }.getOrDefault(false)

    fun nativeTunAddRoute(ip: String, prefix: Int, metric: Int, ipv6: Boolean): Boolean = runCatching {
        if (ipv6 && !ipv6Enabled) return true
        control().addTunRoute(token(), ip, prefix.coerceIn(0, if (ipv6) 128 else 32))
    }.getOrDefault(false)

    fun nativeTunExcludeRoute(ip: String, prefix: Int, metric: Int, ipv6: Boolean): Boolean = runCatching {
        if (ipv6 && !ipv6Enabled) return true
        if (Build.VERSION.SDK_INT < 33) return true
        control().addTunExcludeRoute(token(), ip, prefix)
    }.getOrDefault(false)

    fun nativeTunAddDns(ip: String): Boolean = runCatching {
        if (customDns.isNotEmpty()) true
        else {
            if (ip.contains(':') && !ipv6Enabled) return true
            val active = token()
            val api = control()
            api.addTunDnsServer(active, ip) &&
                (!blockOutsideDns || api.addTunRoute(active, ip, if (ip.contains(':')) 128 else 32))
        }
    }.getOrDefault(false)

    fun nativeTunAddSearchDomain(domain: String): Boolean =
        runCatching { control().addTunSearchDomain(token(), domain) }.getOrDefault(false)

    fun nativeTunAllowFamily(family: Int): Boolean = runCatching {
        if (family == android.system.OsConstants.AF_INET6 && !ipv6Enabled) true
        else control().allowTunFamily(token(), family)
    }.getOrDefault(false)

    fun nativeTunSetMtu(mtu: Int): Boolean =
        runCatching { control().setTunMtu(token(), (if (customMtu in 576..9000) customMtu else mtu).coerceIn(576, 9000)) }
            .getOrDefault(false)

    fun nativeTunSetSessionName(name: String): Boolean =
        runCatching { control().setTunSessionName(token(), name.take(128)) }.getOrDefault(false)

    fun nativeTunEstablish(): Int = runCatching {
        if (stopRequested) return -1
        control().establishTun(token()).detachFd()
    }.getOrDefault(-1)

    fun nativeTunTeardown() {
        val active = sessionToken
        if (active != null) runCatching { control().closeTun(active) }
        sessionToken = null
    }

    fun nativeProtectSocket(fd: Int): Boolean = runCatching {
        if (fd < 0) return false
        ParcelFileDescriptor.fromFd(fd).use { control().protectSocket(token(), it) }
    }.getOrDefault(false)

    fun onNativeEvent(name: String, info: String, error: Boolean, fatal: Boolean) {
        when (name.uppercase()) {
            "CONNECTED" -> { updateNotification("OpenVPN connected"); startStatsPolling(); sendStatus(true, null) }
            "DISCONNECTED", "EXITING", "FATAL" -> {
                stopRequested = true
                nativeHandle = 0L
                sendStatus(false, info.ifBlank { if (error) "OpenVPN connection failed." else null })
                stopTunnel(notify = false)
            }
        }
    }
    fun onNativeLog(message: String) {
        sendBroadcast(Intent(ACTION_LOG).setPackage(packageName).putExtra(EXTRA_LOG, message.take(4000)))
    }
    private fun stopTunnel(notify: Boolean = true) {
        stopRequested = true
        stopStatsPolling()
        nativeHandle = 0L
        nativeTunTeardown()
        tunnelAddresses.clear()
        if (notify) sendStatus(false, null)
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }
    override fun onDestroy() {
        stopRequested = true
        if (nativeHandle != 0L) nativeStop(nativeHandle)
        stopTunnel()
        runCatching { unregisterReceiver(sessionRevokedReceiver) }
        if (controlBound) runCatching { unbindService(unifiedConnection) }
        super.onDestroy()
    }
    private fun startStatsPolling() {
        stopStatsPolling()
        val generation = statsGeneration
        statsPolling = true
        Thread {
            var baseline: Pair<Long, Long>? = null
            while (statsPolling && generation == statsGeneration) {
                val counters = readTunCounters()
                if (counters != null) {
                    if (baseline == null) baseline = counters
                    val start = baseline!!
                    sendStats((counters.first - start.first).coerceAtLeast(0L), (counters.second - start.second).coerceAtLeast(0L))
                }
                try { Thread.sleep(1000) } catch (_: InterruptedException) { break }
            }
        }.apply { name = "HPTunnel-OpenVPN-Stats"; isDaemon = true; start() }
    }

    private fun stopStatsPolling() {
        statsPolling = false
        statsGeneration += 1
    }

    private fun sendStats(rx: Long, tx: Long) {
        sendBroadcast(Intent(ACTION_STATS).setPackage(packageName)
            .putExtra(EXTRA_RX_BYTES, rx).putExtra(EXTRA_TX_BYTES, tx))
    }

    private fun readTunCounters(): Pair<Long, Long>? {
        val interfaces = runCatching { java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces()) }.getOrDefault(emptyList())
        val addressMatches = interfaces.filter { iface ->
            runCatching { java.util.Collections.list(iface.inetAddresses).any { it.hostAddress?.substringBefore("%")?.let { address -> address in tunnelAddresses } == true } }.getOrDefault(false)
        }
        val nameMatches = interfaces.filter { iface ->
            val name = iface.name.lowercase()
            name.startsWith("tun") || name.startsWith("vpn") || name.startsWith("tap") || name.startsWith("openvpn")
        }
        val candidates = (if (addressMatches.isNotEmpty()) addressMatches else nameMatches).distinctBy { it.name }
        if (candidates.isEmpty()) return null
        for (iface in candidates) {
            val rx = runCatching { TrafficStats.getRxBytes(iface.name) }.getOrDefault(-1L)
            val tx = runCatching { TrafficStats.getTxBytes(iface.name) }.getOrDefault(-1L)
            if (rx > 0L || tx > 0L) return rx.coerceAtLeast(0L) to tx.coerceAtLeast(0L)
        }
        val sysfs = candidates.fold(0L to 0L) { total, iface ->
            val base = java.io.File("/sys/class/net/" + iface.name + "/statistics")
            val rx = runCatching { java.io.File(base, "rx_bytes").readText().trim().toLong() }.getOrDefault(0L)
            val tx = runCatching { java.io.File(base, "tx_bytes").readText().trim().toLong() }.getOrDefault(0L)
            (total.first + rx) to (total.second + tx)
        }
        if (sysfs.first > 0L || sysfs.second > 0L) return sysfs
        return runCatching {
            val names = candidates.map { it.name }.toSet()
            java.io.File("/proc/net/dev").readLines().drop(2).mapNotNull { line ->
                val name = line.substringBefore(':').trim()
                if (name !in names) return@mapNotNull null
                val values = line.substringAfter(':', "").trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
                if (values.size < 9) null else values[0] to values[8]
            }.fold(0L to 0L) { total, value -> (total.first + value.first) to (total.second + value.second) }
        }.getOrNull()
    }

    private fun sendStatus(connected: Boolean, error: String?) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_CONNECTED, connected).putExtra(EXTRA_ERROR, error))
    }
    private fun notification(message: String): Notification {
        val channel = "hptunnel_openvpn"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel, "OpenVPN connection", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, channel).setSmallIcon(com.hptunnel.vpn.R.drawable.ic_hptunnel_mark)
            .setContentTitle("HPTunnel").setContentText(message).setContentIntent(open).setOngoing(true).build()
    }
    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(7433, notification(message))
    }
    companion object {
        const val ACTION_START = "com.hptunnel.vpn.openvpn.START"
        const val ACTION_STOP = "com.hptunnel.vpn.openvpn.STOP"
        const val ACTION_STATUS = "com.hptunnel.vpn.openvpn.STATUS"
        const val ACTION_STATS = "com.hptunnel.vpn.openvpn.STATS"
        const val EXTRA_RX_BYTES = "rx_bytes"
        const val EXTRA_TX_BYTES = "tx_bytes"
        const val ACTION_LOG = "com.hptunnel.vpn.openvpn.LOG"
        const val EXTRA_PROFILE = "profile"
        const val EXTRA_USERNAME = "username"
        const val EXTRA_PASSWORD = "password"
        const val EXTRA_DNS = "dns"
        const val EXTRA_MTU = "mtu"
        const val EXTRA_IPV6 = "ipv6"
        const val EXTRA_REDIRECT = "redirect"
        const val EXTRA_BLOCK_DNS = "block_dns"
        const val EXTRA_APP_MODE = "app_mode"
        const val EXTRA_PACKAGES = "packages"
        const val EXTRA_CONNECTED = "connected"
        const val EXTRA_ERROR = "error"
        const val EXTRA_LOG = "log"
    }
}
