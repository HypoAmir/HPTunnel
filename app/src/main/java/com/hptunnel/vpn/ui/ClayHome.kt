package com.hptunnel.vpn.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hptunnel.vpn.OpenVpnProfile
import com.hptunnel.vpn.StoredProfile
import com.hptunnel.vpn.v2ray.V2RayProfile
import com.hptunnel.vpn.v2ray.V2RayProfileStore
import com.hptunnel.vpn.v2ray.V2RaySubscription

@Composable
private fun clayInk(): Color = if (LocalClayColors.current.surface.luminance() < 0.38f) Color(0xFFFFFBF7) else Color(0xFF29354B)

@Composable
internal fun clayMuted(): Color = if (LocalClayColors.current.surface.luminance() < 0.38f) Color(0xFFE4DAD8) else Color(0xFF586477)

@Composable
private fun clayRaised(): Color = lerp(LocalClayColors.current.surface, Color.White, 0.075f)

/** Neumorphic surfaces derive every light and shadow from the two live Clay colours. */
@Composable
private fun Modifier.soft(shape: Shape, color: Color = clayRaised(), depth: Dp = 8.dp, sunken: Boolean = false): Modifier {
    val base = LocalClayColors.current.surface
    val shadowColor = lerp(base, Color.Black, 0.58f)
    val lightColor = lerp(base, Color.White, 0.24f)
    return shadow(if (sunken) 0.dp else depth, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .clip(shape)
        .background(color)
        .drawBehind {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }.asAndroidPath()
            val blurred = android.os.Build.VERSION.SDK_INT >= 28
            fun inner(tint: Color, shift: Float) {
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = 8.dp.toPx()
                paint.color = tint.copy(alpha = if (blurred) tint.alpha else tint.alpha * 0.35f).toArgb()
                if (blurred) paint.maskFilter = android.graphics.BlurMaskFilter(6.dp.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
                drawIntoCanvas {
                    it.nativeCanvas.save()
                    it.nativeCanvas.translate(shift, shift)
                    it.nativeCanvas.drawPath(path, paint)
                    it.nativeCanvas.restore()
                }
            }
            val light = lightColor.copy(alpha = 0.88f)
            val shade = shadowColor.copy(alpha = 0.52f)
            inner(if (sunken) shade else light, 3.dp.toPx())
            inner(if (sunken) light else shade, -3.dp.toPx())
        }
}

@Composable
private fun ringColor(): Color = lerp(LocalClayColors.current.surface, LocalClayColors.current.accent, 0.52f)

@Composable
private fun pillColor(): Color = LocalClayColors.current.accent

@Composable
private fun clayReadableHomeAccent(color: Color): Color = if (LocalClayColors.current.surface.luminance() > 0.48f) Color(0xFF29354B) else Color(0xFFFFFBF7)

private data class Row3(val id: String, val title: String, val sub: String, val ping: String?, val pinging: Boolean = false, val onPing: () -> Unit = {}, val selected: Boolean, val pick: () -> Unit, val edit: () -> Unit, val delete: () -> Unit)

@Composable
internal fun ClayHome(
    isFa: Boolean, connected: Boolean, serverName: String?, selectedV2RaySourceUrl: String? = null, engineKey: String,
    download: Double, upload: Double, message: String,
    profiles: List<StoredProfile>, selectedId: String?,
    openVpnProfiles: List<OpenVpnProfile>, selectedOpenVpnId: String?, openVpnPings: Map<String, Long?>,
    selectedV2RayId: String?, v2rayPingResults: Map<String, String> = emptyMap(), v2rayPingingIds: Set<String> = emptySet(),
    onPingV2RayProfile: (String) -> Unit = {}, onPingAllV2Ray: () -> Unit = {},
    onToggle: () -> Unit, onClear: () -> Unit, onEngine: (String) -> Unit, serverPickerRequest: Int = 0,
    onSelectWg: (StoredProfile) -> Unit, onSelectOpenVpn: (OpenVpnProfile) -> Unit, onSelectV2Ray: (V2RayProfile) -> Unit,
    onDeleteWg: (StoredProfile) -> Unit, onDeleteOpenVpn: (OpenVpnProfile) -> Unit,
    onUpdateWg: (StoredProfile, String, String) -> Unit, onUpdateOpenVpn: (OpenVpnProfile, String, String) -> Unit,
    onPing: () -> Unit, onManage: () -> Unit, onSettings: () -> Unit, onUpdateSubscription: (String) -> Unit = {},
    visualTheme: String = "clay", onVisualTheme: (String, Offset) -> Unit = { _, _ -> },
    managementContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val ink = clayInk()
    val muted = clayMuted()
    val accent = pillColor()
    val lavender = ringColor()
    val downloadHistory = remember { mutableStateListOf<Double>() }
    val uploadHistory = remember { mutableStateListOf<Double>() }
    LaunchedEffect(download) {
        downloadHistory.add(download.coerceAtLeast(0.0))
        while (downloadHistory.size > 28) downloadHistory.removeAt(0)
    }
    LaunchedEffect(upload) {
        uploadHistory.add(upload.coerceAtLeast(0.0))
        while (uploadHistory.size > 28) uploadHistory.removeAt(0)
    }
    var showProfiles by remember { mutableStateOf(false) }
    var showThemeDrawer by remember { mutableStateOf(false) }
    LaunchedEffect(serverPickerRequest) {
        if (serverPickerRequest > 0) showProfiles = true
    }
    val v2rayStore = remember(context) { V2RayProfileStore(context) }
    var v2rayProfiles by remember(context) { mutableStateOf(runCatching { v2rayStore.loadProfiles() }.getOrDefault(emptyList())) }
    var v2raySubscriptions by remember(context) { mutableStateOf(runCatching { v2rayStore.loadSubscriptions() }.getOrDefault(emptyList())) }
    var selectedUsageSubscriptionId by remember { mutableStateOf("") }
    var expandedV2RaySubscriptions by remember(context) { mutableStateOf(
        context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
            .getStringSet("expanded_subscription_ids", emptySet()).orEmpty().toSet()
    ) }
    LaunchedEffect(serverPickerRequest, showProfiles, engineKey) {
        if (engineKey == "V2RAY") {
            v2rayProfiles = runCatching { v2rayStore.loadProfiles() }.getOrDefault(emptyList())
            v2raySubscriptions = runCatching { v2rayStore.loadSubscriptions() }.getOrDefault(emptyList())
            expandedV2RaySubscriptions = context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                .getStringSet("expanded_subscription_ids", emptySet()).orEmpty().toSet()
        }
    }
    val selectedSubscriptionName = v2raySubscriptions.firstOrNull { it.url == selectedV2RaySourceUrl }?.name
    val selectedServerFlag = serverName?.let { Regex("[\\x{1F1E6}-\\x{1F1FF}]{2}").find(it)?.value }
    val displayServerName = serverName?.replace(selectedServerFlag ?: "\u0000", "")?.trim().orEmpty()
    val engineLabel = when (engineKey) {
        "V2RAY" -> "V2Ray"
        "OPENVPN" -> "OpenVPN"
        "AMNEZIAWG" -> "AmneziaWG"
        else -> "WireGuard"
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Default.Menu, ink) { showThemeDrawer = true }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("HPTunnel", color = ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("VPN", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                }
            }
            RoundButton(Icons.Default.Settings, ink, onSettings)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            listOf("WIREGUARD" to "WireGuard", "AMNEZIAWG" to "Amnezia", "V2RAY" to "V2Ray", "OPENVPN" to "OpenVPN").forEach { (key, label) ->
                val active = engineKey == key
                val tileColor by animateColorAsState(
                    targetValue = if (active) lerp(clayRaised(), accent, 0.13f) else clayRaised(),
                    animationSpec = tween(260, easing = FastOutSlowInEasing), label = "engineTileColor"
                )
                val tileDepth by animateDpAsState(
                    targetValue = if (active) 1.dp else 6.dp,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f), label = "engineTileDepth"
                )
                Box(
                    Modifier.weight(1f)
                        .soft(RoundedCornerShape(17.dp), tileColor, tileDepth, sunken = active)
                        .clickable { onEngine(key) }
                        .padding(vertical = 13.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) clayReadableHomeAccent(accent) else ink,
                        fontSize = 10.sp, fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium, maxLines = 1)
                }
            }
        }

        Box(
            Modifier.size(236.dp).soft(CircleShape, clayRaised(), 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(202.dp).soft(CircleShape, lavender, 0.dp, sunken = true),
                contentAlignment = Alignment.Center
            ) {
                val powerScale by animateFloatAsState(
                    if (connected) 1.035f else 1f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f),
                    label = "powerButtonScale"
                )
                Box(
                    Modifier.size(142.dp).graphicsLayer { scaleX = powerScale; scaleY = powerScale }
                        .soft(CircleShape, clayRaised(), 16.dp)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center
                ) {
                    val powerTint by animateColorAsState(
                        if (connected) Color(0xFF55A987) else Color(0xFFAA9CC4),
                        animationSpec = tween(420, easing = FastOutSlowInEasing),
                        label = "powerGlyphTint"
                    )
                    Canvas(Modifier.size(58.dp)) {
                        val glyph = powerTint
                        val stroke = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(glyph, -55f, 290f, false,
                            Offset(6.dp.toPx(), 7.dp.toPx()),
                            Size(size.width - 12.dp.toPx(), size.height - 12.dp.toPx()), style = stroke)
                        drawLine(glyph, Offset(size.width / 2f, 0f),
                            Offset(size.width / 2f, size.height * 0.45f), 8.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (connected) (if (isFa) "متصل" else "Connected") else (if (isFa) "قطع" else "Disconnected"),
                    color = if (connected) Color(0xFF4C9A79) else muted,
                    fontSize = 23.sp, fontWeight = FontWeight.Bold
                )
                Box(Modifier.size(29.dp).soft(CircleShape, if (connected) Color(0xFF64B88F) else clayRaised(), 4.dp),
                    contentAlignment = Alignment.Center) {
                    Icon(if (connected) Icons.Default.Check else Icons.Default.Close, contentDescription = null,
                        tint = if (connected) Color.White else muted, modifier = Modifier.size(17.dp))
                }
            }
            Text(
                if (connected) (if (isFa) "اتصال شما امن و خصوصی است" else "Your internet is secure and private")
                else (if (isFa) "برای اتصال، دکمه را لمس کنید" else "Tap the power button to connect"),
                color = muted, fontSize = 12.sp
            )
            if (message.isNotBlank()) Text(message, color = Color(0xFFB65D68), fontSize = 11.sp)
        }

        Row(
            Modifier.fillMaxWidth().soft(RoundedCornerShape(27.dp), clayRaised(), 9.dp)
                .clickable { showProfiles = !showProfiles }.padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(58.dp).soft(CircleShape, Color(0xFFE7E0F0), 5.dp), contentAlignment = Alignment.Center) {
                Text(selectedServerFlag ?: "🌐", fontSize = if (selectedServerFlag == null) 29.sp else 25.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(displayServerName.ifBlank { if (isFa) "انتخاب سرور" else "Select server" },
                    color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, softWrap = true, overflow = TextOverflow.Clip)
                Text(selectedSubscriptionName?.takeIf { engineKey == "V2RAY" && it.isNotBlank() } ?: engineLabel,
                    color = muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.soft(RoundedCornerShape(50), Color(0xFFF0EAF5), 4.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Dot(Color(0xFF63B98F))
                Text(if (isFa) "بهترین موقعیت" else "Best Location", color = ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
            val arrowRotation by animateFloatAsState(if (showProfiles) 180f else 0f, tween(280, easing = FastOutSlowInEasing), label = "serverChevron")
            Icon(Icons.Default.ExpandMore, contentDescription = if (isFa) "انتخاب سرور" else "Choose server",
                tint = muted, modifier = Modifier.graphicsLayer { rotationZ = arrowRotation })
        }

        AnimatedVisibility(
            visible = showProfiles,
            // Fade/scale uses a render-layer transform instead of remeasuring the full server list every frame.
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.985f, animationSpec = tween(170, easing = FastOutSlowInEasing), transformOrigin = TransformOrigin(0.5f, 0f)),
            exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.99f, animationSpec = tween(120, easing = FastOutSlowInEasing), transformOrigin = TransformOrigin(0.5f, 0f))
        ) {
            Column(
                Modifier.fillMaxWidth().soft(RoundedCornerShape(24.dp), clayRaised(), 7.dp).padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (engineKey) {
                    "WIREGUARD", "AMNEZIAWG" -> {
                        val rows = profiles.filter { if (engineKey == "AMNEZIAWG") it.protocolOverride == "AMNEZIAWG" else it.protocolOverride != "AMNEZIAWG" }
                        if (rows.isEmpty()) Text(if (isFa) "هنوز کانفیگی اضافه نشده؛ از گزینه افزودن استفاده کن." else "No configurations yet. Use Add to import one.", color = muted, fontSize = 12.sp)
                        rows.forEach { profile ->
                            ServerRow(Row3(profile.id, profile.name, profile.endpoint, profile.latencyMs?.let { "$it ms" }, selected = selectedId == profile.id,
                                pick = { onSelectWg(profile) }, edit = {}, delete = { onDeleteWg(profile) }))
                        }
                    }
                    "OPENVPN" -> {
                        if (openVpnProfiles.isEmpty()) Text(if (isFa) "هنوز سروری اضافه نشده؛ یک فایل یا کانفیگ وارد کن." else "No servers yet. Import a file or config.", color = muted, fontSize = 12.sp)
                        openVpnProfiles.forEach { profile ->
                            ServerRow(Row3(profile.id, profile.name, "OpenVPN", openVpnPings[profile.id]?.let { "$it ms" }, selected = selectedOpenVpnId == profile.id,
                                pick = { onSelectOpenVpn(profile) }, edit = {}, delete = { onDeleteOpenVpn(profile) }))
                        }
                    }
                    else -> {
                        if (v2rayProfiles.isEmpty() && v2raySubscriptions.isEmpty()) {
                            Text(if (isFa) "هنوز کانفیگ یا اشتراکی اضافه نشده." else "No configs or subscriptions yet.", color = muted, fontSize = 12.sp)
                        }
                        // Subscription cards always lead the V2Ray list; each expands only its own servers.
                        if (v2rayProfiles.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isFa) "آزمایش اتصال سرورها" else "CONNECTION TEST",
                            color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(if (v2rayPingingIds.isNotEmpty()) (if (isFa) "در حال پینگ…" else "Pinging…")
                            else (if (isFa) "پینگ همه" else "Ping All"),
                            color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(enabled = v2rayPingingIds.isEmpty()) { onPingAllV2Ray() }.padding(7.dp))
                    }
                }
                v2raySubscriptions.forEach { subscription ->
                            val subscriptionProfiles = v2rayProfiles.filter { it.sourceUrl == subscription.url }
                            val expanded = subscription.id in expandedV2RaySubscriptions
                            Column(
                                Modifier.fillMaxWidth().soft(RoundedCornerShape(19.dp), clayRaised(), 5.dp).padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        expandedV2RaySubscriptions = if (expanded) expandedV2RaySubscriptions - subscription.id
                                            else expandedV2RaySubscriptions + subscription.id
                                        context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                            .edit().putStringSet("expanded_subscription_ids", expandedV2RaySubscriptions).apply()
                                    }.padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Box(
                                        Modifier.size(39.dp).soft(CircleShape, Color(0xFFE7E0F0), 3.dp)
                                            .clickable { onUpdateSubscription(subscription.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.CloudDownload,
                                            contentDescription = if (isFa) "به‌روزرسانی اشتراک" else "Update subscription",
                                            tint = Color(0xFF8F80AD))
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(subscription.name, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("${subscriptionProfiles.size} ${if (isFa) "سرور" else "servers"} · ${if (isFa) "اشتراک" else "Subscription"}",
                                            color = muted, fontSize = 11.sp)
                                        val info = subscription.info
                                        val secondsLeft = info.expireEpochSeconds?.minus(System.currentTimeMillis() / 1000L)
                                        val daysLabel = secondsLeft?.let { seconds ->
                                            val days = kotlin.math.ceil(seconds.coerceAtLeast(0L) / 86400.0).toLong()
                                            if (isFa) {
                                                val digits = days.toString().map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
                                                if (seconds <= 0L) "منقضی‌شده" else "${digits} روز باقی‌مانده"
                                            } else if (seconds <= 0L) "Expired" else "${days} days left"
                                        }
                                        Row(
                                            Modifier.fillMaxWidth().padding(top = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            SubscriptionWaterBubble(
                                                usedFraction = info.remainingFraction ?: if (info.isUnlimited) 1f else 0f,
                                                usedBytes = info.usedBytes,
                                                totalBytes = info.totalBytes,
                                                unlimited = info.isUnlimited,
                                                isFa = isFa,
                                                showDetails = selectedUsageSubscriptionId == subscription.id,
                                                onClick = {
                                                    selectedUsageSubscriptionId =
                                                        if (selectedUsageSubscriptionId == subscription.id) "" else subscription.id
                                                },
                                                diameter = 76.dp
                                            )
                                            if (daysLabel != null) {
                                                Column(
                                                    Modifier.weight(1f).soft(RoundedCornerShape(14.dp), clayRaised(), 3.dp).padding(horizontal = 11.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(if (isFa) "زمان باقی‌مانده" else "TIME LEFT",
                                                        color = muted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                                                    Text(daysLabel, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null, tint = muted)
                                }
                                AnimatedVisibility(
                                    visible = expanded,
                                    // Avoid per-frame height measurement for potentially long subscription lists.
                                    enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.985f, animationSpec = tween(150, easing = FastOutSlowInEasing), transformOrigin = TransformOrigin(0.5f, 0f)),
                                    exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.99f, animationSpec = tween(110, easing = FastOutSlowInEasing), transformOrigin = TransformOrigin(0.5f, 0f))
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        if (subscriptionProfiles.isEmpty()) {
                                            Text(if (isFa) "این اشتراک هنوز سروری ندارد." else "This subscription has no servers yet.",
                                                color = muted, fontSize = 11.sp)
                                        } else subscriptionProfiles.forEach { profile ->
                                            ServerRow(Row3(profile.id, profile.name, profile.server, v2rayPingResults[profile.id], profile.id in v2rayPingingIds, { onPingV2RayProfile(profile.id) }, selectedV2RayId == profile.id,
                                                { onSelectV2Ray(profile) }, {}, {}))
                                        }
                                    }
                                }
                            }
                        }
                        val manualV2RayProfiles = v2rayProfiles.filter { it.sourceUrl.isNullOrBlank() }
                        if (manualV2RayProfiles.isNotEmpty()) {
                            Text(if (isFa) "کانفیگ‌های عادی" else "MANUAL CONFIGS",
                                color = accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            manualV2RayProfiles.forEach { profile ->
                                ServerRow(Row3(profile.id, profile.name, profile.server, v2rayPingResults[profile.id], profile.id in v2rayPingingIds, { onPingV2RayProfile(profile.id) }, selectedV2RayId == profile.id,
                                    { onSelectV2Ray(profile) }, {}, {}))
                            }
                        }
                    }
                }
                managementContent()
            }
        }

        Row(
            Modifier.fillMaxWidth().soft(RoundedCornerShape(25.dp), clayRaised(), 9.dp).padding(horizontal = 14.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(36.dp).soft(CircleShape, Color(0xFF62B58D), 4.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    Text(if (isFa) "دانلود" else "Download", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val animatedDownload by animateFloatAsState(
                        targetValue = download.toFloat(),
                        animationSpec = tween(520, easing = FastOutSlowInEasing),
                        label = "downloadSpeedValue"
                    )
                    Text(String.format(java.util.Locale.US, "%.1f", animatedDownload), color = ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(" Mbps", color = muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
                ClaySparkline(Color(0xFF5AA687), downloadHistory)
            }
            Box(Modifier.width(1.dp).height(112.dp).background(muted.copy(alpha = 0.18f)))
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(36.dp).soft(CircleShape, Color(0xFF79A9D9), 4.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    Text(if (isFa) "آپلود" else "Upload", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val animatedUpload by animateFloatAsState(
                        targetValue = upload.toFloat(),
                        animationSpec = tween(520, easing = FastOutSlowInEasing),
                        label = "uploadSpeedValue"
                    )
                    Text(String.format(java.util.Locale.US, "%.1f", animatedUpload), color = ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(" Mbps", color = muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
                ClaySparkline(Color(0xFF6D9ACD), uploadHistory)
            }
        }

    }

    if (showThemeDrawer) {
        Dialog(
            onDismissRequest = { showThemeDrawer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)),
                contentAlignment = if (isFa) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                AnimatedVisibility(
                    visible = true,
                    enter = slideInHorizontally(initialOffsetX = { if (isFa) -it else it }, animationSpec = tween(360, easing = FastOutSlowInEasing)) + fadeIn(tween(300))
                ) {
                Column(
                    Modifier.fillMaxHeight().widthIn(max = 330.dp).fillMaxWidth(0.86f)
                        .soft(RoundedCornerShape(if (isFa) 0.dp else 28.dp, 28.dp, 28.dp, 0.dp), clayRaised(), 14.dp)
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isFa) "ظاهر برنامه" else "App appearance", color = clayInk(), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (isFa) "انتخاب تم رابط کاربری" else "Choose interface theme", color = clayMuted(), fontSize = 12.sp)
                        }
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = clayMuted(), modifier = Modifier.size(24.dp).clickable { showThemeDrawer = false })
                    }
                    listOf(
                        Triple("minimal", if (isFa) "مینیمال" else "Minimal", Icons.Default.Layers),
                        Triple("dark_glass", if (isFa) "دارک گلس" else "Dark Glass", Icons.Default.WaterDrop),
                        Triple("clay", if (isFa) "کلی" else "Clay", Icons.Default.Dashboard)
                    ).forEach { (id, label, icon) ->
                        val selected = visualTheme == id
                        var optionWindowPosition by remember(id) { mutableStateOf(Offset.Zero) }
                        Row(
                            Modifier.fillMaxWidth()
                                .onGloballyPositioned { optionWindowPosition = it.positionInWindow() }
                                .pointerInput(id) {
                                    detectTapGestures { tap ->
                                        onVisualTheme(id, optionWindowPosition + tap)
                                        showThemeDrawer = false
                                    }
                                }
                                .soft(
                                    RoundedCornerShape(18.dp),
                                    if (selected) lerp(clayRaised(), LocalClayColors.current.accent, 0.18f) else clayRaised(),
                                    if (selected) 8.dp else 4.dp
                                ).padding(horizontal = 15.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(13.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = if (selected) LocalClayColors.current.accent else clayMuted())
                            Text(label, Modifier.weight(1f), color = clayInk(), fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = LocalClayColors.current.accent)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(if (isFa) "تغییر تم در تنظیمات هم اعمال می‌شود." else "Your choice is also applied in Settings.", color = clayMuted(), fontSize = 11.sp)
                }
                }
            }
        }
    }

}

@Composable
private fun ClaySparkline(tint: Color, samples: List<Double>) {
    val currentSamples = samples.toList()
    var fromSamples by remember { mutableStateOf(currentSamples) }
    var targetSamples by remember { mutableStateOf(currentSamples) }
    val progress = remember { androidx.compose.animation.core.Animatable(1f) }

    LaunchedEffect(currentSamples) {
        if (currentSamples != targetSamples) {
            fromSamples = targetSamples
            targetSamples = currentSamples
            progress.snapTo(0f)
            progress.animateTo(
                1f,
                animationSpec = tween(480, easing = FastOutSlowInEasing)
            )
        }
    }

    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
        if (targetSamples.size < 2) return@Canvas

        fun normalized(values: List<Double>): List<Float> {
            if (values.size < 2) return emptyList()
            val max = (values.maxOrNull() ?: 1.0).coerceAtLeast(0.15)
            val min = values.minOrNull() ?: 0.0
            val range = (max - min).coerceAtLeast(0.15)
            return values.map { value ->
                (size.height - (((value - min) / range).toFloat() * size.height * 0.72f + size.height * 0.14f))
                    .coerceIn(size.height * 0.10f, size.height * 0.90f)
            }
        }

        val toY = normalized(targetSamples)
        val fromY = normalized(fromSamples)
        val count = maxOf(toY.size, fromY.size)
        if (count < 2) return@Canvas

        fun sampleAt(values: List<Float>, index: Int, total: Int): Float {
            if (values.isEmpty()) return size.height * 0.86f
            val position = index.toFloat() / (total - 1) * (values.size - 1)
            val low = position.toInt().coerceIn(0, values.lastIndex)
            val high = (low + 1).coerceAtMost(values.lastIndex)
            return values[low] + (values[high] - values[low]) * (position - low)
        }

        val t = progress.value
        val points = (0 until count).map { index ->
            val x = size.width * index / (count - 1)
            val a = sampleAt(fromY, index, count)
            val b = sampleAt(toY, index, count)
            Offset(x, a + (b - a) * t)
        }

        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val previous = points[i - 1]
                val current = points[i]
                val midX = (previous.x + current.x) / 2f
                val midY = (previous.y + current.y) / 2f
                quadraticTo(previous.x, previous.y, midX, midY)
            }
            lineTo(points.last().x, points.last().y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            fill,
            brush = Brush.verticalGradient(
                listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.015f)),
                startY = 0f,
                endY = size.height
            )
        )
        drawPath(
            line,
            tint,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(tint, radius = 3.dp.toPx(), center = points.last())
    }
}

@Composable
private fun RoundButton(icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).soft(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}

@Composable
private fun Dot(color: Color) = Box(Modifier.size(12.dp).soft(CircleShape, color, 2.dp))

@Composable
private fun Speed(icon: ImageVector, tint: Color, label: String, value: Double, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(38.dp).soft(CircleShape, tint, 4.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = clayInk(), modifier = Modifier.size(20.dp))
        }
        Column {
            Text(label, color = clayMuted(), fontSize = 12.sp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(String.format("%.1f", value), color = clayInk(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(" Mbps", color = clayMuted(), fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
        }
    }
}

@Composable
private fun ServerRow(row: Row3) {
    // A flag is shown only when the config name itself carries one.
    val flag = Regex("[\\x{1F1E6}-\\x{1F1FF}]{2}").find(row.title)?.value
    Row(Modifier.fillMaxWidth().soft(RoundedCornerShape(20.dp), if (row.selected) lerp(clayRaised(), pillColor(), 0.3f) else clayRaised(), 6.dp)
        .clickable(onClick = row.pick).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(flag ?: "🌐", fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.title.replace(flag ?: "\u0000", "").trim(), color = clayInk(), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.sub, color = clayMuted(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Dot(if (row.selected) Color(0xFF8FE3B8) else pillColor())
        if (row.onPing != null) {
            Text(row.ping ?: if (row.pinging) "…" else "Ping", color = if (row.ping?.endsWith("ms") == true) Color(0xFF419A75) else clayMuted(),
                fontSize = 10.sp, modifier = Modifier.clickable(enabled = !row.pinging) { row.onPing?.invoke() }.padding(horizontal = 3.dp, vertical = 6.dp))
        } else Text(row.ping ?: "—", color = clayMuted(), fontSize = 11.sp)
        Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = pillColor(), modifier = Modifier.size(18.dp).clickable(onClick = row.edit).padding(1.dp))
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Default.Delete, contentDescription = "Delete profile", tint = Color(0xFFE36F78), modifier = Modifier.size(19.dp).clickable(onClick = row.delete).padding(1.dp))
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = clayMuted())
    }
}

@Composable
internal fun ClayNav(
    selected: String = "home",
    connected: Boolean = false,
    onHome: () -> Unit = {},
    onSettings: () -> Unit,
    onConnect: () -> Unit = {}
) {
    val accent = LocalClayColors.current.accent
    val raised = clayRaised()
    Row(
        Modifier.fillMaxWidth().height(78.dp).soft(RoundedCornerShape(28.dp), raised, 12.dp).padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        @Composable
        fun NavItem(itemModifier: Modifier, key: String, label: String, icon: ImageVector, action: () -> Unit) {
            val active = selected == key
            Column(
                itemModifier.fillMaxHeight().clip(RoundedCornerShape(17.dp))
                    .then(if (active) Modifier.background(accent.copy(alpha = 0.18f)) else Modifier)
                    .clickable(onClick = action).padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(icon, contentDescription = label, tint = if (active) accent else clayMuted(), modifier = Modifier.size(21.dp))
                Text(label, color = if (active) accent else clayMuted(), fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
        NavItem(Modifier.weight(1.5f), "home", if (LocalLayoutDirection.current == LayoutDirection.Rtl) "خانه" else "Home", Icons.Default.Home, onHome)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(58.dp).soft(CircleShape, if (connected) accent else raised, 9.dp)
                    .clickable(onClick = onConnect),
                contentAlignment = Alignment.Center
            ) {
                Text("ϟ", color = if (accent.luminance() > 0.48f) Color(0xFF253044) else Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
            }
        }
        NavItem(Modifier.weight(1.5f), "settings", if (LocalLayoutDirection.current == LayoutDirection.Rtl) "تنظیمات" else "Settings", Icons.Default.Settings, onSettings)
    }
}