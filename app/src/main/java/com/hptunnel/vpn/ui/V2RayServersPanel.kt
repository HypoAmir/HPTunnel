package com.hptunnel.vpn.ui

import android.content.Intent
import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.hptunnel.vpn.v2ray.V2RayVpnService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hptunnel.vpn.MainActivity
import com.hptunnel.vpn.v2ray.SubscriptionInfo
import com.hptunnel.vpn.v2ray.V2RayImportParser
import com.hptunnel.vpn.v2ray.V2RayProfile
import com.hptunnel.vpn.v2ray.V2RaySubscription
import com.hptunnel.vpn.v2ray.V2RayProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.net.URLDecoder
import java.nio.charset.CodingErrorAction
import kotlin.math.PI
import kotlin.math.sin

@Composable
private fun V2ImportAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    if (LocalClay.current) {
        Column(
            modifier.height(48.dp)
                .claySurface(shape, color = LocalClayColors.current.surface, depth = 7.dp)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 2.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = v2TextColor(), modifier = Modifier.size(16.dp))
            Text(label, color = v2TextColor(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    } else {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.height(46.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 7.dp), shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalPalette.current.accentBright)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(2.dp))
            Text(label, fontSize = 9.sp, maxLines = 1)
        }
    }
}

private val V2Text = Color(0xFFEAF4FF)
private val V2Muted = Color(0xFF9FB3C8)

@Composable
private fun v2TextColor(): Color = if (LocalClay.current) {
    if (LocalClayColors.current.surface.luminance() > 0.48f) Color(0xFF202B3A) else Color(0xFFFFF8F5)
} else V2Text

@Composable
private fun v2MutedColor(): Color = if (LocalClay.current) {
    if (LocalClayColors.current.surface.luminance() > 0.48f) Color(0xFF536174) else Color(0xFFD8C9D0)
} else V2Muted

@Composable
fun V2RayServersPanel(language: String, onProfileSelected: (V2RayProfile?) -> Unit = {}, clayHomeMode: Boolean = false, onDataChanged: () -> Unit = {}, refreshSubscriptionId: String? = null, onRefreshHandled: () -> Unit = {}, pingProfileRequestId: String? = null, onPingProfileHandled: () -> Unit = {}, pingAllRequest: Int = 0, onPingStateChanged: (Map<String, String>, Set<String>) -> Unit = { _, _ -> }) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val store = remember(context) { V2RayProfileStore(context) }
    val scope = rememberCoroutineScope()
    val isFa = language == "فارسی"
    var profiles by remember { mutableStateOf(emptyList<V2RayProfile>()) }
    var selectedId by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    var subscriptions by remember { mutableStateOf(emptyList<V2RaySubscription>()) }
    var showTextDialog by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<V2RayProfile?>(null) }
    var editText by remember { mutableStateOf("") }
    var pingResults by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var pingingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pingAllRunning by remember { mutableStateOf(false) }
    val pendingProbeRequests = remember { mutableStateMapOf<String, CompletableDeferred<String>>() }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != V2RayVpnService.ACTION_PROBE_RESULT) return
                val id = intent.getStringExtra(V2RayVpnService.EXTRA_PROFILE_ID).orEmpty()
                val latency = intent.getLongExtra(V2RayVpnService.EXTRA_LATENCY_MS, -1L)
                val error = intent.getStringExtra(V2RayVpnService.EXTRA_ERROR)
                val result = if (latency >= 0L) "$latency ms"
                    else if (isFa) "ناموفق" else "Failed"
                pingResults = pingResults + (id to result)
                pendingProbeRequests.remove(id)?.complete(result)
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(V2RayVpnService.ACTION_PROBE_RESULT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            pendingProbeRequests.values.forEach { it.cancel() }
            pendingProbeRequests.clear()
        }
    }

    suspend fun requestRealPing(profile: V2RayProfile): String {
        val deferred = CompletableDeferred<String>()
        pendingProbeRequests[profile.id] = deferred
        val intent = Intent(context, V2RayVpnService::class.java).apply {
            action = V2RayVpnService.ACTION_PROBE
            putExtra(V2RayVpnService.EXTRA_PROFILE_ID, profile.id)
            putExtra(V2RayVpnService.EXTRA_CONFIG, profile.raw)
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
            return withTimeout(25000L) { deferred.await() }
        } catch (error: Throwable) {
            pendingProbeRequests.remove(profile.id)
            val message = error.message.orEmpty()
            val result = if (isFa) {
                if (message.contains("اتصال فعال")) "ابتدا قطع کن" else "ناموفق"
            } else {
                if (message.contains("active V2Ray")) "Disconnect first" else "Failed"
            }
            pingResults = pingResults + (profile.id to result)
            return result
        }
    }
    LaunchedEffect(pingProfileRequestId, pingAllRequest) {
        val requestedId = pingProfileRequestId
        val targets = if (pingAllRequest > 0) profiles else listOfNotNull(profiles.firstOrNull { it.id == requestedId })
        if (targets.isEmpty()) { if (requestedId != null) onPingProfileHandled(); return@LaunchedEffect }
        pingingIds = pingingIds + targets.map { it.id }
        onPingStateChanged(pingResults, pingingIds)
        try {
            for (profile in targets) {
                val result = requestRealPing(profile)
                pingResults = pingResults + (profile.id to result)
                pingingIds = pingingIds - profile.id
                onPingStateChanged(pingResults, pingingIds)
            }
            if (pingAllRequest > 0) {
                val successful = targets.count { pingResults[it.id]?.endsWith(" ms") == true }
                Toast.makeText(context, if (isFa) "پینگ تمام شد؛ $successful از ${targets.size} سرور پاسخ دادند" else "Ping complete: $successful of ${targets.size} servers responded", Toast.LENGTH_LONG).show()
            }
        } finally {
            pingingIds = pingingIds - targets.map { it.id }.toSet()
            onPingStateChanged(pingResults, pingingIds)
            if (requestedId != null) onPingProfileHandled()
        }
    }
    var expandedSubscriptionIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    var selectedUsageSubscriptionId by rememberSaveable { mutableStateOf("") }
    var deletingSubscription by remember { mutableStateOf<V2RaySubscription?>(null) }

    LaunchedEffect(store) {
        profiles = withContext(Dispatchers.IO) { store.loadProfiles() }
        subscriptions = withContext(Dispatchers.IO) { store.loadSubscriptions() }
        val uiPrefs = context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
        expandedSubscriptionIds = uiPrefs.getStringSet("expanded_subscription_ids", null)?.toSet()
            ?: subscriptions.map { it.id }.toSet()
        val selectionPrefs = context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
        selectedId = selectionPrefs.getString("selected_profile_id", "").orEmpty()
        onProfileSelected(profiles.firstOrNull { it.id == selectedId })
        connected = selectionPrefs.getBoolean("connected", false)
    }

    fun saveImported(text: String, sourceName: String? = null, url: String = "", info: SubscriptionInfo? = null) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                runCatching { V2RayImportParser.parse(text) }
            }
            result.onSuccess { parsed ->
                val imported = if (url.isNotBlank()) parsed.map { it.copy(id = "${url.hashCode()}-${it.id}", sourceUrl = url) } else parsed
                val baseProfiles = if (url.isNotBlank()) profiles.filterNot { it.sourceUrl == url } else profiles
                val merged = (baseProfiles + imported).distinctBy { it.id }
                withContext(Dispatchers.IO) {
                    store.saveProfiles(merged)
                    if (url.isNotBlank()) {
                        val finalName = sourceName?.takeIf { it.isNotBlank() } ?: if (isFa) "اشتراک V2Ray" else "V2Ray Subscription"
                        store.saveSubscriptionRecord(V2RaySubscription(url.hashCode().toUInt().toString(16), finalName, url, info ?: SubscriptionInfo()))
                    }
                }
                if (url.isNotBlank()) subscriptions = withContext(Dispatchers.IO) { store.loadSubscriptions() }
                profiles = merged
                onDataChanged()
                if (selectedId.isBlank()) {
                    selectedId = imported.firstOrNull()?.id.orEmpty()
                    context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                        .edit().putString("selected_profile_id", selectedId).apply()
                    onProfileSelected(profiles.firstOrNull { it.id == selectedId })
                }
                Toast.makeText(context, if (isFa) "${imported.size} کانفیگ اضافه شد" else "${imported.size} configuration(s) imported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, it.message ?: if (isFa) "کانفیگ نامعتبر است" else "Invalid V2Ray configuration", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    suspend fun refreshSubscriptionNow(subscription: V2RaySubscription): Int {
        val urlText = subscription.url
        val (body, info, title) = withContext(Dispatchers.IO) {
            val connection = URL(urlText).openConnection() as HttpURLConnection
            connection.connectTimeout = 12000
            connection.readTimeout = 20000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "HPTunnel")
            try {
                connection.connect()
                require(connection.responseCode in 200..299) { "Subscription HTTP ${connection.responseCode}" }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val info = SubscriptionInfo.parse(connection.getHeaderField("subscription-userinfo"))
                val titleHeader = connection.getHeaderField("profile-title").orEmpty()
                val title = decodeSubscriptionTitle(titleHeader).ifBlank {
                    URLDecoder.decode(urlText.substringAfterLast('/').substringBefore('?'), "UTF-8")
                        .ifBlank { subscription.name }
                }
                Triple(body, info, title)
            } finally {
                connection.disconnect()
            }
        }
        val parsed = withContext(Dispatchers.IO) { V2RayImportParser.parse(body) }
        require(parsed.isNotEmpty()) { if (isFa) "اشتراک هیچ کانفیگ معتبری برنگرداند" else "Subscription returned no valid configs" }
        val imported = parsed.map { it.copy(id = "${urlText.hashCode()}-${it.id}", sourceUrl = urlText) }
        val merged = (profiles.filterNot { it.sourceUrl == urlText } + imported).distinctBy { it.id }
        withContext(Dispatchers.IO) {
            store.saveProfiles(merged)
            store.saveSubscriptionRecord(V2RaySubscription(subscription.id, title, urlText, info))
        }
        profiles = merged
        subscriptions = withContext(Dispatchers.IO) { store.loadSubscriptions() }
        onDataChanged()
        return imported.size
    }

    LaunchedEffect(refreshSubscriptionId) {
        val requestedId = refreshSubscriptionId ?: return@LaunchedEffect
        val target = subscriptions.firstOrNull { it.id == requestedId }
        if (target == null) {
            onRefreshHandled()
            return@LaunchedEffect
        }
        busy = true
        try {
            val count = refreshSubscriptionNow(target)
            Toast.makeText(context,
                if (isFa) "اشتراک به‌روزرسانی شد؛ $count کانفیگ دریافت شد"
                else "Subscription updated: $count configs received",
                Toast.LENGTH_LONG).show()
        } catch (error: Throwable) {
            Toast.makeText(context,
                error.message ?: if (isFa) "به‌روزرسانی اشتراک ناموفق بود" else "Subscription update failed",
                Toast.LENGTH_LONG).show()
        } finally {
            busy = false
            onRefreshHandled()
        }
    }

    fun importSubscription(urlText: String) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = URL(urlText.trim()).openConnection() as HttpURLConnection
                    connection.connectTimeout = 12000
                    connection.readTimeout = 20000
                    connection.instanceFollowRedirects = true
                    connection.setRequestProperty("User-Agent", "HPTunnel")
                    try {
                        connection.connect()
                        require(connection.responseCode in 200..299) { "Subscription HTTP ${connection.responseCode}" }
                        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val info = SubscriptionInfo.parse(connection.getHeaderField("subscription-userinfo"))
                        val titleHeader = connection.getHeaderField("profile-title").orEmpty()
                        val title = decodeSubscriptionTitle(titleHeader).ifBlank {
                            URLDecoder.decode(urlText.substringAfterLast('/').substringBefore('?'), "UTF-8").ifBlank { "V2Ray Subscription" }
                        }
                        Triple(body, info, title)
                    } finally {
                        connection.disconnect()
                    }
                }
            }
            result.onSuccess { (body, info, title) ->
                saveImported(body, title, urlText.trim(), info)
            }.onFailure {
                Toast.makeText(context, it.message ?: if (isFa) "دریافت اشتراک ناموفق بود" else "Subscription download failed", Toast.LENGTH_LONG).show()
                busy = false
            }
        }
    }

    fun connectProfile(profile: V2RayProfile) {
        if (connected && selectedId == profile.id) {
            activity?.disconnectV2Ray { result ->
                result.onSuccess { connected = false }
                result.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
            }
        } else {
            selectedId = profile.id
            context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                .edit().putString("selected_profile_id", profile.id).apply()
            onProfileSelected(profile)
            val prefs = context.getSharedPreferences("hptunnel_engine_settings", android.content.Context.MODE_PRIVATE)
            val mtu = prefs.getString("mtu_V2RAY", "")?.toIntOrNull() ?: 1400
            val dns = prefs.getString("dns_V2RAY", "").orEmpty().ifBlank { "1.1.1.1" }
            val mode = prefs.getString("app_mode_V2RAY", "all") ?: "all"
            val apps = prefs.getStringSet("apps_V2RAY", emptySet()).orEmpty().toList()
            if (mode == "include" && apps.isEmpty()) {
                Toast.makeText(context, if (isFa) "برای این حالت حداقل یک برنامه انتخاب کن." else "Select at least one app for this routing mode.", Toast.LENGTH_LONG).show()
            } else {
                activity?.connectV2Ray(profile.raw, dns, mtu, mode, apps) { result ->
                    result.onSuccess { connected = true }
                    result.onFailure {
                        connected = false
                        Toast.makeText(context, it.message ?: "V2Ray connection failed", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val pair = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }
                        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Could not read selected file.")
                        name to text
                    }
                }
                pair.onSuccess { (name, text) -> saveImported(text, name?.substringBeforeLast('.')) }
                    .onFailure { Toast.makeText(context, it.message ?: "File read failed", Toast.LENGTH_LONG).show() }
            }
        }
    }

    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val scanned = result.contents?.trim()
        if (!scanned.isNullOrBlank()) {
            if (scanned.startsWith("http://", true) || scanned.startsWith("https://", true)) {
                importSubscription(scanned)
            } else {
                saveImported(scanned, if (isFa) "اسکن QR" else "QR scan")
            }
        }
    }
    val qrImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                val decoded = withContext(Dispatchers.IO) {
                    runCatching { decodeQrFromImage(context, uri) }
                }
                decoded.onSuccess { scanned ->
                    if (scanned.startsWith("http://", true) || scanned.startsWith("https://", true)) {
                        importSubscription(scanned)
                    } else {
                        saveImported(scanned, if (isFa) "QR گالری" else "Gallery QR")
                    }
                }.onFailure { error ->
                    Toast.makeText(
                        context,
                        error.message ?: if (isFa) "کد QR در تصویر پیدا نشد" else "No readable QR code found in this image",
                        Toast.LENGTH_LONG
                    ).show()
                    busy = false
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!clayHomeMode) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("V2Ray", color = v2TextColor(), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Text("V2Ray Engine", color = LocalPalette.current.accentBright, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
            V2ImportAction(if (isFa) "فایل" else "File", Icons.Default.FileOpen, !busy, Modifier.weight(1f)) {
                filePicker.launch(arrayOf("*/*"))
            }
            V2ImportAction(if (isFa) "دوربین" else "Camera", Icons.Default.QrCodeScanner, !busy, Modifier.weight(1f)) {
                val options = ScanOptions().apply {
                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    setPrompt(if (isFa) "کد QR کانفیگ V2Ray را مقابل دوربین بگیرید" else "Scan a V2Ray configuration QR code")
                    setBeepEnabled(false)
                    setOrientationLocked(false)
                }
                qrScanner.launch(options)
            }
            V2ImportAction(if (isFa) "گالری" else "Gallery", Icons.Default.Image, !busy, Modifier.weight(1f)) {
                qrImagePicker.launch("image/*")
            }
            V2ImportAction(if (isFa) "متن" else "Text", Icons.Default.Edit, !busy, Modifier.weight(1f)) {
                showTextDialog = true
            }
        }
        if (profiles.isNotEmpty()) {
            V2ImportAction(
                if (pingAllRunning) (if (isFa) "در حال پینگ همه کانفیگ‌ها…" else "Pinging all configs…")
                else (if (isFa) "پینگ همه کانفیگ‌ها" else "Ping all configs"),
                Icons.Default.NetworkPing,
                !busy && !pingAllRunning && pingingIds.isEmpty(),
                Modifier.fillMaxWidth()
            ) {
                val targets = profiles
                val targetIds = targets.map { it.id }.toSet()
                pingAllRunning = true
                pingingIds = pingingIds + targetIds
                scope.launch {
                    var completed = emptyMap<String, String>()
                    try {
                        targets.forEach { profile ->
                            val result = requestRealPing(profile)
                            completed = completed + (profile.id to result)
                            pingResults = pingResults + (profile.id to result)
                            pingingIds = pingingIds - profile.id
                        }
                        val successful = completed.values.count { it.endsWith(" ms") }
                        Toast.makeText(
                            context,
                            if (isFa) "پینگ تمام شد؛ $successful از ${targets.size} کانفیگ پاسخ دادند"
                            else "Ping complete: $successful of ${targets.size} configs responded",
                            Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        pingingIds = pingingIds - targetIds
                        pingAllRunning = false
                    }
                }
            }
        }

        if (!clayHomeMode) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${if (isFa) "سرورهای V2Ray" else "V2Ray SERVERS"}  •  ${profiles.size}",
                color = LocalPalette.current.accentBright, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )

            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = LocalPalette.current.accent, strokeWidth = 2.dp)
        }

        if (busy) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                CircularProgressIndicator(Modifier.size(18.dp), color = LocalPalette.current.accent, strokeWidth = 2.dp)
            }
        }

        if (!clayHomeMode && subscriptions.isNotEmpty()) {
            V2ImportAction(
                if (busy) (if (isFa) "در حال به‌روزرسانی اشتراک‌ها…" else "Updating subscriptions…")
                else (if (isFa) "به‌روزرسانی همه اشتراک‌ها" else "Update all subscriptions"),
                Icons.Default.Refresh,
                !busy && !connected,
                Modifier.fillMaxWidth()
            ) {
                scope.launch {
                    busy = true
                    var updatedCount = 0
                    val failures = mutableListOf<String>()
                    val targets = subscriptions.toList()
                    targets.forEach { subscription ->
                        runCatching { refreshSubscriptionNow(subscription) }
                            .onSuccess { updatedCount += it }
                            .onFailure { failures += "${subscription.name}: ${it.message ?: "Error"}" }
                    }
                    busy = false
                    val message = if (isFa) {
                        "به‌روزرسانی تمام شد؛ $updatedCount کانفیگ دریافت شد" +
                            if (failures.isNotEmpty()) "؛ ${failures.size} اشتراک ناموفق" else ""
                    } else {
                        "Update complete: $updatedCount configs received" +
                            if (failures.isNotEmpty()) "; ${failures.size} subscription(s) failed" else ""
                    }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
            if (LocalClay.current) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    expandedSubscriptionIds = emptySet()
                    context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                        .edit().putStringSet("expanded_subscription_ids", emptySet()).apply()
                }) {
                    Text(if (isFa) "بستن همه" else "Minimize all", color = v2TextColor(), fontSize = 11.sp)
                }
                TextButton(onClick = {
                    expandedSubscriptionIds = subscriptions.map { it.id }.toSet()
                    context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                        .edit().putStringSet("expanded_subscription_ids", expandedSubscriptionIds).apply()
                }) {
                    Text(if (isFa) "باز کردن همه" else "Expand all", color = v2TextColor(), fontSize = 11.sp)
                }
            }
            subscriptions.forEach { subscription ->
                val subscriptionProfiles = profiles.filter { it.sourceUrl == subscription.url }
                val isExpanded = subscription.id in expandedSubscriptionIds
                Column(
                    Modifier.fillMaxWidth().then(
                        if (LocalClay.current) Modifier.claySurface(RoundedCornerShape(17.dp))
                        else Modifier.clip(RoundedCornerShape(17.dp))
                            .background(LocalPalette.current.accent.copy(alpha = 0.13f))
                            .border(1.dp, LocalPalette.current.accent.copy(alpha = 0.28f), RoundedCornerShape(17.dp))
                    ).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .clickable {
                                expandedSubscriptionIds = if (isExpanded) expandedSubscriptionIds - subscription.id
                                    else expandedSubscriptionIds + subscription.id
                                context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                    .edit().putStringSet("expanded_subscription_ids", expandedSubscriptionIds).apply()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null, tint = LocalPalette.current.accentBright
                        )
                        Column(Modifier.weight(1f)) {
                            Text(subscription.name, color = v2TextColor(), fontSize = 13.sp, fontWeight = FontWeight.Bold, softWrap = true)
                            Text("${subscriptionProfiles.size} ${if (isFa) "سرور" else "servers"}  ",
                                color = v2MutedColor(), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { importSubscription(subscription.url) }, enabled = !busy, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = if (isFa) "به‌روزرسانی" else "Refresh", tint = LocalPalette.current.accentBright, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { deletingSubscription = subscription }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = if (isFa) "حذف کامل اشتراک" else "Delete subscription",
                                tint = Color(0xFFFF8B8B), modifier = Modifier.size(18.dp))
                        }
                        SubscriptionWaterBubble(
                            usedFraction = subscription.info.remainingFraction ?: if (subscription.info.isUnlimited) 1f else 0f,
                            usedBytes = subscription.info.usedBytes,
                            totalBytes = subscription.info.totalBytes,
                            unlimited = subscription.info.isUnlimited,
                            isFa = isFa,
                            showDetails = selectedUsageSubscriptionId == subscription.id,
                            onClick = { selectedUsageSubscriptionId = if (selectedUsageSubscriptionId == subscription.id) "" else subscription.id }
                        )
                    }
                    SubscriptionExpiryBadge(subscription.info.expireEpochSeconds, isFa)
                    if (isExpanded) {
                        subscriptionProfiles.forEach { profile ->
                            V2RayProfileRow(profile, selectedId == profile.id, connected && selectedId == profile.id, isFa,
                                pingResults[profile.id], profile.id in pingingIds,
                                {
                                    selectedId = profile.id
                                    context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                        .edit().putString("selected_profile_id", profile.id).apply()
                                    onProfileSelected(profile)
                                }, { connectProfile(profile) }, {
                                    editingProfile = profile
                                    editText = profile.raw
                                }, {
                                    pingingIds = pingingIds + profile.id
                                    scope.launch {
                                        try { requestRealPing(profile) }
                                        finally { pingingIds = pingingIds - profile.id }
                                    }
                                }, {
                                    val next = profiles.filterNot { it.id == profile.id }
                                    store.saveProfiles(next); profiles = next
                                    if (selectedId == profile.id) {
                                        selectedId = ""
                                        context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                            .edit().remove("selected_profile_id").apply()
                                        onProfileSelected(null)
                                    }
                                })
                        }
                    }
                }
            }
        }

        val manualProfiles = profiles.filter { it.sourceUrl.isNullOrBlank() }
        Text(if (isFa) "کانفیگ‌های عادی" else "MANUAL CONFIGS", color = LocalPalette.current.accentBright, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        if (manualProfiles.isEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(LocalPalette.current.accent.copy(alpha = 0.13f)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Link, null, tint = LocalPalette.current.accentBright, modifier = Modifier.size(25.dp))
                Text(if (isFa) "کانفیگ دستی‌ای اضافه نشده" else "No manual configs yet", color = v2TextColor(), fontWeight = FontWeight.Bold)
            }
        } else {
            manualProfiles.forEach { profile ->
                V2RayProfileRow(profile, selectedId == profile.id, connected && selectedId == profile.id, isFa,
                    pingResults[profile.id], profile.id in pingingIds,
                    {
                        selectedId = profile.id
                        context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                            .edit().putString("selected_profile_id", profile.id).apply()
                        onProfileSelected(profile)
                    }, { connectProfile(profile) }, {
                        editingProfile = profile
                        editText = profile.raw
                    }, {
                        pingingIds = pingingIds + profile.id
                        scope.launch {
                            try { requestRealPing(profile) }
                            finally { pingingIds = pingingIds - profile.id }
                        }
                    }, {
                        val next = profiles.filterNot { it.id == profile.id }
                        store.saveProfiles(next); profiles = next
                        if (selectedId == profile.id) {
                            selectedId = ""
                            context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                .edit().remove("selected_profile_id").apply()
                            onProfileSelected(null)
                        }
                    })
            }
        }
        }
    }

    if (deletingSubscription != null) {
        val target = deletingSubscription!!
        AlertDialog(
            onDismissRequest = { deletingSubscription = null },
            containerColor = LocalPalette.current.accent.copy(alpha = 0.16f),
            titleContentColor = v2TextColor(),
            textContentColor = v2TextColor(),
            title = { Text(if (isFa) "حذف کامل اشتراک؟" else "Delete subscription completely?") },
            text = { Text(if (isFa)
                "اشتراک «${target.name}» و تمام ${profiles.count { it.sourceUrl == target.url }} کانفیگ وابسته به آن حذف می‌شوند. این کار قابل بازگشت نیست."
                else "“${target.name}” and all ${profiles.count { it.sourceUrl == target.url }} configurations belonging to it will be deleted. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val doomedIds = profiles.filter { it.sourceUrl == target.url }.map { it.id }.toSet()
                    fun finishDeletion() {
                        val nextProfiles = profiles.filterNot { it.sourceUrl == target.url }
                        store.saveProfiles(nextProfiles)
                        store.removeSubscription(target.url)
                        profiles = nextProfiles
                        subscriptions = subscriptions.filterNot { it.url == target.url }
                        expandedSubscriptionIds = expandedSubscriptionIds - target.id
                        if (selectedUsageSubscriptionId == target.id) selectedUsageSubscriptionId = ""
                        if (selectedId in doomedIds) {
                            selectedId = ""
                            context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                .edit().remove("selected_profile_id")
                                .putStringSet("expanded_subscription_ids", expandedSubscriptionIds).apply()
                            onProfileSelected(null)
                        } else {
                            context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                .edit().putStringSet("expanded_subscription_ids", expandedSubscriptionIds).apply()
                        }
                        deletingSubscription = null
                        Toast.makeText(context, if (isFa) "اشتراک و تمام کانفیگ‌هایش حذف شد" else "Subscription and its configs deleted", Toast.LENGTH_SHORT).show()
                    }
                    if (connected && selectedId in doomedIds) {
                        activity?.disconnectV2Ray { result ->
                            result.onSuccess { connected = false; finishDeletion() }
                            result.onFailure { Toast.makeText(context, it.message ?: "Disconnect failed", Toast.LENGTH_LONG).show() }
                        } ?: Toast.makeText(context, if (isFa) "قطع اتصال ناموفق بود" else "Could not disconnect", Toast.LENGTH_LONG).show()
                    } else finishDeletion()
                }) { Text(if (isFa) "حذف کامل" else "Delete", color = Color(0xFFFF8B8B)) }
            },
            dismissButton = { TextButton(onClick = { deletingSubscription = null }) { Text(if (isFa) "انصراف" else "Cancel", color = v2MutedColor()) } }
        )
    }

    if (editingProfile != null) {
        AlertDialog(
            onDismissRequest = { editingProfile = null },
            containerColor = LocalPalette.current.accent.copy(alpha = 0.13f),
            titleContentColor = v2TextColor(),
            textContentColor = v2TextColor(),
            title = { Text(if (isFa) "ویرایش کانفیگ V2Ray" else "Edit V2Ray configuration") },
            text = {
                OutlinedTextField(value = editText, onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LocalPalette.current.accentBright,
                        unfocusedBorderColor = v2MutedColor(), focusedTextColor = v2TextColor(), unfocusedTextColor = v2TextColor()))
            },
            confirmButton = {
                TextButton(onClick = {
                    val old = editingProfile ?: return@TextButton
                    runCatching { V2RayImportParser.parse(editText).first().copy(id = old.id, sourceUrl = old.sourceUrl) }
                        .onSuccess { updated ->
                            profiles = profiles.map { if (it.id == old.id) updated else it }
                            store.saveProfiles(profiles)
                            if (selectedId == old.id) onProfileSelected(updated)
                            editingProfile = null
                        }.onFailure { Toast.makeText(context, it.message ?: "Invalid config", Toast.LENGTH_LONG).show() }
                }) { Text(if (isFa) "ذخیره" else "Save", color = LocalPalette.current.accentBright) }
            },
            dismissButton = { TextButton(onClick = { editingProfile = null }) { Text(if (isFa) "لغو" else "Cancel", color = v2MutedColor()) } }
        )
    }

    if (showTextDialog) {
        var input by remember { mutableStateOf(pastedText) }
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = if (LocalClay.current) LocalClayColors.current.surface else LocalPalette.current.accent.copy(alpha = 0.98f),
            shape = RoundedCornerShape(26.dp),
            tonalElevation = 12.dp,
            titleContentColor = v2TextColor(),
            textContentColor = v2TextColor(),
            title = { Text(if (isFa) "افزودن کانفیگ یا اشتراک" else "Import V2Ray config / subscription", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    minLines = 4,
                    maxLines = 7,
                    placeholder = { Text("vless://…  /  vmess://…  /  https://subscription…", color = v2MutedColor()) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LocalPalette.current.accent,
                        unfocusedBorderColor = v2MutedColor(),
                        focusedTextColor = v2TextColor(),
                        unfocusedTextColor = v2TextColor(),
                        cursorColor = LocalPalette.current.accent
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pastedText = input
                    showTextDialog = false
                    if (input.trimStart().startsWith("http://") || input.trimStart().startsWith("https://")) importSubscription(input)
                    else saveImported(input)
                }) { Text(if (isFa) "وارد کردن" else "Import", color = LocalPalette.current.accentBright) }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text(if (isFa) "انصراف" else "Cancel", color = v2MutedColor()) }
            }
        )
    }
}

@Composable
private fun V2RayProfileRow(
    profile: V2RayProfile, selected: Boolean, connected: Boolean, isFa: Boolean,
    pingResult: String?, pinging: Boolean,
    onSelect: () -> Unit, onConnect: () -> Unit, onEdit: () -> Unit, onPing: () -> Unit, onDelete: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().then(
            if (LocalClay.current) Modifier.claySurface(RoundedCornerShape(16.dp), pressed = selected, depth = 6.dp)
            else Modifier.clip(RoundedCornerShape(16.dp))
                .background(LocalPalette.current.accent.copy(alpha = 0.17f))
                .border(1.dp, if (selected) LocalPalette.current.accent.copy(alpha = 0.7f) else Color(0x223B536B), RoundedCornerShape(16.dp))
        ).clickable(onClick = onSelect).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            profile.name,
            color = v2TextColor(),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 2,
            softWrap = true
        )
        Text(
            "${profile.protocol.uppercase()}  •  ${profile.server}${profile.port?.let { ":$it" }.orEmpty()}",
            color = v2MutedColor(),
            fontSize = 11.sp,
            maxLines = 2,
            softWrap = true
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (selected) Text(if (isFa) "انتخاب‌شده" else "SELECTED", color = LocalPalette.current.accentBright, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                if (pingResult != null || pinging) Text(pingResult ?: if (isFa) "در حال تست..." else "Pinging…", color = LocalPalette.current.accentBright, fontSize = 10.sp)
            }
            IconButton(onClick = onPing, enabled = !pinging, modifier = Modifier.size(38.dp)) { if (pinging) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = LocalPalette.current.accentBright) else Icon(Icons.Default.NetworkPing, contentDescription = if (isFa) "پینگ" else "Ping", tint = LocalPalette.current.accentBright) }
            IconButton(onClick = onEdit, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.Edit, contentDescription = if (isFa) "ویرایش" else "Edit", tint = LocalPalette.current.accentBright) }
            IconButton(onClick = onConnect, modifier = Modifier.size(38.dp)) { Icon(if (connected) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = if (isFa) "اتصال" else "Connect", tint = LocalPalette.current.accentBright) }
            IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) { Icon(Icons.Default.Delete, contentDescription = if (isFa) "حذف" else "Delete", tint = Color(0xFFFF8B8B)) }
        }
    }
}
@Composable
internal fun SubscriptionWaterBubble(usedFraction: Float, usedBytes: Long, totalBytes: Long?, unlimited: Boolean, isFa: Boolean, showDetails: Boolean, onClick: () -> Unit, diameter: Dp = 94.dp) {
    val accent = LocalPalette.current.accent
    val accentBright = LocalPalette.current.accentBright
    val remainingBytes = ((totalBytes ?: 0L) - usedBytes).coerceAtLeast(0L)
    val animatedFraction by animateFloatAsState(usedFraction.coerceIn(0f, 1f), tween(850), label = "subscription-used-water")
    val wave = rememberInfiniteTransition(label = "subscription-water-wave")
    val phase by wave.animateFloat(0f, (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart), label = "subscription-wave-phase")
    Box(Modifier.size(diameter).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val circle = Path().apply { addOval(Rect(0f, 0f, size.width, size.height)) }
            clipPath(circle) {
                drawCircle(Color(0xFFE7F4FF))
                val fill = if (unlimited) 1f else animatedFraction
                if (fill > 0f) {
                    val waterY = size.height * (1f - fill).coerceIn(0.025f, 1f)
                    val amplitude = size.height * if (unlimited || fill >= 0.98f) 0.025f else 0.035f
                    val steps = 32
                    val path = Path().apply {
                        moveTo(0f, size.height)
                        lineTo(0f, waterY)
                        for (step in 0..steps) {
                            val x = size.width * step / steps
                            val y = waterY + sin((step.toFloat() / steps * 2f * PI + phase).toDouble()).toFloat() * amplitude
                            lineTo(x, y)
                        }
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(path, accent)
                    // A second, softer moving ripple keeps the surface visibly alive even at 100% / unlimited.
                    val ripple = Path().apply {
                        val rippleY = waterY + amplitude * 0.72f
                        moveTo(0f, rippleY)
                        for (step in 0..steps) {
                            val x = size.width * step / steps
                            val y = rippleY + sin((step.toFloat() / steps * 2f * PI - phase * 1.25f).toDouble()).toFloat() * amplitude * 0.42f
                            lineTo(x, y)
                        }
                    }
                    drawPath(ripple, Color.White.copy(alpha = 0.24f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
                }
            }
            drawCircle(accentBright, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (showDetails) {
                Text(
                    formatV2Bytes(usedBytes),
                    color = if (animatedFraction > 0.42f) Color.White else Color(0xFF163A59),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    if (unlimited) {
                        if (isFa) "مصرف‌شده • نامحدود" else "USED • UNLIMITED"
                    } else {
                        if (isFa) "مصرف‌شده" else "USED"
                    },
                    color = if (animatedFraction > 0.42f) Color.White.copy(alpha = 0.92f) else Color(0xFF315D80),
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                if (!unlimited && totalBytes != null) {
                    Text(
                        if (isFa) "${formatV2Bytes(remainingBytes)} باقی‌مانده" else "${formatV2Bytes(remainingBytes)} LEFT",
                        color = if (animatedFraction > 0.42f) Color.White.copy(alpha = 0.88f) else Color(0xFF315D80),
                        fontSize = 6.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Text(
                    if (isFa) "حجم" else "DATA",
                    color = if (animatedFraction > 0.42f) Color.White else Color(0xFF163A59),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    if (isFa) "برای نمایش" else "TAP",
                    color = if (animatedFraction > 0.42f) Color.White.copy(alpha = 0.9f) else Color(0xFF315D80),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

internal fun decodeQrFromImage(context: Context, uri: Uri): String {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = resolver.openInputStream(uri) ?: error("Could not open the selected image.")
    boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected file is not a readable image." }

    var sampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 2048) sampleSize *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("Could not decode the selected image.")

    try {
        val hints = mapOf<DecodeHintType, Any>(
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        fun decode(sourceBitmap: Bitmap): String {
            val pixels = IntArray(sourceBitmap.width * sourceBitmap.height)
            sourceBitmap.getPixels(pixels, 0, sourceBitmap.width, 0, 0, sourceBitmap.width, sourceBitmap.height)
            val source = RGBLuminanceSource(sourceBitmap.width, sourceBitmap.height, pixels)
            val reader = MultiFormatReader().apply { setHints(hints) }
            return try {
                reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
            } finally {
                reader.reset()
            }
        }
        return runCatching { decode(bitmap) }.recoverCatching {
            val matrix = Matrix().apply { postRotate(90f) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            try { decode(rotated) } finally { if (rotated !== bitmap) rotated.recycle() }
        }.getOrElse { throw IllegalArgumentException("No readable QR code found in this image.", it) }
    } finally {
        bitmap.recycle()
    }
}

@Composable
private fun SubscriptionExpiryBadge(expireEpochSeconds: Long?, isFa: Boolean) {
    val known = expireEpochSeconds != null && expireEpochSeconds > 0L
    val remaining = if (known) expireEpochSeconds!! - System.currentTimeMillis() / 1000L else 0L
    val tint = when {
        !known -> LocalPalette.current.accentBright
        remaining < 3 * 86400L -> Color(0xFFFF7B7B)
        remaining < 7 * 86400L -> Color(0xFFFFA94D)
        else -> Color(0xFF6EE7A8)
    }
    val date = if (!known) null else {
        val moment = java.util.Date(expireEpochSeconds!! * 1000L)
        // Jalali (Persian) calendar for Farsi, Gregorian otherwise
        if (isFa) android.icu.text.SimpleDateFormat("yyyy/MM/dd", android.icu.util.ULocale("fa_IR@calendar=persian")).format(moment)
        else java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(moment)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(subscriptionRemainingTime(expireEpochSeconds, isFa).let { text -> if (isFa) text.map { c -> if (c in '0'..'9') '۰' + (c - '0') else c }.joinToString("") else text }, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (date != null) Text(date, color = Color(0xFFE6E1E6), fontSize = 11.sp)
    }
}

internal fun subscriptionRemainingTime(expireEpochSeconds: Long?, isFa: Boolean): String {
    if (expireEpochSeconds == null) return if (isFa) "تاریخ انقضا اعلام نشده" else "Expiry date not provided"
    if (expireEpochSeconds == 0L) return if (isFa) "بدون تاریخ انقضا" else "No expiry date"
    val remaining = expireEpochSeconds - System.currentTimeMillis() / 1000L
    if (remaining <= 0L) return if (isFa) "اشتراک منقضی شده" else "Subscription expired"
    val days = remaining / 86400L
    val hours = (remaining % 86400L) / 3600L
    return if (isFa) {
        if (days > 0) "${days} روز و ${hours} ساعت باقی‌مانده" else "${hours} ساعت باقی‌مانده"
    } else {
        if (days > 0) "${days}d ${hours}h remaining" else "${hours}h remaining"
    }
}

private fun formatV2Bytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.0f MB", bytes / 1_000_000.0)
    bytes >= 1_000L -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
    else -> "$bytes B"
}


private fun decodeSubscriptionTitle(header: String): String {
    val raw = header.trim()
    if (raw.isBlank()) return ""

    // Some subscription providers send a literal title; others send Base64,
    // sometimes with an explicit "base64:" prefix. Android's permissive
    // Base64 decoder can silently decode ordinary words into garbage, so
    // validate the alphabet and decoded text before accepting it.
    val encoded = raw.removePrefix("base64:").removePrefix("BASE64:").trim()
    val looksLikeBase64 = encoded.isNotBlank() &&
        encoded.matches(Regex("[A-Za-z0-9_+/=-]+")) &&
        encoded.length >= 8

    if (looksLikeBase64) {
        val normalized = encoded.replace('-', '+').replace('_', '/')
            .let { value -> value + "=".repeat((4 - value.length % 4) % 4) }
        val decoded = runCatching {
            val bytes = java.util.Base64.getDecoder().decode(normalized)
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString().trim()
        }.getOrNull()
        if (!decoded.isNullOrBlank() &&
            decoded.any { it.isLetter() } &&
            decoded.none { it.isISOControl() } &&
            !decoded.contains('\uFFFD')
        ) return decoded
    }

    return runCatching { URLDecoder.decode(raw, "UTF-8").trim() }
        .getOrDefault(raw)
}
