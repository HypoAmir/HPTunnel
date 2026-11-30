package com.hptunnel.vpn.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hptunnel.vpn.MainActivity
import com.hptunnel.vpn.v2ray.SubscriptionInfo
import com.hptunnel.vpn.v2ray.V2RayImportParser
import com.hptunnel.vpn.v2ray.V2RayProfile
import com.hptunnel.vpn.v2ray.V2RayProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val V2Blue = Color(0xFF087FE5)
private val V2BlueLight = Color(0xFFBFE4FF)
private val V2Text = Color(0xFFEAF4FF)
private val V2Muted = Color(0xFF9FB3C8)

@Composable
fun V2RayServersPanel(language: String) {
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

    LaunchedEffect(store) {
        profiles = withContext(Dispatchers.IO) { store.loadProfiles() }
        subscriptions = withContext(Dispatchers.IO) { store.loadSubscriptions() }
        connected = context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
            .getBoolean("connected", false)
    }

    fun saveImported(text: String, sourceName: String? = null, url: String = "", info: SubscriptionInfo? = null) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                runCatching { V2RayImportParser.parse(text) }
            }
            result.onSuccess { parsed ->
                val imported = if (url.isNotBlank()) parsed.map { it.copy(sourceUrl = url) } else parsed
                val baseProfiles = if (url.isNotBlank()) profiles.filterNot { it.sourceUrl == url } else profiles
                val merged = (baseProfiles + imported).distinctBy { it.id }
                withContext(Dispatchers.IO) {
                    store.saveProfiles(merged)
                    if (url.isNotBlank()) {
                        val finalName = sourceName?.takeIf { it.isNotBlank() } ?: if (isFa) "اشتراک V2Ray" else "V2Ray Subscription"
                        store.saveSubscriptionRecord(V2RaySubscription(url.hashCode().toUInt().toString(16), finalName, url, info ?: SubscriptionInfo()))
                        subscriptions = store.loadSubscriptions()
                    }
                }
                profiles = merged
                if (selectedId.isBlank()) selectedId = imported.firstOrNull()?.id.orEmpty()
                Toast.makeText(context, if (isFa) "${imported.size} کانفیگ اضافه شد" else "${imported.size} configuration(s) imported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, it.message ?: if (isFa) "کانفیگ نامعتبر است" else "Invalid V2Ray configuration", Toast.LENGTH_LONG).show()
            }
            busy = false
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
                        val title = runCatching {
                            String(android.util.Base64.decode(titleHeader, android.util.Base64.DEFAULT), Charsets.UTF_8)
                        }.getOrDefault(titleHeader).ifBlank { urlText.substringAfterLast('/').ifBlank { "V2Ray Subscription" } }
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

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("V2Ray", color = V2Text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Text("Xray Engine", color = V2BlueLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { filePicker.launch(arrayOf("*/*")) },
                enabled = !busy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = V2BlueLight)
            ) {
                Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isFa) "ورود فایل" else "Import file", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { showTextDialog = true },
                enabled = !busy,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = V2BlueLight)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isFa) "ورود متن / لینک" else "Import text", fontSize = 12.sp)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${if (isFa) "سرورهای V2Ray" else "V2Ray SERVERS"}  •  ${profiles.size}",
                color = V2BlueLight, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = V2Blue, strokeWidth = 2.dp)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF172638))
                    .border(1.dp, V2Blue.copy(alpha = 0.32f), RoundedCornerShape(15.dp))
                    .padding(horizontal = 13.dp, vertical = 11.dp)
            ) {
                Text(if (isFa) "اشتراک" else "SUBSCRIPTION", color = V2Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(
                    subscriptionName.ifBlank { if (isFa) "بدون اشتراک" else "No subscription" },
                    color = V2Text, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                val expiry = subscriptionInfo.expireEpochSeconds?.takeIf { it > 0L }?.let {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it * 1000L))
                }
                Text(
                    if (expiry != null) {
                        if (isFa) "${profiles.size} سرور • انقضا: $expiry" else "${profiles.size} servers • Expires: $expiry"
                    } else {
                        if (isFa) "${profiles.size} سرور" else "${profiles.size} servers"
                    },
                    color = V2Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (subscriptionUrl.isNotBlank()) {
                IconButton(
                    onClick = { importSubscription(subscriptionUrl) },
                    enabled = !busy,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = if (isFa) "به‌روزرسانی اشتراک" else "Refresh subscription", tint = V2BlueLight, modifier = Modifier.size(19.dp))
                }
            }
            SubscriptionWaterBubble(
                fraction = subscriptionInfo.remainingFraction ?: 0f,
                remainingBytes = subscriptionInfo.remainingBytes,
                isFa = isFa,
                quotaKnown = subscriptionInfo.remainingFraction != null
            )
        }

        if (profiles.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF172638)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Link, null, tint = V2BlueLight, modifier = Modifier.size(28.dp))
                Text(if (isFa) "هنوز کانفیگی اضافه نشده" else "No V2Ray profiles yet", color = V2Text, fontWeight = FontWeight.Bold)
                Text(if (isFa) "از فایل، لینک یا متن کانفیگ وارد کن." else "Import links or an Xray JSON file.", color = V2Muted, fontSize = 11.sp)
            }
        } else {
            profiles.forEach { profile ->
                val active = selectedId == profile.id
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
                        .background(Color(0xFF172638))
                        .border(1.dp, if (active) V2Blue.copy(alpha = 0.7f) else Color(0x223B536B), RoundedCornerShape(17.dp))
                        .clickable { selectedId = profile.id }
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, color = V2Text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${profile.protocol.uppercase()}  •  ${profile.server}${profile.port?.let { ":$it" }.orEmpty()}",
                            color = V2Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (active) Text(if (isFa) "انتخاب‌شده" else "SELECTED", color = V2BlueLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = {
                        if (connected && active) {
                            activity?.disconnectV2Ray { result ->
                                result.onSuccess { connected = false }
                                result.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                            }
                        } else {
                            selectedId = profile.id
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
                    }) {
                        Icon(
                            if (connected && active) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = V2BlueLight
                        )
                    }
                    IconButton(onClick = {
                        val next = profiles.filterNot { it.id == profile.id }
                        store.saveProfiles(next)
                        profiles = next
                        if (selectedId == profile.id) selectedId = ""
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF8B8B))
                    }
                }
            }
        }
    }

    if (showTextDialog) {
        var input by remember { mutableStateOf(pastedText) }
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = Color(0xFF172638),
            titleContentColor = V2Text,
            textContentColor = V2Text,
            title = { Text(if (isFa) "افزودن کانفیگ یا اشتراک" else "Import V2Ray config / subscription") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                    placeholder = { Text("vless://…  /  vmess://…  /  https://subscription…", color = V2Muted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = V2Blue,
                        unfocusedBorderColor = V2Muted,
                        focusedTextColor = V2Text,
                        unfocusedTextColor = V2Text,
                        cursorColor = V2Blue
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pastedText = input
                    showTextDialog = false
                    if (input.trimStart().startsWith("http://") || input.trimStart().startsWith("https://")) importSubscription(input)
                    else saveImported(input)
                }) { Text(if (isFa) "وارد کردن" else "Import", color = V2BlueLight) }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text(if (isFa) "انصراف" else "Cancel", color = V2Muted) }
            }
        )
    }
}

@Composable
private fun V2RayProfileRow(
    profile: V2RayProfile, selected: Boolean, connected: Boolean, isFa: Boolean,
    onSelect: () -> Unit, onConnect: () -> Unit, onDelete: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1D3043))
            .border(1.dp, if (selected) V2Blue.copy(alpha = 0.7f) else Color(0x223B536B), RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(profile.name, color = V2Text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${profile.protocol.uppercase()}  •  ${profile.server}${profile.port?.let { ":$it" }.orEmpty()}", color = V2Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected) Text(if (isFa) "انتخاب‌شده" else "SELECTED", color = V2BlueLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onConnect) { Icon(if (connected) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = V2BlueLight) }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF8B8B)) }
    }
}
@Composable
private fun SubscriptionWaterBubble(fraction: Float, remainingBytes: Long?, isFa: Boolean, quotaKnown: Boolean) {
    val animatedFraction by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(850), label = "subscription-water-level")
    val wave = rememberInfiniteTransition(label = "subscription-water-wave")
    val phase by wave.animateFloat(
        initialValue = 0f, targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "subscription-wave-phase"
    )
    Box(Modifier.size(94.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val circle = Path().apply { addOval(Rect(0f, 0f, size.width, size.height)) }
            clipPath(circle) {
                drawCircle(Color(0xFFE7F4FF))
                if (animatedFraction >= 0.995f) {
                    drawCircle(V2Blue)
                } else if (animatedFraction > 0f) {
                    val waterY = size.height * (1f - animatedFraction)
                    val amplitude = size.height * 0.035f
                    val path = Path().apply {
                        moveTo(0f, waterY)
                        val steps = 48
                        for (step in 0..steps) {
                            val x = size.width * step / steps
                            val y = waterY + sin((step.toFloat() / steps * 2f * PI + phase).toDouble()).toFloat() * amplitude
                            lineTo(x, y)
                        }
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(path, V2Blue)
                }
            }
            drawCircle(Color(0xFF62B8FF), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (quotaKnown) remainingBytes?.let(::formatV2Bytes) ?: "—" else "—",
                color = if (animatedFraction > 0.42f) Color.White else Color(0xFF163A59),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                if (quotaKnown) "${(fraction.coerceIn(0f, 1f) * 100).toInt()}%" else "—",
                color = if (animatedFraction > 0.42f) Color.White.copy(alpha = 0.9f) else Color(0xFF315D80),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun formatV2Bytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.US, "%.0f MB", bytes / 1_000_000.0)
    bytes >= 1_000L -> String.format(Locale.US, "%.0f KB", bytes / 1_000.0)
    else -> "$bytes B"
}
