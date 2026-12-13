package com.hptunnel.vpn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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

@Composable
private fun clayInk(): Color = if (LocalClayColors.current.surface.luminance() < 0.38f) Color(0xFFF5E9E8) else Color(0xFF29354B)

@Composable
internal fun clayMuted(): Color = if (LocalClayColors.current.surface.luminance() < 0.38f) Color(0xFFD8C9CC) else Color(0xFF68758D)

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

private data class Row3(val id: String, val title: String, val sub: String, val ping: Long?, val selected: Boolean, val pick: () -> Unit, val edit: () -> Unit, val delete: () -> Unit)

@Composable
internal fun ClayHome(
    isFa: Boolean, connected: Boolean, serverName: String?, engineKey: String,
    download: Double, upload: Double, message: String,
    profiles: List<StoredProfile>, selectedId: String?,
    openVpnProfiles: List<OpenVpnProfile>, selectedOpenVpnId: String?, openVpnPings: Map<String, Long?>,
    selectedV2RayId: String?,
    onToggle: () -> Unit, onClear: () -> Unit, onEngine: (String) -> Unit,
    onSelectWg: (StoredProfile) -> Unit, onSelectOpenVpn: (OpenVpnProfile) -> Unit, onSelectV2Ray: (V2RayProfile) -> Unit,
    onDeleteWg: (StoredProfile) -> Unit, onDeleteOpenVpn: (OpenVpnProfile) -> Unit,
    onUpdateWg: (StoredProfile, String, String) -> Unit, onUpdateOpenVpn: (OpenVpnProfile, String, String) -> Unit,
    onPing: () -> Unit, onManage: () -> Unit, onSettings: () -> Unit,
    managementContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val store = remember { V2RayProfileStore(context) }
    val v2Profiles = remember { store.loadProfiles() }
    val subscriptions = remember { store.loadSubscriptions() }
    val prefs = remember { context.getSharedPreferences("hptunnel_clay_home", android.content.Context.MODE_PRIVATE) }
    val engine = when (engineKey) { "V2RAY", "OPENVPN", "AMNEZIAWG" -> engineKey; else -> "WG" }
    val accentContent = if (pillColor().luminance() > 0.48f) clayInk() else Color.White
    var showImportPanel by remember(engine) { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var editName by remember { mutableStateOf("") }
    var editConfig by remember { mutableStateOf("") }

    fun pickWg(p: StoredProfile) {
        prefs.edit().putString(if (p.protocolOverride == "AMNEZIAWG") "last_amnezia" else "last_wg", p.id).apply()
        onSelectWg(p)
    }
    fun pickV2(p: V2RayProfile) {
        context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
            .edit().putString("selected_profile_id", p.id).apply()
        onSelectV2Ray(p)
    }
    // Changing core or server first closes the running tunnel.
    fun safely(action: () -> Unit) { if (connected) onToggle(); action() }
    // Each core restores its own last server, so one core never receives another core's config.
    fun switchTo(key: String) {
        if (key == engine) return
        safely {
            onClear()
            when (key) {
                "V2RAY" -> {
                    onEngine("V2RAY")
                    val saved = context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE).getString("selected_profile_id", "")
                    (v2Profiles.firstOrNull { it.id == saved } ?: v2Profiles.firstOrNull())?.let { pickV2(it) }
                }
                "OPENVPN" -> {
                    onEngine("OPENVPN")
                    (openVpnProfiles.firstOrNull { it.id == selectedOpenVpnId } ?: openVpnProfiles.firstOrNull())?.let(onSelectOpenVpn)
                }
                "AMNEZIAWG" -> {
                    onEngine("AMNEZIAWG")
                    val saved = prefs.getString("last_amnezia", "")
                    (profiles.firstOrNull { it.id == saved && it.protocolOverride == "AMNEZIAWG" }
                        ?: profiles.firstOrNull { it.protocolOverride == "AMNEZIAWG" })?.let { pickWg(it) }
                }
                else -> {
                    onEngine("WIREGUARD")
                    val saved = prefs.getString("last_wg", "")
                    (profiles.firstOrNull { it.id == saved && it.protocolOverride != "AMNEZIAWG" }
                        ?: profiles.firstOrNull { it.protocolOverride != "AMNEZIAWG" })?.let { pickWg(it) }
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Default.Menu, clayInk(), onSettings)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("HPTunnel", color = clayInk(), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("•  VPN  •", color = pillColor(), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            RoundButton(if (engine == "V2RAY") Icons.Default.VerifiedUser else Icons.Default.AddCircle, pillColor(), { if (engine == "V2RAY") onManage() else showImportPanel = !showImportPanel })
        }

        // The power control slides from the left (off) to the right (on).
        val ring = ringColor()
        val powerOffset by animateDpAsState(
            targetValue = if (connected) 29.dp else (-29).dp,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
            label = "power_button_horizontal_position"
        )
        Box(Modifier.size(260.dp, 182.dp).soft(RoundedCornerShape(86.dp), ring, 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(194.dp, 152.dp).soft(RoundedCornerShape(74.dp), ring, sunken = true), contentAlignment = Alignment.Center) {
                Box(Modifier.offset(x = powerOffset).size(136.dp).soft(CircleShape, clayRaised(), 14.dp, sunken = false).clickable(onClick = onToggle), contentAlignment = Alignment.Center) {
                    val glyph = if (connected) Color(0xFF5FC99A) else clayMuted()
                    Canvas(Modifier.size(54.dp)) {
                        val w = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(glyph, -55f, 290f, false, Offset(5.dp.toPx(), 7.dp.toPx()), Size(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()), style = w)
                        drawLine(glyph, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height * 0.45f), w.width, StrokeCap.Round)
                    }
                }
            }
        }

        Row(Modifier.soft(RoundedCornerShape(50), clayRaised(), 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.soft(RoundedCornerShape(50), pillColor(), 4.dp).clickable(onClick = onToggle).padding(horizontal = 18.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(if (connected) Color(0xFF8FE3B8) else Color.White.copy(alpha = 0.9f))
                Spacer(Modifier.width(8.dp))
                Text(if (connected) (if (isFa) "متصل" else "Connected") else (if (isFa) "قطع" else "Disconnected"), color = accentContent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Text(serverName ?: if (isFa) "انتخاب سرور" else "Select server", color = clayInk(), fontSize = 13.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp).clickable(onClick = onManage).padding(horizontal = 14.dp))
        }
        if (message.isNotBlank()) Text(message, color = clayMuted(), fontSize = 11.sp)

        Row(Modifier.fillMaxWidth().soft(RoundedCornerShape(22.dp)).padding(16.dp)) {
            Speed(Icons.Default.ArrowUpward, ringColor(), if (isFa) "دانلود" else "Download", download, Modifier.weight(1f))
            Speed(Icons.Default.ArrowDownward, pillColor(), if (isFa) "آپلود" else "Upload", upload, Modifier.weight(1f))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val engineOptions = if (engine == "V2RAY") listOf("V2RAY" to "V2Ray", "WG" to "WireGuard\n+ Amnezia", "OPENVPN" to "OpenVPN")
                else listOf("V2RAY" to "V2Ray", "WG" to "WireGuard", "AMNEZIAWG" to "AmneziaWG", "OPENVPN" to "OpenVPN")
            engineOptions.forEach { (key, label) ->
                val active = engine == key
                Box(Modifier.weight(1f).height(52.dp).soft(RoundedCornerShape(17.dp), if (active) pillColor() else clayRaised(), 6.dp, active)
                    .clickable { switchTo(key) }, contentAlignment = Alignment.Center) {
                    Text(label, color = if (active) accentContent else clayInk(), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }

        if (engine == "V2RAY") {
            managementContent()
        } else if (showImportPanel) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (isFa) "افزودن سرور" else "Add server", color = clayInk(), fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (isFa) "بستن" else "Close", color = pillColor(), fontSize = 13.sp, modifier = Modifier.clickable { showImportPanel = false }.padding(8.dp))
            }
            managementContent()
        }

        if (engine != "V2RAY") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (isFa) "سرورها" else "Server Location", color = clayInk(), fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (isFa) "پینگ" else "Ping", color = clayMuted(), fontSize = 14.sp, modifier = Modifier.clickable(onClick = onPing).padding(8.dp))
                Text(if (isFa) "افزودن" else "Add", color = clayMuted(), fontSize = 14.sp, modifier = Modifier.clickable { showImportPanel = !showImportPanel }.padding(8.dp))
            }
        }

        fun v2Row(p: V2RayProfile) = Row3(p.id, p.name, "${p.protocol.uppercase()} • ${p.server}", null, p.id == selectedV2RayId, { safely { pickV2(p) } }, {}, {})
        val rows = when (engine) {
            "OPENVPN" -> openVpnProfiles.map { p -> Row3(p.id, p.name, "OpenVPN", openVpnPings[p.id], p.id == selectedOpenVpnId, { safely { onSelectOpenVpn(p) } }, { editingProfile = p.id to true; editName = p.name; editConfig = p.config }, { onDeleteOpenVpn(p) }) }
            "WG" -> profiles.filter { it.protocolOverride != "AMNEZIAWG" }.map { p -> Row3(p.id, p.name, p.endpoint, p.latencyMs, p.id == selectedId, { safely { pickWg(p) } }, { editingProfile = p.id to false; editName = p.name; editConfig = p.config }, { onDeleteWg(p) }) }
            "AMNEZIAWG" -> profiles.filter { it.protocolOverride == "AMNEZIAWG" }.map { p -> Row3(p.id, p.name, p.endpoint, p.latencyMs, p.id == selectedId, { safely { pickWg(p) } }, { editingProfile = p.id to false; editName = p.name; editConfig = p.config }, { onDeleteWg(p) }) }
            else -> emptyList()
        }
        rows.forEach { ServerRow(it) }
        editingProfile?.let { target ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { editingProfile = null },
                title = { Text(if (isFa) "ویرایش پروفایل" else "Edit profile") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text(if (isFa) "نام پروفایل" else "Profile name") }, singleLine = true)
                        androidx.compose.material3.OutlinedTextField(value = editConfig, onValueChange = { editConfig = it }, label = { Text(if (isFa) "متن کانفیگ" else "Configuration") }, minLines = 5, maxLines = 10)
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        if (target.second) openVpnProfiles.firstOrNull { it.id == target.first }?.let { onUpdateOpenVpn(it, editName, editConfig) }
                        else profiles.firstOrNull { it.id == target.first }?.let { onUpdateWg(it, editName, editConfig) }
                        editingProfile = null
                    }) { Text(if (isFa) "ذخیره" else "Save") }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { editingProfile = null }) { Text(if (isFa) "انصراف" else "Cancel") } }
            )
        }
        if (engine != "V2RAY" && rows.isEmpty()) {
            Row(Modifier.fillMaxWidth().soft(RoundedCornerShape(18.dp), depth = 5.dp).clickable { showImportPanel = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, contentDescription = null, tint = pillColor())
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (isFa) "هنوز سروری اضافه نشده" else "No servers added yet", color = clayInk(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (isFa) "برای افزودن سرور، همین‌جا را لمس کن." else "Tap here to add your first server.", color = clayMuted(), fontSize = 11.sp)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = pillColor())
            }
        }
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
        Text(row.ping?.let { "  $it ms" } ?: "  —", color = clayMuted(), fontSize = 13.sp)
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