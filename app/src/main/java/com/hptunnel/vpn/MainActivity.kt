package com.hptunnel.vpn

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import java.net.URL
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.hptunnel.vpn.ui.HPTunnelApp
import com.hptunnel.vpn.v2ray.V2RayVpnService
import com.hptunnel.vpn.openvpn.OpenVpnVpnService
import com.hptunnel.vpn.core.CoreConnectionState
import com.hptunnel.vpn.core.NetworkCoreOptions
import com.hptunnel.vpn.core.NetworkProtocol
import com.hptunnel.vpn.core.NetworkTrafficStats
import com.hptunnel.vpn.core.ProtocolAdapter
import com.hptunnel.vpn.core.ProtocolSession
import com.hptunnel.vpn.core.UnifiedNetworkCore
import kotlin.coroutines.resumeWithException

class MainActivity : ComponentActivity() {
    private lateinit var wireGuard: WireGuardController
    private val coreScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)
    private val unifiedNetworkCore by lazy {
        UnifiedNetworkCore(
            listOf(
                ActivityProtocolAdapter(NetworkProtocol.WIREGUARD),
                ActivityProtocolAdapter(NetworkProtocol.AMNEZIAWG),
                ActivityProtocolAdapter(NetworkProtocol.V2RAY),
                ActivityProtocolAdapter(NetworkProtocol.OPENVPN)
            )
        )
    }
    private val secureConfigStore by lazy { SecureConfigStore(this) }
    private val openVpnProfileStore by lazy { OpenVpnProfileStore(this) }
    private var pendingConfig: String? = null
    private var pendingProtocol: TunnelProtocol = TunnelProtocol.AUTO
    private var pendingOptions: TunnelOptions = TunnelOptions()
    private var pendingCallback: ((Result<Unit>) -> Unit)? = null
    private var pendingV2RayConfig: String? = null
    private var pendingV2RayDns: String = "1.1.1.1"
    private var pendingV2RayMtu: Int = 1400
    private var pendingV2RayAppMode: String = "all"
    private var pendingV2RayPackages: ArrayList<String> = arrayListOf()
    private var pendingV2RayIpv6: Boolean = true
    private var pendingV2RayCallback: ((Result<Unit>) -> Unit)? = null
    private var pendingV2RayDisconnect = false
    private var pendingOpenVpnConfig: String? = null
    private var pendingOpenVpnUsername: String = ""
    private var pendingOpenVpnPassword: String = ""
    private var pendingOpenVpnDns: String = ""
    private var pendingOpenVpnMtu: Int = 0
    private var pendingOpenVpnIpv6: Boolean = true
    private var pendingOpenVpnRedirect: Boolean = true
    private var pendingOpenVpnBlockDns: Boolean = true
    private var pendingOpenVpnAppMode: String = "all"
    private var pendingOpenVpnPackages: ArrayList<String> = arrayListOf()
    private var pendingOpenVpnCallback: ((Result<Unit>) -> Unit)? = null
    private var pendingOpenVpnDisconnect = false
    private var replacingOpenVpn = false
    private var pendingOpenVpnReplacement: (() -> Unit)? = null
    private val openVpnStatsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != OpenVpnVpnService.ACTION_STATS) return
            getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit()
                .putLong("openvpn_rx_bytes", intent.getLongExtra(OpenVpnVpnService.EXTRA_RX_BYTES, 0L))
                .putLong("openvpn_tx_bytes", intent.getLongExtra(OpenVpnVpnService.EXTRA_TX_BYTES, 0L))
                .apply()
        }
    }
    private val v2RayStatsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != V2RayVpnService.ACTION_STATS) return
            getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit()
                .putLong("v2ray_rx_bytes", intent.getLongExtra(V2RayVpnService.EXTRA_RX_BYTES, 0L))
                .putLong("v2ray_tx_bytes", intent.getLongExtra(V2RayVpnService.EXTRA_TX_BYTES, 0L))
                .apply()
        }
    }
    private val v2RayStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != V2RayVpnService.ACTION_STATUS) return
            val connected = intent.getBooleanExtra(V2RayVpnService.EXTRA_CONNECTED, false)
            getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit()
                .putBoolean("connected", connected).putBoolean("starting", false).apply()
            val error = intent.getStringExtra(V2RayVpnService.EXTRA_ERROR)
            val callback = pendingV2RayCallback
            pendingV2RayCallback = null
            if (callback != null) {
                when {
                    error != null -> callback(Result.failure(IllegalStateException(error)))
                    connected || pendingV2RayDisconnect -> callback(Result.success(Unit))
                    else -> callback(Result.failure(IllegalStateException("V2Ray disconnected before the connection was established.")))
                }
                pendingV2RayDisconnect = false
            } else if (!connected) {
                coreScope.launch {
                    unifiedNetworkCore.onSessionEnded(
                        NetworkProtocol.V2RAY,
                        error ?: "V2Ray worker disconnected unexpectedly."
                    )
                }
            }
        }
    }

    private val coreSessionEndedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val eventIntent = intent ?: return
            val action = eventIntent.action ?: return
            val rawProtocol = eventIntent.getStringExtra(com.hptunnel.vpn.core.UnifiedVpnService.EXTRA_PROTOCOL) ?: return
            val protocol = runCatching { NetworkProtocol.valueOf(rawProtocol) }.getOrNull() ?: return
            val reason = if (action == com.hptunnel.vpn.core.UnifiedVpnService.ACTION_OWNER_DIED) {
                "Protocol worker process exited unexpectedly."
            } else {
                "Android revoked the HPTunnel VPN session."
            }
            when (protocol) {
                NetworkProtocol.V2RAY -> {
                    val callback = pendingV2RayCallback
                    pendingV2RayCallback = null
                    if (callback != null) {
                        val stopping = pendingV2RayDisconnect
                        callback(if (stopping) Result.success(Unit) else Result.failure(IllegalStateException(reason)))
                    }
                    pendingV2RayDisconnect = false
                    getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit()
                        .putBoolean("connected", false).putBoolean("starting", false).apply()
                }
                NetworkProtocol.OPENVPN -> {
                    val callback = pendingOpenVpnCallback
                    pendingOpenVpnCallback = null
                    if (callback != null) {
                        val stopping = pendingOpenVpnDisconnect
                        callback(if (stopping) Result.success(Unit) else Result.failure(IllegalStateException(reason)))
                    }
                    pendingOpenVpnDisconnect = false
                    getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit()
                        .putBoolean("connected", false).putBoolean("starting", false).apply()
                }
                else -> Unit
            }
            coreScope.launch { unifiedNetworkCore.onSessionEnded(protocol, reason) }
        }
    }

    private val openVpnStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != OpenVpnVpnService.ACTION_STATUS) return
            val connected = intent.getBooleanExtra(OpenVpnVpnService.EXTRA_CONNECTED, false)
            getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit()
                .putBoolean("connected", connected).putBoolean("starting", false).apply()
            if (replacingOpenVpn && !connected) {
                replacingOpenVpn = false
                val replacement = pendingOpenVpnReplacement
                pendingOpenVpnReplacement = null
                if (replacement != null) {
                    getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit()
                        .putBoolean("starting", true).apply()
                    replacement()
                }
                return
            }
            val error = intent.getStringExtra(OpenVpnVpnService.EXTRA_ERROR)
            val callback = pendingOpenVpnCallback
            pendingOpenVpnCallback = null
            if (callback != null) {
                when { error != null -> callback(Result.failure(IllegalStateException(error)))
                    connected || pendingOpenVpnDisconnect -> callback(Result.success(Unit))
                    else -> callback(Result.failure(IllegalStateException("OpenVPN disconnected before connection was established."))) }
                pendingOpenVpnDisconnect = false
            } else if (!connected) {
                coreScope.launch {
                    unifiedNetworkCore.onSessionEnded(
                        NetworkProtocol.OPENVPN,
                        error ?: "OpenVPN worker disconnected unexpectedly."
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashRecorder()
        wireGuard = WireGuardController(this)
        val statusFilter = IntentFilter(V2RayVpnService.ACTION_STATUS)
        val openVpnFilter = IntentFilter(OpenVpnVpnService.ACTION_STATUS)
        val coreEndFilter = IntentFilter().apply {
            addAction(com.hptunnel.vpn.core.UnifiedVpnService.ACTION_SESSION_REVOKED)
            addAction(com.hptunnel.vpn.core.UnifiedVpnService.ACTION_OWNER_DIED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(v2RayStatusReceiver, statusFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(v2RayStatsReceiver, IntentFilter(V2RayVpnService.ACTION_STATS), Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(openVpnStatsReceiver, IntentFilter(OpenVpnVpnService.ACTION_STATS), Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(openVpnStatusReceiver, openVpnFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(coreSessionEndedReceiver, coreEndFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(v2RayStatusReceiver, statusFilter)
            registerReceiver(v2RayStatsReceiver, IntentFilter(V2RayVpnService.ACTION_STATS))
            registerReceiver(openVpnStatsReceiver, IntentFilter(OpenVpnVpnService.ACTION_STATS))
            registerReceiver(openVpnStatusReceiver, openVpnFilter)
            registerReceiver(coreSessionEndedReceiver, coreEndFilter)
        }
        val savedCrashReport = getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .getString(CRASH_REPORT_KEY, null)
        setContent {
            val crashReportToShare = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(savedCrashReport) }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFA9D7F5), onPrimary = Color(0xFF10253A),
                background = Color(0xFF0A111D), surface = Color(0xFF172638),
                onSurface = Color(0xFFEAF4FF)
            )) {
                HPTunnelApp()
                if (!crashReportToShare.value.isNullOrBlank()) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = {},
                        title = { androidx.compose.material3.Text("گزارش خطای برنامه") },
                        text = { androidx.compose.material3.Text("در اجرای قبلی برنامه خطایی رخ داده. گزارش آن را برای بررسی ارسال کن.") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "HPTunnel crash report")
                                    putExtra(Intent.EXTRA_TEXT, crashReportToShare.value)
                                }
                                startActivity(Intent.createChooser(shareIntent, "ارسال گزارش خطا"))
                                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE).edit().remove(CRASH_REPORT_KEY).apply()
                                crashReportToShare.value = null
                            }) { androidx.compose.material3.Text("ارسال گزارش") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE).edit().remove(CRASH_REPORT_KEY).apply()
                                crashReportToShare.value = null
                            }) { androidx.compose.material3.Text("فعلاً نه") }
                        }
                    )
                }
            }
        }
    }

    private inner class ActivityProtocolAdapter(
        override val protocol: NetworkProtocol
    ) : ProtocolAdapter {
        override suspend fun start(profile: String, options: NetworkCoreOptions): ProtocolSession {
            when (protocol) {
                NetworkProtocol.WIREGUARD, NetworkProtocol.AMNEZIAWG -> {
                    val selected = options.protocolOptions["wireguardProtocol"]
                        ?.let { runCatching { TunnelProtocol.valueOf(it) }.getOrNull() }
                        ?: if (protocol == NetworkProtocol.AMNEZIAWG) TunnelProtocol.AMNEZIAWG else TunnelProtocol.WIREGUARD
                    awaitCoreResult { callback ->
                        startWireGuardAfterStoppingOtherTunnels(
                            profile,
                            selected,
                            TunnelOptions(
                                dnsServers = options.dnsServers.joinToString(","),
                                mtu = options.mtu,
                                includedApplications = options.allowedApplications,
                                excludedApplications = options.disallowedApplications
                            ),
                            callback
                        )
                    }
                }
                NetworkProtocol.V2RAY -> {
                    pendingV2RayConfig = profile
                    pendingV2RayDns = options.dnsServers.joinToString(",").ifBlank { "1.1.1.1" }
                    pendingV2RayMtu = options.mtu ?: 1400
                    pendingV2RayIpv6 = options.ipv6Enabled
                    pendingV2RayAppMode = options.protocolOptions["appMode"] ?: appModeFor(options)
                    pendingV2RayPackages = ArrayList(packagesFor(options))
                    pendingV2RayDisconnect = false
                    getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit()
                        .putBoolean("connected", false).putBoolean("starting", true).apply()
                    awaitCoreResult { callback ->
                        pendingV2RayCallback = callback
                        launchV2RayService()
                    }
                }
                NetworkProtocol.OPENVPN -> {
                    pendingOpenVpnConfig = profile
                    pendingOpenVpnUsername = options.protocolOptions["username"].orEmpty()
                    pendingOpenVpnPassword = options.protocolOptions["password"].orEmpty()
                    pendingOpenVpnDns = options.dnsServers.joinToString(",")
                    pendingOpenVpnMtu = options.mtu ?: 0
                    pendingOpenVpnIpv6 = options.ipv6Enabled
                    pendingOpenVpnRedirect = options.protocolOptions["redirectGateway"]?.toBooleanStrictOrNull() ?: true
                    pendingOpenVpnBlockDns = options.protocolOptions["blockOutsideDns"]?.toBooleanStrictOrNull() ?: true
                    pendingOpenVpnAppMode = options.protocolOptions["appMode"] ?: appModeFor(options)
                    pendingOpenVpnPackages = ArrayList(packagesFor(options))
                    pendingOpenVpnDisconnect = false
                    awaitCoreResult { callback ->
                        pendingOpenVpnCallback = callback
                        launchOpenVpnService()
                    }
                }
            }

            return object : ProtocolSession {
                override suspend fun stop() {
                    when (protocol) {
                        NetworkProtocol.WIREGUARD, NetworkProtocol.AMNEZIAWG ->
                            awaitCoreResult { wireGuard.disconnect(it) }
                        NetworkProtocol.V2RAY -> stopV2RayForCore()
                        NetworkProtocol.OPENVPN -> stopOpenVpnForCore()
                    }
                }

                override suspend fun readStats(): NetworkTrafficStats {
                    return when (protocol) {
                        NetworkProtocol.WIREGUARD, NetworkProtocol.AMNEZIAWG -> {
                            val stats = awaitCoreResult<TunnelStats> { wireGuard.readStats(it) }
                            NetworkTrafficStats(stats.rxBytes, stats.txBytes)
                        }
                        NetworkProtocol.V2RAY -> {
                            val prefs = getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE)
                            NetworkTrafficStats(
                                prefs.getLong("v2ray_rx_bytes", 0L),
                                prefs.getLong("v2ray_tx_bytes", 0L)
                            )
                        }
                        NetworkProtocol.OPENVPN -> {
                            val prefs = getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE)
                            NetworkTrafficStats(
                                prefs.getLong("openvpn_rx_bytes", 0L),
                                prefs.getLong("openvpn_tx_bytes", 0L)
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun <T> awaitCoreResult(
        register: ((Result<T>) -> Unit) -> Unit
    ): T = suspendCancellableCoroutine { continuation ->
        register { result ->
            if (continuation.isActive) {
                result.fold(
                    onSuccess = { continuation.resume(it) },
                    onFailure = { continuation.resumeWithException(it) }
                )
            }
        }
    }

    private fun appModeFor(options: NetworkCoreOptions): String = when {
        options.allowedApplications.isNotEmpty() -> "include"
        options.disallowedApplications.isNotEmpty() -> "exclude"
        else -> "all"
    }

    private fun packagesFor(options: NetworkCoreOptions): Set<String> =
        if (options.allowedApplications.isNotEmpty()) options.allowedApplications else options.disallowedApplications

    private fun startThroughUnifiedCore(
        protocol: NetworkProtocol,
        profile: String,
        options: NetworkCoreOptions,
        callback: (Result<Unit>) -> Unit
    ) {
        coreScope.launch {
            val result = runCatching { unifiedNetworkCore.connect(protocol, profile, options) }
            callback(result)
        }
    }

    private fun disconnectThroughUnifiedCore(callback: (Result<Unit>) -> Unit) {
        coreScope.launch {
            val result = runCatching { unifiedNetworkCore.disconnect() }
            callback(result)
        }
    }

    private suspend fun stopV2RayForCore() {
        awaitCoreResult { callback ->
            pendingV2RayCallback = callback
            pendingV2RayDisconnect = true
            startService(Intent(this, V2RayVpnService::class.java).setAction(V2RayVpnService.ACTION_STOP))
        }
    }

    private suspend fun stopOpenVpnForCore() {
        awaitCoreResult { callback ->
            pendingOpenVpnCallback = callback
            pendingOpenVpnDisconnect = true
            startService(Intent(this, OpenVpnVpnService::class.java).setAction(OpenVpnVpnService.ACTION_STOP))
        }
    }

    private fun installCrashRecorder() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = buildString {
                    appendLine("HPTunnel crash report")
                    appendLine("Time: " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()))
                    appendLine("Android: " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")")
                    appendLine("Device: " + Build.MANUFACTURER + " " + Build.MODEL)
                    appendLine("Thread: " + thread.name)
                    appendLine()
                    appendLine(android.util.Log.getStackTraceString(throwable))
                }
                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE).edit().putString(CRASH_REPORT_KEY, report).commit()
            } catch (_: Throwable) {
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val CRASH_PREFS = "hptunnel_crash_reports"
        private const val CRASH_REPORT_KEY = "latest_crash_report"
        private const val VPN_PERMISSION_REQUEST = 7401
        private const val XRAY_VPN_PERMISSION_REQUEST = 7402
    }

    fun connectWireGuard(
        config: String,
        protocol: TunnelProtocol = TunnelProtocol.AUTO,
        options: TunnelOptions = TunnelOptions(),
        callback: (Result<Unit>) -> Unit
    ) {
        val permissionIntent = android.net.VpnService.prepare(this)
        if (permissionIntent != null) {
            pendingConfig = config
            pendingProtocol = protocol
            pendingOptions = options
            pendingCallback = callback
            @Suppress("DEPRECATION")
            startActivityForResult(permissionIntent, VPN_PERMISSION_REQUEST)
        } else {
            val family = runCatching { AmneziaConfig.resolve(config, protocol) }.getOrNull()
            val coreProtocol = if (family == AmneziaConfig.Family.AMNEZIAWG) NetworkProtocol.AMNEZIAWG else NetworkProtocol.WIREGUARD
            startThroughUnifiedCore(
                coreProtocol,
                config,
                NetworkCoreOptions(
                    mtu = options.mtu,
                    dnsServers = options.dnsServers.split(',', ';', '\n').map(String::trim).filter(String::isNotBlank),
                    allowedApplications = options.includedApplications,
                    disallowedApplications = options.excludedApplications,
                    protocolOptions = mapOf("wireguardProtocol" to protocol.name)
                ),
                callback
            )
        }
    }

    private fun startWireGuardAfterStoppingOtherTunnels(
        config: String,
        protocol: TunnelProtocol,
        options: TunnelOptions,
        callback: (Result<Unit>) -> Unit
    ) {
        val startWireGuard = { wireGuard.connect(config, protocol, options, callback) }
        val stopXrayThenStart: () -> Unit = {
            val xrayState = getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE)
            val xrayActive = xrayState.getBoolean("connected", false) || xrayState.getBoolean("starting", false)
            if (xrayActive) {
                disconnectV2Ray { result ->
                    result.onSuccess { startWireGuard() }
                    result.onFailure { callback(Result.failure(it)) }
                }
            } else startWireGuard()
        }
        val openVpnState = getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE)
        val openVpnActive = openVpnState.getBoolean("connected", false) || openVpnState.getBoolean("starting", false)
        if (openVpnActive) {
            disconnectOpenVpn { result ->
                result.onSuccess { stopXrayThenStart() }
                result.onFailure { callback(Result.failure(it)) }
            }
        } else stopXrayThenStart()
    }

    fun disconnectWireGuard(callback: (Result<Unit>) -> Unit) {
        val status = unifiedNetworkCore.status()
        if (status.protocol in setOf(NetworkProtocol.WIREGUARD, NetworkProtocol.AMNEZIAWG) &&
            status.state in setOf(CoreConnectionState.CONNECTING, CoreConnectionState.CONNECTED, CoreConnectionState.FAILED)
        ) disconnectThroughUnifiedCore(callback) else wireGuard.disconnect(callback)
    }

    fun connectV2Ray(
        config: String,
        dns: String = "1.1.1.1",
        mtu: Int = 1400,
        appMode: String = "all",
        packages: List<String> = emptyList(),
        callback: (Result<Unit>) -> Unit
    ) = connectV2RayWithIpv6(config, dns, mtu, appMode, packages, true, callback)

    fun connectV2RayWithIpv6(
        config: String,
        dns: String = "1.1.1.1",
        mtu: Int = 1400,
        appMode: String = "all",
        packages: List<String> = emptyList(),
        ipv6Enabled: Boolean,
        callback: (Result<Unit>) -> Unit
    ) {
        pendingV2RayConfig = config
        pendingV2RayDns = dns
        pendingV2RayMtu = mtu
        pendingV2RayAppMode = appMode
        pendingV2RayPackages = ArrayList(packages)
        pendingV2RayIpv6 = ipv6Enabled
        pendingV2RayCallback = callback
        pendingV2RayDisconnect = false
        getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit()
            .putBoolean("connected", false).putBoolean("starting", true).apply()
        val permission = android.net.VpnService.prepare(this)
        if (permission != null) {
            @Suppress("DEPRECATION")
            startActivityForResult(permission, XRAY_VPN_PERMISSION_REQUEST)
        } else {
            pendingV2RayCallback = null
            startThroughUnifiedCore(
                NetworkProtocol.V2RAY,
                config,
                NetworkCoreOptions(
                    mtu = mtu,
                    dnsServers = dns.split(',', ';').map(String::trim).filter(String::isNotBlank),
                    allowedApplications = if (appMode == "include") packages.toSet() else emptySet(),
                    disallowedApplications = if (appMode == "exclude") packages.toSet() else emptySet(),
                    ipv6Enabled = ipv6Enabled,
                    protocolOptions = mapOf("appMode" to appMode)
                ),
                callback
            )
        }
    }

    private fun launchV2RayService() {
        val config = pendingV2RayConfig ?: run {
            getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit().putBoolean("starting", false).apply()
            pendingV2RayCallback?.invoke(Result.failure(IllegalStateException("V2Ray config is missing.")))
            pendingV2RayCallback = null
            return
        }
        // Stop any existing owner before the central TUN is allocated for Xray.
        val startXray = {
            wireGuard.disconnect { result ->
                result.onFailure {
                    getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit().putBoolean("starting", false).apply()
                    pendingV2RayCallback?.invoke(Result.failure(it))
                    pendingV2RayCallback = null
                    return@disconnect
                }
                val intent = Intent(this, V2RayVpnService::class.java).apply {
                    action = V2RayVpnService.ACTION_START
                    putExtra(V2RayVpnService.EXTRA_CONFIG, config)
                    putExtra(V2RayVpnService.EXTRA_DNS, pendingV2RayDns)
                    putExtra(V2RayVpnService.EXTRA_MTU, pendingV2RayMtu)
                    putExtra(V2RayVpnService.EXTRA_APP_MODE, pendingV2RayAppMode)
                    putStringArrayListExtra(V2RayVpnService.EXTRA_PACKAGES, pendingV2RayPackages)
                    putExtra(V2RayVpnService.EXTRA_IPV6, pendingV2RayIpv6)
                }
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            }
        }
        val openVpnState = getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE)
        val openVpnActive = openVpnState.getBoolean("connected", false) || openVpnState.getBoolean("starting", false)
        if (openVpnActive) {
            disconnectOpenVpn { result ->
                result.onSuccess { startXray() }
                result.onFailure {
                    getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit().putBoolean("starting", false).apply()
                    pendingV2RayCallback?.invoke(Result.failure(it))
                    pendingV2RayCallback = null
                }
            }
        } else startXray()
    }


    fun connectOpenVpn(
        config: String,
        username: String = "",
        password: String = "",
        dnsServers: String = "",
        mtu: Int? = null,
        ipv6Enabled: Boolean = true,
        redirectGateway: Boolean = true,
        blockOutsideDns: Boolean = true,
        appMode: String = "all",
        packages: List<String> = emptyList(),
        callback: (Result<Unit>) -> Unit
    ) {
        getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit()
            .putLong("openvpn_rx_bytes", 0L).putLong("openvpn_tx_bytes", 0L).apply()
        pendingOpenVpnConfig = config
        pendingOpenVpnUsername = username
        pendingOpenVpnPassword = password
        pendingOpenVpnDns = dnsServers
        pendingOpenVpnMtu = mtu ?: 0
        pendingOpenVpnIpv6 = ipv6Enabled
        pendingOpenVpnRedirect = redirectGateway
        pendingOpenVpnBlockDns = blockOutsideDns
        pendingOpenVpnAppMode = appMode
        pendingOpenVpnPackages = ArrayList(packages)
        pendingOpenVpnCallback = callback
        pendingOpenVpnDisconnect = false
        val permission = android.net.VpnService.prepare(this)
        if (permission != null) {
            @Suppress("DEPRECATION")
            startActivityForResult(permission, 7403)
        } else {
            pendingOpenVpnCallback = null
            startThroughUnifiedCore(
                NetworkProtocol.OPENVPN,
                config,
                NetworkCoreOptions(
                    mtu = mtu,
                    dnsServers = dnsServers.split(',', ';').map(String::trim).filter(String::isNotBlank),
                    allowedApplications = if (appMode == "include") packages.toSet() else emptySet(),
                    disallowedApplications = if (appMode == "exclude") packages.toSet() else emptySet(),
                    ipv6Enabled = ipv6Enabled,
                    protocolOptions = mapOf(
                        "username" to username,
                        "password" to password,
                        "appMode" to appMode,
                        "redirectGateway" to redirectGateway.toString(),
                        "blockOutsideDns" to blockOutsideDns.toString()
                    )
                ),
                callback
            )
        }
    }
    private fun launchOpenVpnService() {
        val config = pendingOpenVpnConfig
        if (config.isNullOrBlank()) { pendingOpenVpnCallback?.invoke(Result.failure(IllegalStateException("OpenVPN profile is empty."))); pendingOpenVpnCallback = null; return }
        val start = {
            wireGuard.disconnect { result ->
                result.onFailure { pendingOpenVpnCallback?.invoke(Result.failure(it)); pendingOpenVpnCallback = null }
                    .onSuccess {
                        getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit()
                            .putBoolean("starting", true).apply()
                        val intent = Intent(this, OpenVpnVpnService::class.java).apply {
                            action = OpenVpnVpnService.ACTION_START
                            putExtra(OpenVpnVpnService.EXTRA_PROFILE, config)
                            putExtra(OpenVpnVpnService.EXTRA_USERNAME, pendingOpenVpnUsername)
                            putExtra(OpenVpnVpnService.EXTRA_PASSWORD, pendingOpenVpnPassword)
                            putExtra(OpenVpnVpnService.EXTRA_DNS, pendingOpenVpnDns)
                            putExtra(OpenVpnVpnService.EXTRA_MTU, pendingOpenVpnMtu)
                            putExtra(OpenVpnVpnService.EXTRA_IPV6, pendingOpenVpnIpv6)
                            putExtra(OpenVpnVpnService.EXTRA_REDIRECT, pendingOpenVpnRedirect)
                            putExtra(OpenVpnVpnService.EXTRA_BLOCK_DNS, pendingOpenVpnBlockDns)
                            putExtra(OpenVpnVpnService.EXTRA_APP_MODE, pendingOpenVpnAppMode)
                            putStringArrayListExtra(OpenVpnVpnService.EXTRA_PACKAGES, pendingOpenVpnPackages)
                        }
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                    }
            }
        }
        val startAfterExistingOpenVpnStops = {
            val state = getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE)
            val alreadyRunning = state.getBoolean("connected", false) || state.getBoolean("starting", false)
            if (alreadyRunning) {
                pendingOpenVpnReplacement = start
                replacingOpenVpn = true
                startService(Intent(this, OpenVpnVpnService::class.java).setAction(OpenVpnVpnService.ACTION_STOP))
            } else start()
        }
        val xrayState = getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE)
        if (xrayState.getBoolean("connected", false) || xrayState.getBoolean("starting", false)) {
            disconnectV2Ray { result ->
                result.onSuccess { startAfterExistingOpenVpnStops() }
                result.onFailure {
                    pendingOpenVpnCallback?.invoke(Result.failure(it))
                    pendingOpenVpnCallback = null
                }
            }
        } else startAfterExistingOpenVpnStops()
    }
    fun disconnectOpenVpn(callback: (Result<Unit>) -> Unit) {
        val status = unifiedNetworkCore.status()
        if (status.protocol == NetworkProtocol.OPENVPN &&
            status.state in setOf(CoreConnectionState.CONNECTED, CoreConnectionState.FAILED)
        ) disconnectThroughUnifiedCore(callback)
        else {
            pendingOpenVpnCallback = callback
            pendingOpenVpnDisconnect = true
            startService(Intent(this, OpenVpnVpnService::class.java).setAction(OpenVpnVpnService.ACTION_STOP))
        }
    }

    fun disconnectV2Ray(callback: (Result<Unit>) -> Unit) {
        val status = unifiedNetworkCore.status()
        if (status.protocol == NetworkProtocol.V2RAY &&
            status.state in setOf(CoreConnectionState.CONNECTED, CoreConnectionState.FAILED)
        ) disconnectThroughUnifiedCore(callback)
        else {
            pendingV2RayCallback = callback
            pendingV2RayDisconnect = true
            startService(Intent(this, V2RayVpnService::class.java).setAction(V2RayVpnService.ACTION_STOP))
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(v2RayStatusReceiver) }
        runCatching { unregisterReceiver(v2RayStatsReceiver) }
        runCatching { unregisterReceiver(openVpnStatsReceiver) }
        runCatching { unregisterReceiver(openVpnStatusReceiver) }
        runCatching { unregisterReceiver(coreSessionEndedReceiver) }
        super.onDestroy()
    }
    fun saveOpenVpnProfile(id: String, config: String, displayName: String? = null) = openVpnProfileStore.save(id, config, displayName)
    fun loadOpenVpnProfiles(): List<OpenVpnProfile> = openVpnProfileStore.list()
    fun loadActiveOpenVpnProfile(): OpenVpnProfile? = openVpnProfileStore.loadActive()
    fun setActiveOpenVpnProfile(id: String?) = openVpnProfileStore.setActive(id)
    fun deleteOpenVpnProfile(id: String) = openVpnProfileStore.delete(id)
    fun saveConfig(config: String) = secureConfigStore.save(config)
    fun loadConfig(): String? = secureConfigStore.load()
    fun clearConfig() = secureConfigStore.clear()
    fun saveProfile(id: String, config: String, displayName: String? = null) = secureConfigStore.saveProfile(id, config, displayName)
    fun loadProfiles(): List<StoredProfile> = secureConfigStore.listProfiles()
    fun deleteProfile(id: String) = secureConfigStore.deleteProfile(id)
    fun setActiveProfile(id: String) = secureConfigStore.setActiveProfileId(id)
    fun setProfileProtocol(id: String, protocol: TunnelProtocol) = secureConfigStore.setProfileProtocol(id, protocol)
    fun saveLatencies(map: Map<String, Long>) = secureConfigStore.saveLatencies(map)

    fun pingAllProfiles(profiles: List<StoredProfile>, callback: (Result<Map<String, Long?>>) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val result = runCatching {
                val values = linkedMapOf<String, Long?>()
                profiles.forEach { profile ->
                    val endpoint = profile.endpoint.substringAfter("@", profile.endpoint)
                    val hostPort = endpoint.substringBefore("/")
                    val host = if (hostPort.startsWith("[")) hostPort.substringAfter("[").substringBefore("]") else hostPort.substringBeforeLast(":", hostPort)
                    val latency = runCatching {
                        val address = InetAddress.getByName(host)
                        val started = System.nanoTime()
                        if (address.isReachable(1800)) ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L) else null
                    }.getOrNull()
                    values[profile.id] = latency
                }
                secureConfigStore.saveLatencies(values)
                values
            }
            withContext(Dispatchers.Main) { callback(result) }
        }
    }
    fun pingAllOpenVpnProfiles(profiles: List<OpenVpnProfile>, callback: (Result<Map<String, Long?>>) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val result = runCatching {
                val values = linkedMapOf<String, Long?>()
                profiles.forEach { profile ->
                    val remotes = Regex("(?im)^\\s*remote\\s+(\\S+)(?:\\s+(\\d+))?(?:\\s+(tcp(?:-client)?|udp))?").findAll(profile.config).toList()
                    val defaultProto = Regex("(?im)^\\s*proto\\s+(tcp(?:-client)?|udp)\\s*$").find(profile.config)?.groupValues?.getOrNull(1)?.lowercase() ?: "udp"
                    val attempts = remotes.mapNotNull { match ->
                        val host = match.groupValues[1].trim('[', ']')
                        val port = match.groupValues[2].toIntOrNull() ?: 1194
                        val proto = match.groupValues[3].ifBlank { defaultProto }.lowercase()
                        runCatching {
                            val address = InetAddress.getByName(host)
                            val started = System.nanoTime()
                            val reachable = if (proto.startsWith("tcp")) {
                                Socket().use { socket ->
                                    socket.connect(InetSocketAddress(address, port), 2500)
                                    true
                                }
                            } else address.isReachable(1800)
                            if (reachable) ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L) else null
                        }.getOrNull()
                    }
                    values[profile.id] = attempts.filterNotNull().minOrNull()
                }
                values
            }
            withContext(Dispatchers.Main) { callback(result) }
        }
    }

    private fun readUnifiedStats(
        expected: Set<NetworkProtocol>,
        fallback: () -> Unit,
        callback: (Result<TunnelStats>) -> Unit
    ) {
        val status = unifiedNetworkCore.status()
        if (status.state != CoreConnectionState.CONNECTED || status.protocol !in expected) {
            fallback()
            return
        }
        coreScope.launch {
            val result = runCatching {
                unifiedNetworkCore.readStats().let {
                    TunnelStats(it.receivedBytes, it.transmittedBytes, it.latencyMillis)
                }
            }
            callback(result)
        }
    }

    fun readTunnelStats(callback: (Result<TunnelStats>) -> Unit) =
        readUnifiedStats(setOf(NetworkProtocol.WIREGUARD, NetworkProtocol.AMNEZIAWG), { wireGuard.readStats(callback) }, callback)

    fun readV2RayStats(callback: (Result<TunnelStats>) -> Unit) =
        readUnifiedStats(setOf(NetworkProtocol.V2RAY), {
            val prefs = getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE)
            callback(Result.success(TunnelStats(
                prefs.getLong("v2ray_rx_bytes", 0L),
                prefs.getLong("v2ray_tx_bytes", 0L),
                null
            )))
        }, callback)

    fun readOpenVpnStats(callback: (Result<TunnelStats>) -> Unit) =
        readUnifiedStats(setOf(NetworkProtocol.OPENVPN), {
            val prefs = getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE)
            callback(Result.success(TunnelStats(
                prefs.getLong("openvpn_rx_bytes", 0L),
                prefs.getLong("openvpn_tx_bytes", 0L),
                null
            )))
        }, callback)
    fun runProfileComparison(profiles: List<StoredProfile>, restoreConfig: String, callback: (Result<ProfileComparisonReport>) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val result = runCatching {
                require(profiles.size >= 2) { "At least two saved profiles are required." }
                require(restoreConfig.isNotBlank()) { "Original profile config is missing; comparison was not started." }
                val rows = mutableListOf<ProfileComparison>()
                var restored = false
                var restoreError: String? = null
                var comparisonError: Throwable? = null

                // Each candidate is isolated: a failed candidate is recorded and does not stop later tests.
                try {
                    awaitDisconnect()
                    for (profile in profiles) {
                        val rounds = mutableListOf<DiagnosticsResult>()
                        try {
                            val connectStartedAt = System.currentTimeMillis()
                            awaitConnect(profile.config, runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.AUTO))
                            delay(1500) // Allow WireGuard routes and DNS to settle.
                            repeat(2) { round ->
                                val measurement = TunnelDiagnostics.run()
                                val freshHandshake = awaitFreshHandshake(connectStartedAt, 12_000L)
                                rounds += if (freshHandshake) measurement else measurement.copy(
                                    latencyMs = null,
                                    score = 0,
                                    notes = measurement.notes + "No fresh WireGuard peer handshake observed; this round is excluded from ranking."
                                )
                                if (round == 0) delay(1500)
                            }
                        } catch (e: Exception) {
                            if (rounds.isEmpty()) {
                                rows += ProfileComparison(
                                    profile.id, profile.name, profile.endpoint,
                                    null, null, null, null, null, null, 0, 2,
                                    listOf("Tunnel/test failed: ${e.message ?: e.javaClass.simpleName}")
                                )
                            } else {
                                rounds += DiagnosticsResult(
                                    null, null, 100, null, null, 0, System.currentTimeMillis(),
                                    listOf("Second test round failed: ${e.message ?: e.javaClass.simpleName}")
                                )
                            }
                        } finally {
                            runCatching { awaitDisconnect() }
                        }
                        if (rounds.isNotEmpty()) {
                            rows += ProfileComparisonEngine.combine(profile.id, profile.name, profile.endpoint, rounds)
                        }
                    }
                } catch (e: Exception) {
                    comparisonError = e
                } finally {
                    // Always attempt to put the original user-selected tunnel back, even after an unexpected failure.
                    try {
                        awaitDisconnect()
                        val active = secureConfigStore.listProfiles().firstOrNull { it.config == restoreConfig }
                        awaitConnect(restoreConfig, active?.let { runCatching { TunnelProtocol.valueOf(it.protocolOverride) }.getOrDefault(TunnelProtocol.AUTO) } ?: TunnelProtocol.AUTO)
                        restored = true
                    } catch (e: Exception) {
                        restoreError = e.message ?: "Could not restore the original tunnel"
                    }
                }

                if (comparisonError != null && rows.isEmpty()) throw comparisonError!!
                val ranked = ProfileComparisonEngine.rank(rows)
                val latencyMap = ranked.mapNotNull { row ->
                    row.latencyMs?.let { row.profileId to it }
                }.toMap()
                if (latencyMap.isNotEmpty()) secureConfigStore.saveLatencies(latencyMap)
                ProfileComparisonReport(
                    ranked,
                    ranked.firstOrNull { it.score != null }?.profileId,
                    restored,
                    listOfNotNull(restoreError, comparisonError?.let { "Comparison interrupted: ${it.message ?: it.javaClass.simpleName}" }).joinToString("; ").ifBlank { null }
                )
            }
            withContext(Dispatchers.Main) { callback(result) }
        }
    }

    private suspend fun awaitConnect(config: String, protocol: TunnelProtocol = TunnelProtocol.AUTO) = suspendCancellableCoroutine<Unit> { continuation ->
        wireGuard.connect(config, protocol) { result ->
            if (continuation.isActive) result.fold({ continuation.resume(Unit) }, { continuation.resumeWith(Result.failure(it)) })
        }
    }

    private suspend fun awaitDisconnect() = suspendCancellableCoroutine<Unit> { continuation ->
        wireGuard.disconnect { result ->
            if (continuation.isActive) result.fold({ continuation.resume(Unit) }, { continuation.resumeWith(Result.failure(it)) })
        }
    }

    private suspend fun awaitFreshHandshake(connectStartedAt: Long, timeoutMillis: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            val stats = suspendCancellableCoroutine<TunnelStats?> { continuation ->
                wireGuard.readStats { result ->
                    if (continuation.isActive) continuation.resume(result.getOrNull())
                }
            }
            if ((stats?.lastHandshakeMillis ?: 0L) >= connectStartedAt) return true
            delay(500)
        }
        return false
    }

    fun runTunnelDiagnostics(callback: (Result<DiagnosticsResult>) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val result = runCatching { TunnelDiagnostics.run() }
            withContext(Dispatchers.Main) { callback(result) }
        }
    }
    fun fetchPublicIp(callback: (Result<String>) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val result = runCatching { URL("https://api.ipify.org").openConnection().apply { connectTimeout = 5000; readTimeout = 5000 }.getInputStream().bufferedReader().use { it.readText().trim() } }
            withContext(Dispatchers.Main) { callback(result) }
        }
    }

    @Deprecated("Deprecated by Android; retained for WireGuard VPN consent flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7403) {
            if (resultCode == Activity.RESULT_OK) {
                val callback = pendingOpenVpnCallback
                pendingOpenVpnCallback = null
                if (callback != null) startThroughUnifiedCore(
                    NetworkProtocol.OPENVPN,
                    pendingOpenVpnConfig.orEmpty(),
                    NetworkCoreOptions(
                        mtu = pendingOpenVpnMtu.takeIf { it > 0 },
                        dnsServers = pendingOpenVpnDns.split(',', ';').map(String::trim).filter(String::isNotBlank),
                        allowedApplications = if (pendingOpenVpnAppMode == "include") pendingOpenVpnPackages.toSet() else emptySet(),
                        disallowedApplications = if (pendingOpenVpnAppMode == "exclude") pendingOpenVpnPackages.toSet() else emptySet(),
                        ipv6Enabled = pendingOpenVpnIpv6,
                        protocolOptions = mapOf(
                            "username" to pendingOpenVpnUsername,
                            "password" to pendingOpenVpnPassword,
                            "appMode" to pendingOpenVpnAppMode,
                            "redirectGateway" to pendingOpenVpnRedirect.toString(),
                            "blockOutsideDns" to pendingOpenVpnBlockDns.toString()
                        )
                    ),
                    callback
                )
            } else {
                getSharedPreferences("hptunnel_openvpn_state", Context.MODE_PRIVATE).edit().putBoolean("starting", false).apply()
                pendingOpenVpnCallback?.invoke(Result.failure(IllegalStateException("VPN permission was not granted.")))
                pendingOpenVpnCallback = null
            }
            return
        }
        if (requestCode == XRAY_VPN_PERMISSION_REQUEST) {
            if (resultCode == Activity.RESULT_OK) {
                val callback = pendingV2RayCallback
                pendingV2RayCallback = null
                if (callback != null) startThroughUnifiedCore(
                    NetworkProtocol.V2RAY,
                    pendingV2RayConfig.orEmpty(),
                    NetworkCoreOptions(
                        mtu = pendingV2RayMtu,
                        dnsServers = pendingV2RayDns.split(',', ';').map(String::trim).filter(String::isNotBlank),
                        allowedApplications = if (pendingV2RayAppMode == "include") pendingV2RayPackages.toSet() else emptySet(),
                        disallowedApplications = if (pendingV2RayAppMode == "exclude") pendingV2RayPackages.toSet() else emptySet(),
                        ipv6Enabled = pendingV2RayIpv6,
                        protocolOptions = mapOf("appMode" to pendingV2RayAppMode)
                    ),
                    callback
                )
            } else {
                getSharedPreferences("hptunnel_v2ray_state", Context.MODE_PRIVATE).edit().putBoolean("starting", false).apply()
                pendingV2RayCallback?.invoke(Result.failure(IllegalStateException("VPN permission was not granted.")))
                pendingV2RayCallback = null
            }
            return
        }
        if (requestCode == VPN_PERMISSION_REQUEST) {
            val config = pendingConfig
            val callback = pendingCallback
            pendingConfig = null
            pendingCallback = null
            if (resultCode == Activity.RESULT_OK && config != null && callback != null) {
                val family = runCatching { AmneziaConfig.resolve(config, pendingProtocol) }.getOrNull()
                val coreProtocol = if (family == AmneziaConfig.Family.AMNEZIAWG) NetworkProtocol.AMNEZIAWG else NetworkProtocol.WIREGUARD
                startThroughUnifiedCore(
                    coreProtocol,
                    config,
                    NetworkCoreOptions(
                        mtu = pendingOptions.mtu,
                        dnsServers = pendingOptions.dnsServers.split(',', ';', '\n').map(String::trim).filter(String::isNotBlank),
                        allowedApplications = pendingOptions.includedApplications,
                        disallowedApplications = pendingOptions.excludedApplications,
                        protocolOptions = mapOf("wireguardProtocol" to pendingProtocol.name)
                    ),
                    callback
                )
            } else callback?.invoke(Result.failure(IllegalStateException("VPN permission was not granted.")))
        }
    }

}
