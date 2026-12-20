package com.hptunnel.vpn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import android.content.Intent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Build
import android.widget.Toast
import android.provider.OpenableColumns
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.hptunnel.vpn.MainActivity
import com.hptunnel.vpn.AmneziaConfig
import com.hptunnel.vpn.StoredProfile
import com.hptunnel.vpn.OpenVpnProfile
import com.hptunnel.vpn.TunnelProtocol
import com.hptunnel.vpn.DiagnosticsResult
import com.hptunnel.vpn.ProfileComparisonReport
import com.hptunnel.vpn.TunnelOptions
import com.hptunnel.vpn.TunnelStats
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.shadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hptunnel.vpn.R
import com.hptunnel.vpn.data.ServerConfig
import com.hptunnel.vpn.v2ray.V2RayProfile
import com.hptunnel.vpn.v2ray.V2RayProfileStore

// ─── Palette (frosted glass + user accent) ─────────────────────────────────
private val Background = Color(0xFF0A111D)
private val BackgroundMid = Color(0xFF101F32)
private val GlassTop = Color(0xCC1E334A)
private val GlassBottom = Color(0xAA142235)
private val GlassBorder = Color(0x33A9D7F5)
private val GlassStrong = Color(0xE61B2B3E)
private val Muted = Color(0xFF9FB3C8)
private val SoftWhite = Color(0xFFEAF4FF)
private val Danger = Color(0xFFFF8B8B)
private val Success = Color(0xFF7DFFB3)

private data class InstalledApp(val packageName: String, val label: String)

data class AppPalette(
    val id: String,
    val accent: Color,
    val accentBright: Color,
    val accentDeep: Color
)

private val MinimalPalette = AppPalette("minimal", Color(0xFF22D3EE), Color(0xFF67E8F9), Color(0xFF4A9AF8))

private val ThemePresets = listOf(
    AppPalette("ice", Color(0xFFA9D7F5), Color(0xFFC8E8FF), Color(0xFF5BA8D9)),
    AppPalette("mint", Color(0xFF7DFFB3), Color(0xFFB6FFD9), Color(0xFF2BBF7A)),
    AppPalette("violet", Color(0xFFC4B5FD), Color(0xFFE9D5FF), Color(0xFF8B5CF6)),
    AppPalette("coral", Color(0xFFFF8B8B), Color(0xFFFFC4C4), Color(0xFFE25555)),
    AppPalette("gold", Color(0xFFFFD666), Color(0xFFFFE9A8), Color(0xFFE0A800)),
    AppPalette("sky", Color(0xFF7DD3FC), Color(0xFFBAE6FD), Color(0xFF0EA5E9)),
    AppPalette("rose", Color(0xFFF9A8D4), Color(0xFFFBCFE8), Color(0xFFEC4899)),
    AppPalette("lime", Color(0xFFBEF264), Color(0xFFD9F99D), Color(0xFF84CC16)),
    AppPalette("red", Color(0xFFEF4444), Color(0xFFFF8A8A), Color(0xFFB91C1C)),
    AppPalette("deepblue", Color(0xFF075BCE), Color(0xFF60A5FA), Color(0xFF123B91)),
    AppPalette("glassblue", Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFF0284C7)),
    AppPalette("blue_red", Color(0xFF2196F3), Color(0xFFF44336), Color(0xFF1565C0)),
    AppPalette("blue_white", Color(0xFF2196F3), Color(0xFFFFFFFF), Color(0xFF1565C0)),
    AppPalette("red_black", Color(0xFFF44336), Color(0xFF202020), Color(0xFFB71C1C))
)

val LocalPalette = staticCompositionLocalOf { ThemePresets.first() }
private val LocalHazeState = staticCompositionLocalOf { HazeState() }

enum class GlassStyle { MATTE, GLASSY }

data class GlassTokens(
    val cardTop: Color,
    val cardBottom: Color,
    val cardBorder: Color,
    val cardBorderWidth: androidx.compose.ui.unit.Dp,
    val navBg: Color,
    val navBorder: Color,
    val buttonBgAlpha: Float,
    val buttonBorderAlpha: Float,
    val corner: androidx.compose.ui.unit.Dp,
    val highlight: Color
)

private fun tokensFor(style: GlassStyle, accent: Color, intensity: Float = 0.72f): GlassTokens = when (style) {
    GlassStyle.MATTE -> GlassTokens(
        cardTop = accent.copy(alpha = 0.22f),
        cardBottom = accent.copy(alpha = 0.08f),
        cardBorder = accent.copy(alpha = 0.35f),
        cardBorderWidth = 1.dp,
        navBg = Color(0x991B2B3E),
        navBorder = accent.copy(alpha = 0.50f),
        buttonBgAlpha = 0.22f,
        buttonBorderAlpha = 0.50f,
        corner = 22.dp,
        highlight = accent.copy(alpha = 0.12f)
    )
    GlassStyle.GLASSY -> {
        val strength = intensity.coerceIn(0f, 1f)
        GlassTokens(
            cardTop = Color.White.copy(alpha = 0.075f + 0.10f * strength),
            cardBottom = accent.copy(alpha = 0.035f + 0.075f * strength),
            cardBorder = Color.White.copy(alpha = 0.24f + 0.28f * strength),
            cardBorderWidth = (0.9f + 0.45f * strength).dp,
            navBg = Color.White.copy(alpha = 0.035f + 0.075f * strength),
            navBorder = Color.White.copy(alpha = 0.32f + 0.38f * strength),
            buttonBgAlpha = 0.075f + 0.15f * strength,
            buttonBorderAlpha = 0.32f + 0.38f * strength,
            corner = 24.dp,
            highlight = Color.White.copy(alpha = 0.16f + 0.28f * strength)
        )
    }
}

/** Full-screen background driven by accent + glass style */
private fun backgroundBrush(style: GlassStyle, accent: Color, intensity: Float = 0.72f): Brush {
    return when (style) {
        GlassStyle.MATTE -> Brush.verticalGradient(
            listOf(
                accent.copy(alpha = 0.35f).compositeOverDark(Color(0xFF101F32)),
                Color(0xFF0A111D),
                Color(0xFF080D16)
            )
        )
        GlassStyle.GLASSY -> {
            val strength = intensity.coerceIn(0f, 1f)
            Brush.verticalGradient(
                listOf(
                    accent.copy(alpha = 0.20f + 0.35f * strength).compositeOverDark(Color(0xFF2A4A6A)),
                    accent.copy(alpha = 0.08f + 0.17f * strength).compositeOverDark(Color(0xFF141E30)),
                    Color(0xFF0A1628)
                )
            )
        }
    }
}

/** Approximate darken composite for gradient stops without full ColorUtils */
private fun Color.compositeOverDark(dark: Color): Color {
    val a = alpha.coerceIn(0f, 1f)
    return Color(
        red = red * a + dark.red * (1f - a),
        green = green * a + dark.green * (1f - a),
        blue = blue * a + dark.blue * (1f - a),
        alpha = 1f
    )
}



private val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.MATTE }
private val LocalGlassIntensity = staticCompositionLocalOf { 0.72f }
private val LocalMinimalDesign = staticCompositionLocalOf { false }
private val LocalDarkGlass = staticCompositionLocalOf { false }
internal val LocalClay = staticCompositionLocalOf { false }

internal const val CLAY_DEFAULT_SURFACE = "#F5F1EB"
internal const val CLAY_DEFAULT_ACCENT = "#B9A6D2"

/** The two user colours of the Clay theme, already adjusted so the UI stays dark and readable. */
internal data class ClayColors(
    val surface: Color = Color(0xFFF5F1EB),
    val accent: Color = Color(0xFFB9A6D2),
    val surfaceHex: String = CLAY_DEFAULT_SURFACE,
    val accentHex: String = CLAY_DEFAULT_ACCENT,
    val onChange: (String, String) -> Unit = { _, _ -> }
)
internal val LocalClayColors = staticCompositionLocalOf { ClayColors() }
@Composable
private fun clayAwareText(fallback: Color): Color =
    if (LocalClay.current) {
        if (LocalClayColors.current.surface.luminance() > 0.48f) Color(0xFF202B3A) else Color(0xFFFFF8F5)
    } else fallback

@Composable
private fun clayAwareMuted(): Color =
    if (LocalClay.current) {
        if (LocalClayColors.current.surface.luminance() > 0.48f) Color(0xFF465365) else Color(0xFFE7DDE1)
    } else Muted

/** Accent foreground for text: never reuse a pale accent directly on the same light Clay canvas. */
@Composable
private fun clayReadableAccent(color: Color): Color =
    if (!LocalClay.current) color
    else if (LocalClayColors.current.surface.luminance() > 0.48f) Color(0xFF29354B) else Color(0xFFFFFBF7)

@Composable
private fun clayRaisedColor(): Color {
    val base = LocalClayColors.current.surface
    return androidx.compose.ui.graphics.lerp(
        base,
        if (base.luminance() > 0.48f) Color.Black else Color.White,
        0.055f
    )
}

@Composable
private fun clayAccentContent(): Color =
    if (LocalClayColors.current.accent.luminance() > 0.48f) Color(0xFF202B3A) else Color.White


private fun clayTone(hex: String, minValue: Float = 0f, maxValue: Float = 1f): Color =
    Color(android.graphics.Color.parseColor(hex))

@Composable
private fun clayBase(accent: Color): Color = LocalClayColors.current.surface

/** Keeps the original colour in other themes; uses the Clay colour in Clay. */
@Composable
private fun themed(original: Color, clay: Color = LocalClayColors.current.surface): Color =
    if (LocalClay.current) clay else original

/** Soft clay: coloured drop shadow plus blurred inner light and shade. */
@Composable
internal fun Modifier.claySurface(
    shape: androidx.compose.ui.graphics.Shape,
    color: Color = LocalClayColors.current.surface,
    pressed: Boolean = false,
    depth: androidx.compose.ui.unit.Dp = 10.dp
): Modifier {
    val base = LocalClayColors.current.surface
    val actualColor = if (color == base) clayRaisedColor() else color
    val drop = androidx.compose.ui.graphics.lerp(base, Color.Black, if (base.luminance() > 0.48f) 0.22f else 0.72f)
    val soft = android.os.Build.VERSION.SDK_INT >= 28
    return this
        .shadow(if (pressed) 1.dp else depth, shape, clip = false, ambientColor = drop, spotColor = drop)
        .clip(shape)
        .background(actualColor)
        .drawBehind {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }.asAndroidPath()
            fun inner(tint: Color, shift: Float) {
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 9.dp.toPx()
                    this.color = tint.copy(alpha = if (soft) tint.alpha else tint.alpha * 0.35f).toArgb()
                    if (soft) maskFilter = android.graphics.BlurMaskFilter(7.dp.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
                }
                drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    canvas.save()
                    canvas.translate(shift, shift)
                    canvas.drawPath(path, paint)
                    canvas.restore()
                }
            }
            val light = (if (base.luminance() > 0.48f) Color.White else Color.White).copy(alpha = if (base.luminance() > 0.48f) 0.78f else 0.30f)
            val shade = Color.Black.copy(alpha = if (base.luminance() > 0.48f) 0.13f else 0.50f)
            inner(if (pressed) shade else light, 4.dp.toPx())
            inner(if (pressed) light.copy(alpha = 0.12f) else shade, -4.dp.toPx())
        }
}

@Composable
private fun ClayColorCard(language: String) {
    val clay = LocalClayColors.current
    val fa = language == "فارسی"
    var surfaceInput by remember(clay.surfaceHex) { mutableStateOf(clay.surfaceHex) }
    var accentInput by remember(clay.accentHex) { mutableStateOf(clay.accentHex) }
    fun validHex(value: String): Boolean =
        Regex("^#?(?:[0-9a-fA-F]{6})$").matches(value.trim())
    fun normalized(value: String): String = if (value.trim().startsWith("#")) value.trim().uppercase() else "#${value.trim().uppercase()}"
    val surfaceValid = validHex(surfaceInput)
    val accentValid = validHex(accentInput)
    val surfaces = listOf(
        CLAY_DEFAULT_SURFACE, "#244A78", "#145B50", "#563477", "#704020", "#63304D",
        "#315A36", "#5A3D20", "#254F62", "#5A2940", "#3B3D68", "#4C5125",
        "#F7D6E0", "#D9ECFF", "#D9F7E8", "#F1E2FF", "#FFF0D5", "#F5F5F5"
    )
    val accents = listOf(
        CLAY_DEFAULT_ACCENT, "#FF8FAB", "#6EE7C8", "#7CC4FF", "#B9A1FF", "#FF9F5A",
        "#FFF08A", "#A7F3D0", "#F9A8D4", "#FDBA74", "#C4B5FD", "#93C5FD",
        "#FFFFFF", "#FF5C8A", "#42D6FF", "#9BFF8A", "#FFD1F0", "#C7B8A5"
    )
    GlassCard {
        Text(if (fa) "پالت رنگ اختصاصی Clay" else "CUSTOM CLAY PALETTE", color = clayReadableAccent(clay.accent), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text(if (fa) "برای پس‌زمینه و دکمه‌ها هر رنگ دلخواهی وارد کن؛ رنگ روشن هم بدون تیره‌سازی اعمال می‌شود." else "Choose any exact colour for the interface and buttons. Bright colours are preserved.", color = clayAwareMuted(), fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        listOf(
            Triple(true, if (fa) "رنگ رابط کاربری" else "INTERFACE COLOR", surfaceInput),
            Triple(false, if (fa) "رنگ دکمه‌ها" else "BUTTON COLOR", accentInput)
        ).forEach { (isSurface, label, value) ->
            Text(label, color = if (isSurface) clayAwareText(Color.White) else clay.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val valid = if (isSurface) surfaceValid else accentValid
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val preview = if (valid) runCatching { Color(android.graphics.Color.parseColor(normalized(value))) }.getOrElse { Color.Transparent } else Color.Transparent
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(preview).border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(12.dp)))
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (isSurface) surfaceInput = it.take(7) else accentInput = it.take(7) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("#RRGGBB") },
                    isError = !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = clay.accent,
                        unfocusedBorderColor = clayAwareMuted().copy(alpha = 0.55f),
                        focusedLabelColor = clay.accent,
                        unfocusedTextColor = clayAwareText(SoftWhite),
                        focusedTextColor = clayAwareText(SoftWhite),
                        unfocusedLabelColor = clayAwareMuted(),
                        cursorColor = clay.accent
                    )
                )
            }
            Text(if (!valid) (if (fa) "کد رنگ معتبر نیست؛ نمونه: #7CC4FF" else "Invalid hex. Example: #7CC4FF") else if (fa) "کد رنگ شش‌رقمی" else "Six-digit hex colour", color = if (valid) clayAwareMuted() else Color(0xFFB4233C), fontSize = 10.sp)
            val choices = if (isSurface) surfaces else accents
            choices.chunked(6).forEach { rowColors ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowColors.forEach { hex ->
                        val selected = hex.equals(if (isSurface) clay.surfaceHex else clay.accentHex, true)
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(if (selected) 3.dp else 1.dp, if (selected) clay.accent else Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable {
                                    if (isSurface) surfaceInput = hex else accentInput = hex
                                }
                        )
                    }
                    repeat(6 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(7.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = { clay.onChange(normalized(surfaceInput), normalized(accentInput)) },
            enabled = surfaceValid && accentValid,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = clay.accent, contentColor = if (clay.accent.luminance() > 0.48f) Color(0xFF20202A) else Color.White)
        ) {
            Text(if (fa) "اعمال هر دو رنگ" else "Apply both colours", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = {
            surfaceInput = CLAY_DEFAULT_SURFACE
            accentInput = CLAY_DEFAULT_ACCENT
            clay.onChange(CLAY_DEFAULT_SURFACE, CLAY_DEFAULT_ACCENT)
        }) {
            Text(if (fa) "بازگشت به رنگ‌های پیش‌فرض" else "Reset default colours", color = clayReadableAccent(clay.accent))
        }
    }
}
private val LocalDarkGlassMotion = staticCompositionLocalOf { 0.82f }
private val LocalDarkGlassGloss = staticCompositionLocalOf { 0.68f }

private enum class Tab { HOME, SERVERS, IMPORT, SETTINGS }

// ─── Localization ──────────────────────────────────────────────────────────
private data class Strings(
    val appTitle: String,
    val tagline: String,
    val privateBadge: String,
    val readyToConnect: String,
    val protectedStatus: String,
    val connecting: String,
    val connect: String,
    val connected: String,
    val connectingShort: String,
    val tapToConnect: String,
    val tapToDisconnect: String,
    val activeConfig: String,
    val noServerSelected: String,
    val chooseOrImport: String,
    val addSelect: String,
    val change: String,
    val download: String,
    val upload: String,
    val publicIp: String,
    val currentRoute: String,
    val checkIp: String,
    val checkIpHint: String,
    val received: String,
    val sent: String,
    val total: String,
    val lastHandshake: String,
    val manualNote: String,
    val yourServers: String,
    val profilesEncrypted: String,
    val liveDiagnostics: String,
    val probeFailures: String,
    val score: String,
    val testCurrentTunnel: String,
    val testing: String,
    val diagnosticsHint: String,
    val bestComparison: String,
    val comparisonDesc: String,
    val compareAll: String,
    val comparing: String,
    val recommendationOnly: String,
    val selectRecommended: String,
    val noRecommendable: String,
    val noProfiles: String,
    val noProfilesHint: String,
    val savedProfiles: String,
    val selected: String,
    val tapToSelect: String,
    val delete: String,
    val addConfig: String,
    val importDesc: String,
    val importFile: String,
    val importFileHint: String,
    val scanQr: String,
    val scanQrHint: String,
    val pasteConfig: String,
    val pasteConfigHint: String,
    val privacyNote: String,
    val pasteTitle: String,
    val pastePlaceholder: String,
    val importBtn: String,
    val cancel: String,
    val settings: String,
    val settingsDesc: String,
    val language: String,
    val privacyBehavior: String,
    val noBgScans: String,
    val noAutoSwitch: String,
    val manualOnly: String,
    val about: String,
    val aboutVersion: String,
    val aboutDeveloper: String,
    val navHome: String,
    val navServers: String,
    val navImport: String,
    val navSettings: String,
    val importSuccess: String,
    val needConfig: String,
    val requestingPermission: String,
    val tunnelUp: String,
    val disconnected: String,
    val disconnectFailed: String,
    val connectionFailed: String,
    val connectFirst: String,
    val needTwoProfiles: String,
    val comparisonProgress: String,
    val comparisonRestored: String,
    val comparisonRestoreFail: String,
    val comparisonFailed: String,
    val testCompleted: String,
    val testFailed: String,
    val noTestYet: String,
    val compareHint: String,
    val qrInvalid: String,
    val confInvalid: String,
    val readFailed: String,
    val pasteInvalid: String,
    val waiting: String,
    val notChecked: String,    val checkFailed: String,
    val ms: String,
    val rounds: String,
    val noValidProbe: String,
    val amneziaOnly: String,
    val pingLabel: String,
    val pingAll: String,
    val pingingAll: String,
    val pingFailed: String,
    val pingDone: (Int, Int) -> String,
    val themeColor: String,
    val themeColorHint: String,
    val glassStyle: String,
    val iosGlass: String,
    val glassIntensity: String,
    val glassIntensityHint: String,
    val glassMatte: String,
    val glassIos: String,
    val glassStyleHint: String,
    val protocolLabel: String,
    val protocolWg: String,
    val protocolAwg: String,
    val protocolV2Ray: String,
    val protocolHint: String
)

private val En = Strings(
    appTitle = "HPTunnel",
    tagline = "YOUR CONNECTION, YOUR CONTROL",
    privateBadge = "●  PRIVATE",
    readyToConnect = "READY TO CONNECT",
    protectedStatus = "PROTECTED",
    connecting = "CONNECTING…",
    connect = "Connect",
    connected = "Connected",
    connectingShort = "Connecting",
    tapToConnect = "Tap to connect",
    tapToDisconnect = "Tap to disconnect",
    activeConfig = "ACTIVE CONFIGURATION",
    noServerSelected = "No server selected",
    chooseOrImport = "Choose a saved server or import a config",
    addSelect = "ADD / SELECT",
    change = "CHANGE",
    download = "DOWNLOAD",
    upload = "UPLOAD",
    publicIp = "PUBLIC IP",
    currentRoute = "Current route",
    checkIp = "CHECK IP",
    checkIpHint = "Request goes through device routing; full-tunnel configs are needed to verify VPN egress.",
    received = "RECEIVED",
    sent = "SENT",
    total = "Total",
    lastHandshake = "Last handshake",
    manualNote = "Connection controls are manual. No background scanning or automatic switching.",
    yourServers = "Your servers",
    profilesEncrypted = "Profiles are stored encrypted on this device.",
    liveDiagnostics = "LIVE TUNNEL DIAGNOSTICS",
    probeFailures = "Probe failures",
    score = "Score",
    testCurrentTunnel = "TEST CURRENT TUNNEL",
    testing = "TESTING…",
    diagnosticsHint = "Requires an active tunnel. HTTPS probe failures are not true ICMP packet loss.",
    bestComparison = "BEST SERVER COMPARISON",
    comparisonDesc = "Tests every saved profile sequentially, runs two rounds per profile, uses medians, then restores the original tunnel.",
    compareAll = "COMPARE ALL SAVED PROFILES",
    comparing = "COMPARING PROFILES…",
    recommendationOnly = "Recommendation only — no automatic switching.",
    selectRecommended = "SELECT RECOMMENDED PROFILE",
    noRecommendable = "No profile had enough valid data to recommend one.",
    noProfiles = "No profiles imported yet",
    noProfilesHint = "Use Import to add a .conf file, scan a QR code, or paste a configuration.",
    savedProfiles = "SAVED PROFILES",
    selected = "SELECTED",
    tapToSelect = "TAP TO SELECT",
    delete = "DELETE",
    addConfig = "Add configuration",
    importDesc = "Import a real WireGuard tunnel configuration.",
    importFile = "Import .conf file",
    importFileHint = "Choose a WireGuard configuration file",
    scanQr = "Scan QR code",
    scanQrHint = "Read a WireGuard configuration QR",
    pasteConfig = "Paste configuration",
    pasteConfigHint = "Paste the [Interface] and [Peer] text",
    privacyNote = "Your private key stays on this device. Never share your .conf file or private key.",
    pasteTitle = "Paste WireGuard config",
    pastePlaceholder = "[Interface]\nPrivateKey = …\n\n[Peer]\n…",
    importBtn = "Import",
    cancel = "Cancel",
    settings = "Settings",
    settingsDesc = "Personalize your HPTunnel experience.",
    language = "LANGUAGE",
    privacyBehavior = "PRIVACY & BEHAVIOR",
    noBgScans = "No background scans",
    noAutoSwitch = "No automatic server switching",
    manualOnly = "Manual actions only",
    about = "ABOUT",
    aboutVersion = "HPTunnel 0.1.0 • Development preview",
    aboutDeveloper = "Developer: HypoAmir",
    navHome = "Home",
    navServers = "Servers",
    navImport = "Import",
    navSettings = "Settings",
    importSuccess = "Profile encrypted and saved on this device.",
    needConfig = "Import a valid .conf file or paste a config first",
    requestingPermission = "Requesting VPN permission…",
    tunnelUp = "Tunnel is active",
    disconnected = "Disconnected",
    disconnectFailed = "Disconnect failed",
    connectionFailed = "Connection failed",
    connectFirst = "Connect a WireGuard profile first. Tests run only on an active tunnel.",
    needTwoProfiles = "Import at least two profiles to compare.",
    comparisonProgress = "Testing each profile twice. This may take several minutes…",
    comparisonRestored = "Comparison complete. Original tunnel restored.",
    comparisonRestoreFail = "Comparison complete, but original tunnel could not be restored",
    comparisonFailed = "Comparison failed",
    testCompleted = "Test completed",
    testFailed = "Test failed",
    noTestYet = "No test run yet",
    compareHint = "Compare at least two saved profiles",
    qrInvalid = "QR does not contain a WireGuard config",
    confInvalid = "Invalid WireGuard configuration",
    readFailed = "Could not read file",
    pasteInvalid = "Config must contain [Interface] and [Peer]",
    waiting = "Waiting",
    notChecked = "Not checked",
    checkFailed = "Check failed",
    ms = "ms",
    rounds = "rounds",
    noValidProbe = "No valid probe",
    amneziaOnly = "AmneziaWG (full obfuscation)",
    pingLabel = "Ping",
    pingAll = "Ping all",
    pingingAll = "Pinging all profiles…",
    pingFailed = "Ping failed",
    pingDone = { ok, total -> "Ping complete: $ok/$total reachable" },
    themeColor = "THEME COLOR",
    themeColorHint = "Choose an accent color for the app.",
    glassStyle = "GLASS STYLE",
    iosGlass = "iOS Liquid Glass",
    glassIntensity = "GLASS INTENSITY",
    glassIntensityHint = "Adjust transparency, reflections and glass depth.",
    glassMatte = "Matte glass",
    glassIos = "iOS Liquid Glass",
    glassStyleHint = "Matte is denser. Glassy is clear, bright and transparent.",
    protocolLabel = "TUNNEL ENGINE",
    protocolWg = "WIREGUARD",
    protocolAwg = "AMNEZIAWG",
    protocolV2Ray = "V2RAY",
    protocolHint = "Choose AmneziaWG if this profile connects only in the Amnezia app."
)

private val Fa = Strings(
    appTitle = "اچ‌پی‌تانل",
    tagline = "اتصال شما، کنترل شما",
    privateBadge = "●  خصوصی",
    readyToConnect = "آماده اتصال",
    protectedStatus = "محافظت‌شده",
    connecting = "در حال اتصال…",
    connect = "اتصال",
    connected = "متصل",
    connectingShort = "در حال اتصال",
    tapToConnect = "برای اتصال لمس کنید",
    tapToDisconnect = "برای قطع لمس کنید",
    activeConfig = "پیکربندی فعال",
    noServerSelected = "سروری انتخاب نشده",
    chooseOrImport = "یک سرور ذخیره‌شده انتخاب کنید یا کانفیگ وارد کنید",
    addSelect = "افزودن / انتخاب",
    change = "تغییر",
    download = "دانلود",
    upload = "آپلود",
    publicIp = "آی‌پی عمومی",
    currentRoute = "مسیر فعلی",
    checkIp = "بررسی آی‌پی",
    checkIpHint = "درخواست از مسیر فعلی دستگاه می‌رود؛ برای تأیید خروجی VPN به کانفیگ full-tunnel نیاز است.",
    received = "دریافت‌شده",
    sent = "ارسال‌شده",
    total = "مجموع",
    lastHandshake = "آخرین دست‌دهی",
    manualNote = "کنترل اتصال دستی است. اسکن پس‌زمینه یا تعویض خودکار وجود ندارد.",
    yourServers = "سرورهای شما",
    profilesEncrypted = "پروفایل‌ها رمزنگاری‌شده روی این دستگاه ذخیره می‌شوند.",
    liveDiagnostics = "تشخیص زنده تونل",
    probeFailures = "خطای پروب",
    score = "امتیاز",
    testCurrentTunnel = "تست تونل فعلی",
    testing = "در حال تست…",
    diagnosticsHint = "نیاز به تونل فعال دارد. خطای پروب HTTPS معادل packet loss واقعی نیست.",
    bestComparison = "مقایسه بهترین سرور",
    comparisonDesc = "هر پروفایل ذخیره‌شده را پشت سر هم تست می‌کند، دو دور برای هر کدام، میانه می‌گیرد و تونل قبلی را بازمی‌گرداند.",
    compareAll = "مقایسه همه پروفایل‌ها",
    comparing = "در حال مقایسه…",
    recommendationOnly = "فقط پیشنهاد — تعویض خودکار انجام نمی‌شود.",
    selectRecommended = "انتخاب پروفایل پیشنهادی",
    noRecommendable = "هیچ پروفایلی داده کافی برای پیشنهاد نداشت.",
    noProfiles = "هنوز پروفایلی وارد نشده",
    noProfilesHint = "از بخش وارد کردن برای افزودن فایل .conf، اسکن QR یا چسباندن کانفیگ استفاده کنید.",
    savedProfiles = "پروفایل‌های ذخیره‌شده",
    selected = "انتخاب‌شده",
    tapToSelect = "برای انتخاب لمس کنید",
    delete = "حذف",
    addConfig = "افزودن پیکربندی",
    importDesc = "یک پیکربندی واقعی تونل WireGuard وارد کنید.",
    importFile = "ورود فایل .conf",
    importFileHint = "یک فایل پیکربندی WireGuard انتخاب کنید",
    scanQr = "اسکن کد QR",
    scanQrHint = "خواندن QR پیکربندی WireGuard",
    pasteConfig = "چسباندن پیکربندی",
    pasteConfigHint = "متن [Interface] و [Peer] را بچسبانید",
    privacyNote = "کلید خصوصی روی این دستگاه می‌ماند. هرگز فایل .conf یا کلید خصوصی را به اشتراک نگذارید.",
    pasteTitle = "چسباندن کانفیگ WireGuard",
    pastePlaceholder = "[Interface]\nPrivateKey = …\n\n[Peer]\n…",
    importBtn = "ورود",
    cancel = "لغو",
    settings = "تنظیمات",
    settingsDesc = "تجربه اچ‌پی‌تانل را شخصی‌سازی کنید.",
    language = "زبان",
    privacyBehavior = "حریم خصوصی و رفتار",
    noBgScans = "بدون اسکن پس‌زمینه",
    noAutoSwitch = "بدون تعویض خودکار سرور",
    manualOnly = "فقط اقدامات دستی",
    about = "درباره",
    aboutVersion = "اچ‌پی‌تانل ۰٫۱٫۰ • پیش‌نمایش توسعه",
    aboutDeveloper = "توسعه‌دهنده: HypoAmir",
    navHome = "خانه",
    navServers = "سرورها",
    navImport = "ورود",
    navSettings = "تنظیمات",
    importSuccess = "پروفایل رمزنگاری و روی این دستگاه ذخیره شد.",
    needConfig = "ابتدا یک فایل .conf معتبر وارد کنید یا کانفیگ را بچسبانید",
    requestingPermission = "درخواست مجوز VPN…",
    tunnelUp = "تونل فعال شد",
    disconnected = "قطع شد",
    disconnectFailed = "قطع اتصال ناموفق بود",
    connectionFailed = "اتصال ناموفق بود",
    connectFirst = "ابتدا یک پروفایل WireGuard را وصل کنید. تست‌ها فقط روی تونل فعال اجرا می‌شوند.",
    needTwoProfiles = "حداقل دو پروفایل برای مقایسه وارد کنید.",
    comparisonProgress = "هر پروفایل دو بار تست می‌شود. ممکن است چند دقیقه طول بکشد…",
    comparisonRestored = "مقایسه تمام شد. تونل قبلی بازگردانده شد.",
    comparisonRestoreFail = "مقایسه تمام شد، اما تونل قبلی بازگردانده نشد",
    comparisonFailed = "مقایسه ناموفق بود",
    testCompleted = "تست تکمیل شد",
    testFailed = "تست ناموفق بود",
    noTestYet = "هنوز تستی اجرا نشده",
    compareHint = "حداقل دو پروفایل ذخیره‌شده را مقایسه کنید",
    qrInvalid = "QR شامل کانفیگ WireGuard نیست",
    confInvalid = "پیکربندی WireGuard نامعتبر است",
    readFailed = "خواندن فایل ممکن نشد",
    pasteInvalid = "کانفیگ باید شامل [Interface] و [Peer] باشد",
    waiting = "در انتظار",
    notChecked = "بررسی نشده",
    checkFailed = "بررسی ناموفق",
    ms = "میلی‌ثانیه",
    rounds = "دور",
    noValidProbe = "بدون پروب معتبر",
    amneziaOnly = "AmneziaWG (ابهام‌سازی کامل)",
    pingLabel = "پینگ",
    pingAll = "پینگ همه",
    pingingAll = "در حال پینگ همه پروفایل‌ها…",
    pingFailed = "پینگ ناموفق بود",
    pingDone = { ok, total -> "پینگ تمام شد: $ok از $total پاسخ دادند" },
    themeColor = "رنگ تم",
    themeColorHint = "یک رنگ شاخص برای برنامه انتخاب کنید.",
    glassStyle = "سبک شیشه",
    iosGlass = "شیشه مایع iOS",
    glassIntensity = "شدت افکت شیشه‌ای",
    glassIntensityHint = "میزان شفافیت، بازتاب نور و عمق شیشه را تنظیم کنید.",
    glassMatte = "شیشه مات",
    glassIos = "iOS Liquid Glass",
    glassStyleHint = "مات تیره‌تر است. Glassy شفاف، روشن و شیشه‌ای است.",
    protocolLabel = "موتور اتصال",
    protocolWg = "وایرگارد",
    protocolAwg = "امنزیا",
    protocolV2Ray = "V2Ray",
    protocolHint = "اگر این پروفایل فقط در اپ Amnezia وصل می‌شود، گزینه امنزیا را انتخاب کن."
)

private fun stringsFor(lang: String) = if (lang == "فارسی") Fa else En

// ─── Root ──────────────────────────────────────────────────────────────────
@Composable
fun HPTunnelApp() {
    val context = LocalContext.current
    val activity = context as? MainActivity
    var tab by remember { mutableStateOf(Tab.HOME) }
    var openServersOnEngine by remember { mutableStateOf(false) }
    var clayServerPickerRequest by remember { mutableIntStateOf(0) }
    var claySubscriptionRefreshId by remember { mutableStateOf<String?>(null) }
    var clayPingProfileRequestId by remember { mutableStateOf<String?>(null) }
    var clayPingAllRequest by remember { mutableIntStateOf(0) }
    var clayV2RayPingResults by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var clayV2RayPingingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME; openServersOnEngine = false }
    var connected by remember { mutableStateOf(false) }
    // Decrypting saved profiles touches Android Keystore and must never block the UI thread.
    var profiles by remember { mutableStateOf<List<StoredProfile>>(emptyList()) }
    var openVpnProfiles by remember { mutableStateOf<List<OpenVpnProfile>>(emptyList()) }
    var selectedOpenVpnId by remember { mutableStateOf<String?>(null) }
    var showOpenVpnCredentials by remember { mutableStateOf(false) }
    var openVpnUsername by remember { mutableStateOf("") }
    var openVpnPassword by remember { mutableStateOf("") }
    var importedConfig by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ServerConfig?>(null) }
    var protocolChoice by remember { mutableStateOf(TunnelProtocol.WIREGUARD) }
    val enginePrefs = remember { context.getSharedPreferences("hptunnel_engine_settings", android.content.Context.MODE_PRIVATE) }
    var settingsEngineKey by remember { mutableStateOf(enginePrefs.getString("settings_engine_key", "WIREGUARD")?.takeIf { it in setOf("WIREGUARD", "AMNEZIAWG", "OPENVPN", "V2RAY") } ?: "WIREGUARD") }
    var serverCategory by rememberSaveable { mutableStateOf(if (settingsEngineKey == "V2RAY") "v2ray" else "wireguard") }
    var selectedV2RayProfile by remember { mutableStateOf<V2RayProfile?>(null) }
    var activeConnectionEngine by remember { mutableStateOf("") }
    val installedApps = remember(context) {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        context.packageManager.queryIntentActivities(launcher, 0)
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                InstalledApp(packageName, info.loadLabel(context.packageManager).toString())
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
    var startupDataLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(activity) {
        val startupData = withContext(Dispatchers.IO) {
            activity?.loadProfiles().orEmpty() to activity?.loadConfig().orEmpty()
        }
        profiles = startupData.first
        importedConfig = startupData.second
        val openVpnStartup = withContext(Dispatchers.IO) {
            activity?.loadOpenVpnProfiles().orEmpty() to activity?.loadActiveOpenVpnProfile()
        }
        openVpnProfiles = openVpnStartup.first
        selectedOpenVpnId = openVpnStartup.second?.id
        if (openVpnStartup.second != null) {
            val active = openVpnStartup.second!!
            importedConfig = active.config
            selected = ServerConfig(active.id, active.name, "🔐", "OpenVPN profile", active.config)
            protocolChoice = TunnelProtocol.OPENVPN
            settingsEngineKey = "OPENVPN"
        } else {
            selected = profiles.firstOrNull { it.config == importedConfig }?.let {
                ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config)
            }
            protocolChoice = profiles.firstOrNull { it.id == selected?.id }?.protocolOverride
                ?.let { runCatching { TunnelProtocol.valueOf(it) }.getOrDefault(TunnelProtocol.WIREGUARD) }
                ?: TunnelProtocol.WIREGUARD
        }
        selectedV2RayProfile = withContext(Dispatchers.IO) {
            val selectedV2RayId = context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                .getString("selected_profile_id", "").orEmpty()
            V2RayProfileStore(context).loadProfiles().firstOrNull { it.id == selectedV2RayId }
        }
        startupDataLoaded = true
    }
    var downloadMbps by remember { mutableStateOf(0.0) }
    var uploadMbps by remember { mutableStateOf(0.0) }
    var rxPrevious by remember { mutableStateOf<Long?>(null) }
    var txPrevious by remember { mutableStateOf<Long?>(null) }
    var totalRx by remember { mutableStateOf(0L) }
    var totalTx by remember { mutableStateOf(0L) }
    var handshake by remember { mutableStateOf("—") }
    var publicIp by remember { mutableStateOf("") }
    var connectionMessage by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("English") }
    val themePrefs = remember { context.getSharedPreferences("hptunnel_theme", android.content.Context.MODE_PRIVATE) }
    val designMode = true
    var visualTheme by remember { mutableStateOf(themePrefs.getString("visual_theme", "minimal") ?: "minimal") }
    var appRootWindowOffset by remember { mutableStateOf(Offset.Zero) }
    var themeWaveVisible by remember { mutableStateOf(false) }
    var themeWaveCenter by remember { mutableStateOf(Offset.Zero) }
    var themeWaveColor by remember { mutableStateOf(Color(0xFF07080B)) }
    val themeWaveProgress = remember { Animatable(0f) }
    val themeWaveAlpha = remember { Animatable(1f) }
    val themeTransitionScope = rememberCoroutineScope()
    fun changeVisualTheme(value: String, windowPoint: Offset = Offset.Zero) {
        if (value == visualTheme || themeWaveVisible) return
        themeTransitionScope.launch {
            themeWaveColor = when (value) {
                "clay" -> Color(android.graphics.Color.parseColor(themePrefs.getString("clay_surface", CLAY_DEFAULT_SURFACE) ?: CLAY_DEFAULT_SURFACE))
                "dark_glass" -> Color(0xFF0A111D)
                else -> Color(0xFF07080B)
            }
            themeWaveCenter = if (windowPoint == Offset.Zero) Offset.Zero else windowPoint - appRootWindowOffset
            themeWaveProgress.snapTo(0f)
            themeWaveAlpha.snapTo(1f)
            themeWaveVisible = true
            themeWaveProgress.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            visualTheme = value
            themePrefs.edit().putString("visual_theme", value).apply()
            themeWaveAlpha.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            themeWaveVisible = false
        }
    }
    val darkGlassMode = visualTheme == "dark_glass"
    val hazeState = remember { HazeState() }
    val liquidGlassState = remember { GlassState() }
    val clayMode = visualTheme == "clay"
    var darkGlassMotionLevel by remember { mutableStateOf(themePrefs.getInt("dark_glass_motion", 82).coerceIn(0, 100) / 100f) }
    var darkGlassGloss by remember { mutableStateOf(themePrefs.getInt("dark_glass_gloss", 68).coerceIn(0, 100) / 100f) }
    var darkGlassBrightness by remember { mutableStateOf(themePrefs.getInt("dark_glass_brightness", 100).coerceIn(65, 135) / 100f) }
    LaunchedEffect(Unit) { themePrefs.edit().putString("design_mode", "minimal").apply() }
    var themeId by remember { mutableStateOf(themePrefs.getString("theme_id", "ice") ?: "ice") }
    var customPrimaryHex by remember { mutableStateOf(themePrefs.getString("custom_primary", "#2196F3") ?: "#2196F3") }
    var customSecondaryHex by remember { mutableStateOf(themePrefs.getString("custom_secondary", "#F44336") ?: "#F44336") }
    var glassStyle by remember {
        mutableStateOf(
            if ((themePrefs.getString("glass_style", "matte") ?: "matte") in setOf("glassy", "ios")) GlassStyle.GLASSY else GlassStyle.MATTE
        )
    }
    var glassIntensity by remember {
        mutableStateOf(themePrefs.getInt("glass_intensity", 72).coerceIn(0, 100) / 100f)
    }
    val palette = if (themeId == "custom") AppPalette("custom", Color(android.graphics.Color.parseColor(customPrimaryHex)), Color(android.graphics.Color.parseColor(customSecondaryHex)), Color(android.graphics.Color.parseColor(customPrimaryHex)).copy(alpha = 0.88f)) else ThemePresets.firstOrNull { it.id == themeId } ?: ThemePresets.first()
    var claySurfaceHex by remember { mutableStateOf(themePrefs.getString("clay_surface", CLAY_DEFAULT_SURFACE) ?: CLAY_DEFAULT_SURFACE) }
    var clayAccentHex by remember { mutableStateOf(themePrefs.getString("clay_accent", CLAY_DEFAULT_ACCENT) ?: CLAY_DEFAULT_ACCENT) }
    val targetClaySurface = clayTone(claySurfaceHex)
    val targetClayAccent = clayTone(clayAccentHex)
    val animatedClaySurface by animateColorAsState(targetClaySurface, tween(520, easing = FastOutSlowInEasing), label = "themeClaySurface")
    val animatedClayAccent by animateColorAsState(targetClayAccent, tween(520, easing = FastOutSlowInEasing), label = "themeClayAccent")
    val clayColors = ClayColors(
        animatedClaySurface, animatedClayAccent, claySurfaceHex, clayAccentHex
    ) { surface, accent ->
        claySurfaceHex = surface
        clayAccentHex = accent
        themePrefs.edit().putString("clay_surface", surface).putString("clay_accent", accent).apply()
    }
    val targetPalette = if (clayMode) AppPalette(
        "clay", targetClayAccent,
        androidx.compose.ui.graphics.lerp(targetClayAccent, Color.White, 0.25f),
        androidx.compose.ui.graphics.lerp(targetClayAccent, Color.Black, 0.25f)
    ) else palette
    val animatedPaletteAccent by animateColorAsState(targetPalette.accent, tween(520, easing = FastOutSlowInEasing), label = "themePaletteAccent")
    val animatedPaletteBright by animateColorAsState(targetPalette.accentBright, tween(520, easing = FastOutSlowInEasing), label = "themePaletteBright")
    val animatedPaletteDeep by animateColorAsState(targetPalette.accentDeep, tween(520, easing = FastOutSlowInEasing), label = "themePaletteDeep")
    val activePalette = targetPalette.copy(accent = animatedPaletteAccent, accentBright = animatedPaletteBright, accentDeep = animatedPaletteDeep)
    var diagnostics by remember { mutableStateOf<DiagnosticsResult?>(null) }
    var diagnosticsRunning by remember { mutableStateOf(false) }
    var diagnosticsMessage by remember { mutableStateOf("") }
    var comparisonReport by remember { mutableStateOf<ProfileComparisonReport?>(null) }
    var comparisonRunning by remember { mutableStateOf(false) }
    var pingRunning by remember { mutableStateOf(false) }
    var pingMessage by remember { mutableStateOf("") }
    var openVpnPingRunning by remember { mutableStateOf(false) }
    var openVpnPingMessage by remember { mutableStateOf("") }
    var openVpnPingResults by remember { mutableStateOf<Map<String, Long?>>(emptyMap()) }
    var comparisonMessage by remember { mutableStateOf("") }

    val s = stringsFor(language)
    val isRtl = language == "فارسی"
    val connectOpenVpnNow: (String, String) -> Unit = { username, password ->
        val mtuText = enginePrefs.getString("mtu_OPENVPN", "").orEmpty()
        val mtuValue = mtuText.toIntOrNull()
        if (mtuText.isNotBlank() && (mtuValue == null || mtuValue !in 576..9000)) {
            connectionMessage = if (language == "فارسی") "MTU باید بین 576 تا 9000 باشد." else "MTU must be between 576 and 9000."
        } else {
            connectionMessage = s.requestingPermission
            activity?.connectOpenVpn(
                importedConfig, username, password,
                dnsServers = enginePrefs.getString("dns_OPENVPN", "").orEmpty(),
                mtu = mtuValue,
                ipv6Enabled = enginePrefs.getBoolean("openvpn_ipv6", true),
                redirectGateway = enginePrefs.getBoolean("openvpn_redirect_gateway", true),
                blockOutsideDns = enginePrefs.getBoolean("openvpn_block_outside_dns", true),
                appMode = enginePrefs.getString("app_mode_OPENVPN", "all") ?: "all",
                packages = enginePrefs.getStringSet("apps_OPENVPN", emptySet()).orEmpty().toList()
            ) { result ->
                result.onSuccess { connected = true; activeConnectionEngine = "OPENVPN"; connectionMessage = s.tunnelUp }
                result.onFailure { connected = false; connectionMessage = it.message ?: s.connectionFailed }
            }
        }
    }
    val toggleConnection: () -> Unit = {
        if (connected) {
            if (activeConnectionEngine == "OPENVPN") {
                activity?.disconnectOpenVpn { result ->
                    result.onSuccess { connected = false; activeConnectionEngine = ""; connectionMessage = s.disconnected }
                    result.onFailure { connectionMessage = it.message ?: s.disconnectFailed }
                }
            } else if (activeConnectionEngine == "V2RAY") {
                activity?.disconnectV2Ray { result ->
                    result.onSuccess { connected = false; activeConnectionEngine = ""; connectionMessage = s.disconnected }
                    result.onFailure { connectionMessage = it.message ?: s.disconnectFailed }
                }
            } else {
                activity?.disconnectWireGuard { result ->
                    result.onSuccess { connected = false; activeConnectionEngine = ""; connectionMessage = s.disconnected }
                    result.onFailure { connectionMessage = it.message ?: s.disconnectFailed }
                }
            }
        } else if (settingsEngineKey == "OPENVPN") {
            val profile = openVpnProfiles.firstOrNull { it.id == selectedOpenVpnId }
            if (profile == null || importedConfig.isBlank()) {
                connectionMessage = if (language == "فارسی") "ابتدا یک پروفایل OpenVPN انتخاب کن." else "Select an OpenVPN profile first."
                serverCategory = "openvpn"
                if (clayMode) {
                    clayServerPickerRequest++
                } else {
                    openServersOnEngine = true
                    tab = Tab.SERVERS
                }
            } else if (Regex("(?im)^\\s*auth-user-pass\\s*$").containsMatchIn(importedConfig)) {
                showOpenVpnCredentials = true
            } else connectOpenVpnNow("", "")
        } else if (settingsEngineKey == "V2RAY") {
            val profile = selectedV2RayProfile
            if (profile == null) {
                connectionMessage = if (language == "فارسی") "ابتدا یک سرور V2Ray انتخاب کن." else "Select a V2Ray server first."
                serverCategory = "v2ray"
                if (clayMode) {
                    clayServerPickerRequest++
                } else {
                    openServersOnEngine = true
                    tab = Tab.SERVERS
                }
            } else {
                val key = "V2RAY"
                val mtu = enginePrefs.getString("mtu_$key", "")?.toIntOrNull() ?: 1400
                val mode = enginePrefs.getString("app_mode_$key", "all") ?: "all"
                val apps = enginePrefs.getStringSet("apps_$key", emptySet()).orEmpty().toList()
                if (mode == "include" && apps.isEmpty()) {
                    connectionMessage = if (language == "فارسی") "برای حالت فقط برنامه‌های انتخاب‌شده، حداقل یک برنامه انتخاب کن." else "Select at least one app for Only selected mode."
                } else {
                    connectionMessage = s.requestingPermission
                    activity?.connectV2Ray(profile.raw, enginePrefs.getString("dns_$key", "").orEmpty().ifBlank { "1.1.1.1" }, mtu, mode, apps) { result ->
                        result.onSuccess { connected = true; activeConnectionEngine = "V2RAY"; connectionMessage = s.tunnelUp }
                        result.onFailure { connected = false; connectionMessage = it.message ?: s.connectionFailed }
                    }
                }
            }
        } else if (importedConfig.isBlank()) {
            connectionMessage = s.needConfig
            serverCategory = "wireguard"
            if (clayMode) {
                clayServerPickerRequest++
            } else {
                openServersOnEngine = true
                tab = Tab.SERVERS
            }
        } else {
            val engineKey = protocolChoice.name
            val mtuText = enginePrefs.getString("mtu_$engineKey", "").orEmpty()
            val mtuValue = mtuText.toIntOrNull()
            if (mtuText.isNotBlank() && (mtuValue == null || mtuValue !in 576..9000)) {
                connectionMessage = if (language == "فارسی") "MTU باید بین 576 تا 9000 باشد." else "MTU must be between 576 and 9000."
            } else {
                connectionMessage = s.requestingPermission
                val selectedApps = enginePrefs.getStringSet("apps_$engineKey", emptySet()).orEmpty()
                val appMode = enginePrefs.getString("app_mode_$engineKey", "all") ?: "all"
                if (appMode == "include" && selectedApps.isEmpty()) {
                    connectionMessage = if (language == "فارسی") "برای حالت فقط برنامه‌های انتخاب‌شده، حداقل یک برنامه انتخاب کن." else "Select at least one app for Only selected mode."
                } else {
                    val tunnelOptions = TunnelOptions(
                        dnsServers = enginePrefs.getString("dns_$engineKey", "").orEmpty(),
                        mtu = mtuValue,
                        includedApplications = if (appMode == "include") selectedApps else emptySet(),
                        excludedApplications = if (appMode == "exclude") selectedApps else emptySet()
                    )
                    activity?.connectWireGuard(importedConfig, protocolChoice, tunnelOptions) { result ->
                        result.onSuccess { connected = true; activeConnectionEngine = engineKey; connectionMessage = s.tunnelUp }
                        result.onFailure { connected = false; connectionMessage = it.message?.takeIf { msg -> msg.isNotBlank() } ?: s.connectionFailed }
                    }
                }
            }
        }
    }

    // Seed messages once language is known
    LaunchedEffect(language) {
        if (publicIp.isEmpty() || publicIp == En.notChecked || publicIp == Fa.notChecked) {
            publicIp = s.notChecked
        }
        if (connectionMessage.isEmpty() ||
            connectionMessage == En.needConfig || connectionMessage == Fa.needConfig ||
            connectionMessage.contains("Import a real")
        ) {
            connectionMessage = s.needConfig
        }
        if (diagnosticsMessage.isEmpty() || diagnosticsMessage == En.noTestYet || diagnosticsMessage == Fa.noTestYet) {
            diagnosticsMessage = s.noTestYet
        }
        if (comparisonMessage.isEmpty() || comparisonMessage == En.compareHint || comparisonMessage == Fa.compareHint) {
            comparisonMessage = s.compareHint
        }
        if (handshake == "Waiting" || handshake == En.waiting || handshake == Fa.waiting) {
            handshake = if (!connected) "—" else s.waiting
        }
    }

    LaunchedEffect(connected, activeConnectionEngine) {
        if (connected) {
            while (true) {
                val readStats: ((Result<TunnelStats>) -> Unit) -> Unit = { callback ->
                    val currentActivity = activity
                    if (currentActivity == null) {
                        callback(Result.failure(IllegalStateException("VPN activity unavailable")))
                    } else if (activeConnectionEngine == "V2RAY") {
                        currentActivity.readV2RayStats(callback)
                    } else if (activeConnectionEngine == "OPENVPN") {
                        currentActivity.readOpenVpnStats(callback)
                    } else {
                        currentActivity.readTunnelStats(callback)
                    }
                }
                readStats { result ->
                    result.onSuccess { stats ->
                        rxPrevious?.let { downloadMbps = ((stats.rxBytes - it).coerceAtLeast(0) * 8.0 / 1_000_000.0) }
                        txPrevious?.let { uploadMbps = ((stats.txBytes - it).coerceAtLeast(0) * 8.0 / 1_000_000.0) }
                        rxPrevious = stats.rxBytes
                        txPrevious = stats.txBytes
                        totalRx = stats.rxBytes
                        totalTx = stats.txBytes
                        handshake = stats.lastHandshakeMillis?.let {
                            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                                .format(java.util.Date(it))
                        } ?: s.waiting
                    }
                }
                delay(1000)
            }
        } else {
            downloadMbps = 0.0
            uploadMbps = 0.0
            rxPrevious = null
            txPrevious = null
        }
    }

    // Connection duration shown in the header badge. Starts when the tunnel comes up, resets when it goes down.
    var connectedSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(connected) {
        if (connected) {
            val start = android.os.SystemClock.elapsedRealtime()
            while (true) {
                connectedSeconds = (android.os.SystemClock.elapsedRealtime() - start) / 1000
                delay(500)
            }
        } else {
            connectedSeconds = 0L
        }
    }

    // Loading screen shown once when the app opens (survives rotation without replaying).
    var splashVisible by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(SPLASH_DURATION_MS)
        // Keep the splash visible until background profile decryption is complete.
        while (!startupDataLoaded) delay(50)
        splashVisible = false
    }

    val baseScheme = androidx.compose.material3.MaterialTheme.colorScheme
    val scheme = if (clayMode) baseScheme.copy(
        primary = clayColors.accent, onPrimary = Color(0xFF15151A), secondary = clayColors.accent,
        surface = clayColors.surface, onSurface = if (clayColors.surface.luminance() > 0.48f) Color(0xFF202B3A) else Color(0xFFFFF8F5),
        onSurfaceVariant = if (clayColors.surface.luminance() > 0.48f) Color(0xFF536174) else Color(0xFFD8C9D0),
        surfaceVariant = clayColors.surface, surfaceContainer = clayColors.surface,
        surfaceContainerHigh = clayColors.surface, surfaceContainerHighest = clayColors.surface,
        background = clayColors.surface, onBackground = if (clayColors.surface.luminance() > 0.48f) Color(0xFF202B3A) else Color(0xFFFFF8F5),
        outline = clayColors.accent.copy(alpha = 0.65f)
    ) else baseScheme
    androidx.compose.material3.MaterialTheme(colorScheme = scheme) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalPalette provides activePalette,
        LocalHazeState provides hazeState,
        LocalClayColors provides clayColors,
        LocalGlassStyle provides if (designMode) GlassStyle.MATTE else glassStyle,
        LocalGlassIntensity provides if (designMode) 0.12f else glassIntensity,
        LocalMinimalDesign provides designMode,
        LocalDarkGlass provides darkGlassMode,
        LocalClay provides clayMode,
        LocalDarkGlassMotion provides darkGlassMotionLevel,
        LocalDarkGlassGloss provides darkGlassGloss,
        LocalLiquidGlassState provides if (clayMode) null else liquidGlassState
    ) {
        LiquidGlassRoot(
            enabled = !clayMode,
            state = liquidGlassState,
            profile = if (darkGlassMode) LiquidGlassProfile.Dark.copy(gloss = darkGlassGloss, brightness = darkGlassBrightness) else LiquidGlassProfile.Minimal,
            modifier = Modifier.fillMaxSize()
                .onGloballyPositioned { appRootWindowOffset = it.positionInWindow() }
                .drawWithContent {
                    drawContent()
                    if (themeWaveVisible) {
                        val center = if (themeWaveCenter == Offset.Zero) Offset(size.width / 2f, size.height / 2f) else themeWaveCenter
                        val farthest = listOf(
                            Offset(0f, 0f), Offset(size.width, 0f),
                            Offset(0f, size.height), Offset(size.width, size.height)
                        ).maxOf { (it - center).getDistance() }
                        drawCircle(
                            color = themeWaveColor.copy(alpha = themeWaveAlpha.value.coerceIn(0f, 1f)),
                            radius = farthest * themeWaveProgress.value,
                            center = center
                        )
                    }
                }
        ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = SoftWhite
        ) { innerPadding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (LocalClay.current) {
                            // One shared Clay canvas across Home, Servers and Settings.
                            // The selected surface colour is the source of every page background.
                            val base = LocalClayColors.current.surface
                            Brush.verticalGradient(
                                listOf(
                                    androidx.compose.ui.graphics.lerp(base, Color.White, 0.035f),
                                    base,
                                    androidx.compose.ui.graphics.lerp(base, Color.Black, 0.055f)
                                )
                            )
                        } else if (LocalMinimalDesign.current) Brush.verticalGradient(listOf(Color(0xFF07080B), Color(0xFF07080B)))
                        else backgroundBrush(LocalGlassStyle.current, LocalPalette.current.accent, LocalGlassIntensity.current)
                    )
                    .padding(innerPadding)
            ) {
                if (LocalDarkGlass.current) {
                    DarkGlassAtmosphere(
                        Modifier.fillMaxSize().hazeSource(hazeState, zIndex = -1f),
                        LocalDarkGlassMotion.current
                    )
                }
                // Soft ambient glow (much subtler on Clay so neumorphic depth stays clean)
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-80).dp)
                        .size(if (LocalClay.current) 220.dp else 280.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    LocalPalette.current.accent.copy(alpha = if (LocalClay.current) 0.10f else 0.28f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                ) {
                    // The capsule adds 6dp above/below the content, so the spacers shrink by the same                    // amount (2 + 6 instead of 8 + 12) and everything under the header stays where it was.
                    Spacer(Modifier.height(2.dp))

                    if (!designMode && !LocalDarkGlass.current) {
                    // Main app header — capsule bar styled like the bottom navigation
                    val headerTokens = tokensFor(LocalGlassStyle.current, LocalPalette.current.accent, LocalGlassIntensity.current)
                    val headerShape = RoundedCornerShape(50)
                    Box(
                        Modifier
                            // Same trick as the nav bar's width: extend 8dp past the content margin on each side
                            .layout { measurable, constraints ->
                                val extra = 8.dp.roundToPx() * 2
                                val width = constraints.maxWidth + extra
                                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
                            }
                            .clip(headerShape)
                            .background(headerTokens.navBg)
                            .border(1.5.dp, headerTokens.navBorder, headerShape)
                    ) {
                        if (LocalGlassStyle.current == GlassStyle.GLASSY) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                            Color.White.copy(alpha = 0.10f + 0.23f * LocalGlassIntensity.current),
                            Color.White.copy(alpha = 0.03f + 0.06f * LocalGlassIntensity.current)
                        )
                                        )
                                    )
                            )
                        }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Text(
                                "HPTunnel",
                                color = clayAwareText(SoftWhite),
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 16.dp, end = 124.dp)
                            )
                            val badgeTokens = tokensFor(LocalGlassStyle.current, LocalPalette.current.accent, LocalGlassIntensity.current)
                            val badgeAccent = LocalPalette.current.accent
                            val badgeGlassState = LocalLiquidGlassState.current
                            val badgeGlassId = remember { Any() }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .widthIn(min = 116.dp)
                                    .then(if (!LocalClay.current && badgeGlassState != null) Modifier.liquidGlass(badgeGlassState, badgeGlassId, radius = 50.dp, selected = connected) else Modifier),
                                color = badgeAccent.copy(alpha = if (connected) 0.26f else 0.16f),
                                shape = RoundedCornerShape(50),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.5.dp,
                                    if (connected) badgeAccent.copy(alpha = 0.75f) else badgeTokens.navBorder
                                )
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (connected) LocalPalette.current.accentBright else Muted)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (connected) formatDuration(connectedSeconds) else s.disconnected,
                                        color = if (connected) clayReadableAccent(LocalPalette.current.accentBright) else clayAwareText(SoftWhite),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    }


                    } else {
                        if (LocalClay.current) {
                        // ClayHome owns the reference-style top bar; avoid rendering a duplicate header above it.
                        if (tab != Tab.HOME) ClayPageHeader(
                            title = when (tab) {
                                Tab.SERVERS -> if (language == "فارسی") "سرورها" else "Servers"
                                Tab.SETTINGS -> s.settings
                                else -> "HPTunnel"
                            },
                            connected = connected,
                            connectedSeconds = connectedSeconds
                        )
                    } else if (!LocalDarkGlass.current) MinimalHeader(
                        connected = connected,
                        connectedSeconds = connectedSeconds,
                    )
                    }

                    Spacer(Modifier.height(6.dp))

                    val scrollState = rememberScrollState()
                    LaunchedEffect(tab) { scrollState.scrollTo(0) }

                    // A single-layer page entrance avoids composing two full screens.
                    val pageEntrance = remember { Animatable(1f) }
                    LaunchedEffect(tab) {
                        pageEntrance.snapTo(0.965f)
                        pageEntrance.animateTo(
                            1f,
                            animationSpec = tween(190, easing = FastOutSlowInEasing)
                        )
                    }

                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = pageEntrance.value
                                translationY = (1f - pageEntrance.value) * 10.dp.toPx()
                                val scale = 0.992f + pageEntrance.value * 0.008f
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                        ) {
                            // Render only the active page. AnimatedContent kept both the outgoing and
                            // incoming screens composed during navigation, doubling expensive
                            // glass cards, settings controls and server rows on mid-range devices.
                            key(tab) {
                            when (tab) {
                                Tab.HOME -> if (LocalClay.current) ClayHome(
                                    isFa = language == "فارسی", connected = connected,
                                    serverName = if (settingsEngineKey == "V2RAY") selectedV2RayProfile?.name else selected?.name,
                                    selectedV2RaySourceUrl = if (settingsEngineKey == "V2RAY") selectedV2RayProfile?.sourceUrl else null,
                                    engineKey = settingsEngineKey, download = downloadMbps.toDouble(), upload = uploadMbps.toDouble(), message = connectionMessage,
                                    profiles = profiles, selectedId = selected?.id,
                                    openVpnProfiles = openVpnProfiles, selectedOpenVpnId = selectedOpenVpnId, openVpnPings = openVpnPingResults,
                                    selectedV2RayId = selectedV2RayProfile?.id,
                                    v2rayPingResults = clayV2RayPingResults, v2rayPingingIds = clayV2RayPingingIds,
                                    onPingV2RayProfile = { clayPingProfileRequestId = it },
                                    onPingAllV2Ray = { clayPingAllRequest++ },
                                    onToggle = toggleConnection,
                                    serverPickerRequest = clayServerPickerRequest,
                                    onClear = { selected = null; importedConfig = ""; connectionMessage = "" },
                                    onEngine = { key ->
                                        settingsEngineKey = key
                                        serverCategory = when (key) { "V2RAY" -> "v2ray"; "OPENVPN" -> "openvpn"; else -> "wireguard" }
                                        if (key != "V2RAY") protocolChoice = runCatching { TunnelProtocol.valueOf(key) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                        enginePrefs.edit().putString("settings_engine_key", key).apply()
                                    },
                                    onSelectWg = { profile ->
                                        activity?.setActiveProfile(profile.id)
                                        selected = ServerConfig(profile.id, profile.name, "🔒", profile.endpoint, profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                        settingsEngineKey = protocolChoice.name
                                        enginePrefs.edit().putString("settings_engine_key", protocolChoice.name).apply()
                                    },
                                    onSelectOpenVpn = { profile ->
                                        activity?.setActiveOpenVpnProfile(profile.id)
                                        selectedOpenVpnId = profile.id
                                        selected = ServerConfig(profile.id, profile.name, "🔐", "OpenVPN profile", profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = TunnelProtocol.OPENVPN
                                        settingsEngineKey = "OPENVPN"
                                        enginePrefs.edit().putString("settings_engine_key", "OPENVPN").apply()
                                    },
                                    onSelectV2Ray = { profile ->
                                        selectedV2RayProfile = profile
                                        context.getSharedPreferences("hptunnel_v2ray_state", android.content.Context.MODE_PRIVATE)
                                            .edit().putString("selected_profile_id", profile.id).apply()
                                        settingsEngineKey = "V2RAY"
                                        enginePrefs.edit().putString("settings_engine_key", "V2RAY").apply()
                                    },
                                    onDeleteWg = { profile ->
                                        if (connected && selected?.id == profile.id) toggleConnection()
                                        activity?.deleteProfile(profile.id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        if (selected?.id == profile.id) {
                                            selected = null
                                            importedConfig = ""
                                            activity?.setActiveProfile("")
                                        }
                                    },
                                    onDeleteOpenVpn = { profile ->
                                        if (connected && selectedOpenVpnId == profile.id) toggleConnection()
                                        activity?.deleteOpenVpnProfile(profile.id)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        if (selectedOpenVpnId == profile.id) {
                                            selectedOpenVpnId = null
                                            activity?.setActiveOpenVpnProfile(null)
                                            selected = null
                                            importedConfig = ""
                                        }
                                    },
                                    onUpdateWg = { profile, newName, newConfig ->
                                        if (connected && selected?.id == profile.id) toggleConnection()
                                        val protocol = when (AmneziaConfig.detect(newConfig).family) {
                                            AmneziaConfig.Family.AMNEZIAWG -> TunnelProtocol.AMNEZIAWG
                                            AmneziaConfig.Family.WIREGUARD -> TunnelProtocol.WIREGUARD
                                        }
                                        activity?.saveProfile(profile.id, newConfig, newName)
                                        activity?.setProfileProtocol(profile.id, protocol)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        if (selected?.id == profile.id) {
                                            selected = profiles.firstOrNull { it.id == profile.id }?.let { ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config) }
                                            importedConfig = newConfig
                                            protocolChoice = protocol
                                            settingsEngineKey = protocol.name
                                            enginePrefs.edit().putString("settings_engine_key", protocol.name).apply()
                                        }
                                    },
                                    onUpdateOpenVpn = { profile, newName, newConfig ->
                                        if (connected && selectedOpenVpnId == profile.id) toggleConnection()
                                        activity?.saveOpenVpnProfile(profile.id, newConfig, newName)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        if (selectedOpenVpnId == profile.id) {
                                            selected = ServerConfig(profile.id, newName, "🔐", "OpenVPN profile", newConfig)
                                            importedConfig = newConfig
                                        }
                                    },
                                    onPing = {
                                        if (settingsEngineKey == "OPENVPN") activity?.pingAllOpenVpnProfiles(openVpnProfiles) { r -> r.onSuccess { openVpnPingResults = it } }
                                        else {
                                            val engineProfiles = when (settingsEngineKey) {
                                                "AMNEZIAWG" -> profiles.filter { it.protocolOverride == "AMNEZIAWG" }
                                                else -> profiles.filter { it.protocolOverride != "AMNEZIAWG" }
                                            }
                                            activity?.pingAllProfiles(engineProfiles) { r -> r.onSuccess { profiles = activity?.loadProfiles().orEmpty() } }
                                        }
                                    },
                                    onManage = {},
                                    onSettings = { tab = Tab.SETTINGS },
                                    onUpdateSubscription = { subscriptionId -> claySubscriptionRefreshId = subscriptionId },
                                    visualTheme = visualTheme,
                                    onVisualTheme = { value, point -> changeVisualTheme(value, point) },
                                    managementContent = {
                                        if (settingsEngineKey == "V2RAY") {
                                            V2RayServersPanel(
                                                language,
                                                clayHomeMode = true,
                                                onDataChanged = { clayServerPickerRequest++ },
                                                 refreshSubscriptionId = claySubscriptionRefreshId,
                                                 onRefreshHandled = { claySubscriptionRefreshId = null },
                                                 pingProfileRequestId = clayPingProfileRequestId,
                                                 onPingProfileHandled = { clayPingProfileRequestId = null },
                                                 pingAllRequest = clayPingAllRequest,
                                                 onPingStateChanged = { results, running -> clayV2RayPingResults = results; clayV2RayPingingIds = running },
                                                onProfileSelected = { profile ->
                                                    selectedV2RayProfile = profile
                                                    if (profile != null) {
                                                        settingsEngineKey = "V2RAY"
                                                        enginePrefs.edit().putString("settings_engine_key", "V2RAY").apply()
                                                    }
                                                }
                                            )
                                        } else {
                                            ImportScreen(
                                                s = s,
                                                engineKey = settingsEngineKey,
                                                onOpenVpnConfig = { config, fileName ->
                                                    val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                                    activity?.saveOpenVpnProfile(id, config, fileName)
                                                    activity?.setActiveOpenVpnProfile(id)
                                                    openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                                    selectedOpenVpnId = id
                                                    selected = ServerConfig(id, fileName ?: "OpenVPN server", "🔐", "OpenVPN profile", config)
                                                    importedConfig = config
                                                    protocolChoice = TunnelProtocol.OPENVPN
                                                    settingsEngineKey = "OPENVPN"
                                                    serverCategory = "openvpn"
                                                    enginePrefs.edit().putString("settings_engine_key", "OPENVPN").apply()
                                                    connectionMessage = if (language == "فارسی") "پروفایل OpenVPN وارد شد." else "OpenVPN profile imported."
                                                },
                                                onConfig = { config, fileName ->
                                                    val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                                    activity?.saveProfile(id, config, fileName)
                                                    val targetProtocol = when (AmneziaConfig.detect(config).family) { AmneziaConfig.Family.AMNEZIAWG -> TunnelProtocol.AMNEZIAWG; AmneziaConfig.Family.WIREGUARD -> TunnelProtocol.WIREGUARD }
                                                    activity?.setProfileProtocol(id, targetProtocol)
                                                    activity?.setActiveProfile(id)
                                                    profiles = activity?.loadProfiles().orEmpty()
                                                    val profile = profiles.firstOrNull { it.id == id }
                                                    selected = profile?.let { ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config) }
                                                    importedConfig = config
                                                    protocolChoice = targetProtocol
                                                    settingsEngineKey = targetProtocol.name
                                                    serverCategory = "wireguard"
                                                    enginePrefs.edit().putString("settings_engine_key", targetProtocol.name).apply()
                                                    connectionMessage = if (targetProtocol == TunnelProtocol.AMNEZIAWG) { if (language == "فارسی") "کانفیگ AmneziaWG شناسایی و وارد شد." else "AmneziaWG configuration detected and imported." } else s.importSuccess
                                                }
                                            )
                                        }
                                    }
                                ) else HomeScreen(
                                    s = s,
                                    connected = connected,
                                    connectedSeconds = connectedSeconds,
                                    server = if (settingsEngineKey == "V2RAY") selectedV2RayProfile?.let { ServerConfig(it.id, it.name, "🔒", "${it.server}${it.port?.let { port -> ":$port" }.orEmpty()}", "") } else selected,
                                    protocol = protocolChoice,
                                    engineKey = settingsEngineKey,
                                    onEngineChange = { key ->
                                        settingsEngineKey = key
                                        serverCategory = when (key) {
                                            "V2RAY" -> "xray"
                                            "OPENVPN" -> "openvpn"
                                            else -> "wireguard"
                                        }
                                        if (key != "V2RAY") {
                                            protocolChoice = runCatching { TunnelProtocol.valueOf(key) }
                                                .getOrDefault(protocolChoice)
                                        }
                                        enginePrefs.edit().putString("settings_engine_key", key).apply()
                                    },
                                    onProtocolChange = { protocol ->
                                        protocolChoice = protocol
                                        settingsEngineKey = protocol.name
                                        serverCategory = if (protocol == TunnelProtocol.OPENVPN) "openvpn" else "wireguard"
                                        enginePrefs.edit().putString("settings_engine_key", protocol.name).apply()
                                    },
                                    message = connectionMessage,
                                    download = downloadMbps,
                                    upload = uploadMbps,
                                    received = totalRx,
                                    sent = totalTx,
                                    handshake = handshake,
                                    publicIp = publicIp,
                                    onToggle = toggleConnection,
                                    onSettings = { tab = Tab.SETTINGS },
                                    onChooseServer = { serverCategory = if (settingsEngineKey == "V2RAY") "xray" else if (settingsEngineKey == "OPENVPN") "openvpn" else "wireguard"; tab = Tab.SERVERS },
                                    onCheckIp = {
                                        activity?.fetchPublicIp {
                                            it.onSuccess { ip -> publicIp = ip }
                                                .onFailure { publicIp = s.checkFailed }
                                        }
                                    },
                                    onSwitchMinimal = { },
                                    language = language,
                                    profiles = profiles,
                                    selectedId = selected?.id,
                                    openVpnProfiles = openVpnProfiles,
                                    selectedOpenVpnId = selectedOpenVpnId,
                                    openVpnPings = openVpnPingResults,
                                    onSelectWg = { profile ->
                                        activity?.setActiveProfile(profile.id)
                                        selected = ServerConfig(profile.id, profile.name, "🔒", profile.endpoint, profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                        settingsEngineKey = protocolChoice.name
                                        enginePrefs.edit().putString("settings_engine_key", protocolChoice.name).apply()
                                    },
                                    onSelectOpenVpn = { profile ->
                                        activity?.setActiveOpenVpnProfile(profile.id)
                                        selectedOpenVpnId = profile.id
                                        selected = ServerConfig(profile.id, profile.name, "🔐", "OpenVPN profile", profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = TunnelProtocol.OPENVPN
                                        settingsEngineKey = "OPENVPN"
                                        enginePrefs.edit().putString("settings_engine_key", "OPENVPN").apply()
                                    },
                                    onDeleteWg = { profile ->
                                        if (connected && selected?.id == profile.id) toggleConnection()
                                        activity?.deleteProfile(profile.id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        if (selected?.id == profile.id) {
                                            selected = null
                                            importedConfig = ""
                                            activity?.setActiveProfile("")
                                        }
                                    },
                                    onDeleteOpenVpn = { profile ->
                                        if (connected && selectedOpenVpnId == profile.id) toggleConnection()
                                        activity?.deleteOpenVpnProfile(profile.id)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        if (selectedOpenVpnId == profile.id) {
                                            selectedOpenVpnId = null
                                            activity?.setActiveOpenVpnProfile(null)
                                            selected = null
                                            importedConfig = ""
                                        }
                                    },
                                    onPingAllServers = {
                                        if (settingsEngineKey == "OPENVPN") {
                                            activity?.pingAllOpenVpnProfiles(openVpnProfiles) { result ->
                                                result.onSuccess { openVpnPingResults = it }
                                            }
                                        } else {
                                            val engineProfiles = if (settingsEngineKey == "AMNEZIAWG")
                                                profiles.filter { it.protocolOverride == "AMNEZIAWG" }
                                            else profiles.filter { it.protocolOverride != "AMNEZIAWG" }
                                            activity?.pingAllProfiles(engineProfiles) { result ->
                                                result.onSuccess { profiles = activity?.loadProfiles().orEmpty() }
                                            }
                                        }
                                    },
                                    serverPickerContent = {
                                        if (settingsEngineKey == "V2RAY") {
                                            V2RayServersPanel(
                                                language,
                                                clayHomeMode = true,
                                                onDataChanged = { clayServerPickerRequest++ },
                                                refreshSubscriptionId = claySubscriptionRefreshId,
                                                onRefreshHandled = { claySubscriptionRefreshId = null },
                                                pingProfileRequestId = clayPingProfileRequestId,
                                                onPingProfileHandled = { clayPingProfileRequestId = null },
                                                pingAllRequest = clayPingAllRequest,
                                                onPingStateChanged = { results, running ->
                                                    clayV2RayPingResults = results
                                                    clayV2RayPingingIds = running
                                                },
                                                onProfileSelected = { profile ->
                                                    selectedV2RayProfile = profile
                                                    if (profile != null) {
                                                        settingsEngineKey = "V2RAY"
                                                        enginePrefs.edit().putString("settings_engine_key", "V2RAY").apply()
                                                    }
                                                }
                                            )
                                        } else {
                                            ImportScreen(
                                                s = s,
                                                engineKey = settingsEngineKey,
                                                onOpenVpnConfig = { config, fileName ->
                                                    val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                                    activity?.saveOpenVpnProfile(id, config, fileName)
                                                    activity?.setActiveOpenVpnProfile(id)
                                                    openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                                    selectedOpenVpnId = id
                                                    selected = ServerConfig(id, fileName ?: "OpenVPN server", "🔐", "OpenVPN profile", config)
                                                    importedConfig = config
                                                    protocolChoice = TunnelProtocol.OPENVPN
                                                    settingsEngineKey = "OPENVPN"
                                                    serverCategory = "openvpn"
                                                    enginePrefs.edit().putString("settings_engine_key", "OPENVPN").apply()
                                                    connectionMessage = if (language == "فارسی") "پروفایل OpenVPN وارد شد." else "OpenVPN profile imported."
                                                },
                                                onConfig = { config, fileName ->
                                                    val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                                    activity?.saveProfile(id, config, fileName)
                                                    val targetProtocol = when (AmneziaConfig.detect(config).family) {
                                                        AmneziaConfig.Family.AMNEZIAWG -> TunnelProtocol.AMNEZIAWG
                                                        AmneziaConfig.Family.WIREGUARD -> TunnelProtocol.WIREGUARD
                                                    }
                                                    activity?.setProfileProtocol(id, targetProtocol)
                                                    activity?.setActiveProfile(id)
                                                    profiles = activity?.loadProfiles().orEmpty()
                                                    val profile = profiles.firstOrNull { it.id == id }
                                                    selected = profile?.let { ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config) }
                                                    importedConfig = config
                                                    protocolChoice = targetProtocol
                                                    settingsEngineKey = targetProtocol.name
                                                    serverCategory = "wireguard"
                                                    enginePrefs.edit().putString("settings_engine_key", targetProtocol.name).apply()
                                                    connectionMessage = if (targetProtocol == TunnelProtocol.AMNEZIAWG) {
                                                        if (language == "فارسی") "کانفیگ AmneziaWG شناسایی و وارد شد." else "AmneziaWG configuration detected and imported."
                                                    } else s.importSuccess
                                                }
                                            )
                                        }
                                    }
                                )

                                Tab.SERVERS -> ServersScreen(
                                    openOnSelectedEngine = openServersOnEngine,
                                    s = s,
                                    language = language,
                                    engineKey = settingsEngineKey,
                                    serverCategory = serverCategory,
                                    onV2RayProfileSelected = { profile ->
                                        selectedV2RayProfile = profile
                                        if (profile != null) {
                                            settingsEngineKey = "V2RAY"
                                            serverCategory = "v2ray"
                                            enginePrefs.edit().putString("settings_engine_key", "V2RAY").apply()
                                        }
                                    },
                                    onServerCategoryChange = { key ->
                                        serverCategory = key
                                        val nextEngine = when (key) {
                                            "xray", "v2ray" -> "V2RAY"
                                            "openvpn" -> "OPENVPN"
                                            else -> if (settingsEngineKey == "V2RAY" || settingsEngineKey == "OPENVPN") "WIREGUARD" else settingsEngineKey
                                        }
                                        settingsEngineKey = nextEngine
                                        if (nextEngine == "OPENVPN") protocolChoice = TunnelProtocol.OPENVPN
                                        else if (nextEngine != "V2RAY") protocolChoice = runCatching { TunnelProtocol.valueOf(nextEngine) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                        enginePrefs.edit().putString("settings_engine_key", nextEngine).apply()
                                    },
                                    onImportConfig = { config, fileName ->
                                        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                        activity?.saveProfile(id, config, fileName)
                                        val targetProtocol = when (AmneziaConfig.detect(config).family) { AmneziaConfig.Family.AMNEZIAWG -> TunnelProtocol.AMNEZIAWG; AmneziaConfig.Family.WIREGUARD -> TunnelProtocol.WIREGUARD }
                                        activity?.setProfileProtocol(id, targetProtocol)
                                        activity?.setActiveProfile(id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        val profile = profiles.firstOrNull { it.id == id }
                                        selected = profile?.let { ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config) }
                                        importedConfig = config
                                        protocolChoice = targetProtocol
                                        settingsEngineKey = targetProtocol.name
                                        serverCategory = "wireguard"
                                        enginePrefs.edit().putString("settings_engine_key", targetProtocol.name).apply()
                                        connectionMessage = s.importSuccess
                                    },
                                    profiles = profiles,
                                    selectedId = selected?.id,
                                    connected = connected,
                                    diagnostics = diagnostics,
                                    diagnosticsRunning = diagnosticsRunning,
                                    diagnosticsMessage = diagnosticsMessage,
                                    comparisonReport = comparisonReport,
                                    comparisonRunning = comparisonRunning,
                                    comparisonMessage = comparisonMessage,
                                    pingRunning = pingRunning,
                                    pingMessage = pingMessage,
                                    onRunPingAll = {
                                        if (!pingRunning) {
                                            pingRunning = true
                                            pingMessage = s.pingingAll
                                            activity?.pingAllProfiles(profiles) { result ->
                                                pingRunning = false
                                                result.onSuccess { values ->
                                                    profiles = activity?.loadProfiles().orEmpty()
                                                    val reachable = values.values.count { it != null }
                                                    pingMessage = s.pingDone(reachable, values.size)
                                                }.onFailure { pingMessage = it.message ?: s.pingFailed }
                                            } ?: run { pingRunning = false; pingMessage = s.pingFailed }
                                        }
                                    },
                                    onRunDiagnostics = {
                                        if (!connected) diagnosticsMessage = s.connectFirst
                                        else if (!diagnosticsRunning) {
                                            diagnosticsRunning = true
                                            diagnosticsMessage = s.testing
                                            activity?.runTunnelDiagnostics { result ->
                                                diagnosticsRunning = false
                                                result.onSuccess {
                                                    diagnostics = it
                                                    diagnosticsMessage = s.testCompleted
                                                }.onFailure {
                                                    diagnosticsMessage = it.message ?: s.testFailed
                                                }
                                            } ?: run {
                                                diagnosticsRunning = false
                                                diagnosticsMessage = s.testFailed
                                            }
                                        }
                                    },
                                    onRunComparison = {
                                        if (!connected) comparisonMessage = s.connectFirst
                                        else if (profiles.size < 2) comparisonMessage = s.needTwoProfiles
                                        else if (!comparisonRunning) {
                                            comparisonRunning = true
                                            comparisonMessage = s.comparisonProgress
                                            activity?.runProfileComparison(profiles, importedConfig) { result ->
                                                comparisonRunning = false
                                                result.onSuccess { report ->
                                                    comparisonReport = report
                                                    connected = report.restoredOriginalTunnel
                                                    profiles = activity?.loadProfiles().orEmpty()
                                                    comparisonMessage = if (report.restoredOriginalTunnel)
                                                        s.comparisonRestored
                                                    else
                                                        "${s.comparisonRestoreFail}: ${report.restoreError ?: "—"}"
                                                }.onFailure {
                                                    comparisonMessage = it.message ?: s.comparisonFailed
                                                }
                                            } ?: run {
                                                comparisonRunning = false
                                                comparisonMessage = s.comparisonFailed
                                            }
                                        }
                                    },
                                    onApplyRecommendation = { id ->
                                        profiles.firstOrNull { it.id == id }?.let { profile ->
                                            activity?.setActiveProfile(profile.id)
                                            selected = ServerConfig(profile.id, profile.name, "🔒", profile.endpoint, profile.config)
                                            importedConfig = profile.config
                                            protocolChoice = runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                            settingsEngineKey = protocolChoice.name
                                            serverCategory = "wireguard"
                                            enginePrefs.edit().putString("settings_engine_key", protocolChoice.name).apply()
                                        }
                                    },
                                    onSelect = { profile ->
                                        activity?.setActiveProfile(profile.id)
                                        selected = ServerConfig(profile.id, profile.name, "🔒", profile.endpoint, profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                        settingsEngineKey = protocolChoice.name
                                        serverCategory = "wireguard"
                                        enginePrefs.edit().putString("settings_engine_key", protocolChoice.name).apply()
                                    },
                                    onDelete = { id ->
                                        activity?.deleteProfile(id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        if (selected?.id == id) { selected = null; importedConfig = "" }
                                    },
                                    openVpnProfiles = openVpnProfiles,
                                    openVpnPingRunning = openVpnPingRunning,
                                    openVpnPingMessage = openVpnPingMessage,
                                    openVpnPingResults = openVpnPingResults,
                                    onRunOpenVpnPingAll = {
                                        if (!openVpnPingRunning && openVpnProfiles.isNotEmpty()) {
                                            openVpnPingRunning = true
                                            openVpnPingMessage = if (language == "فارسی") "در حال بررسی همه پروفایل‌های OpenVPN…" else "Checking all OpenVPN profiles…"
                                            activity?.pingAllOpenVpnProfiles(openVpnProfiles) { result ->
                                                openVpnPingRunning = false
                                                result.onSuccess { values ->
                                                    openVpnPingResults = values
                                                    val reachable = values.values.count { it != null }
                                                    openVpnPingMessage = if (language == "فارسی") "بررسی تمام شد: $reachable از ${values.size} سرور پاسخ‌پذیر بودند." else "Check complete: $reachable of ${values.size} servers responded."
                                                }.onFailure { openVpnPingMessage = it.message ?: (if (language == "فارسی") "بررسی ناموفق بود" else "Check failed") }
                                            } ?: run { openVpnPingRunning = false; openVpnPingMessage = if (language == "فارسی") "بررسی اجرا نشد" else "Check could not start" }
                                        }
                                    },
                                    selectedOpenVpnId = selectedOpenVpnId,
                                    onSelectOpenVpn = { profile ->
                                        activity?.setActiveOpenVpnProfile(profile.id)
                                        selectedOpenVpnId = profile.id
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        selected = ServerConfig(profile.id, profile.name, "🔐", "OpenVPN profile", profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = TunnelProtocol.OPENVPN
                                        settingsEngineKey = "OPENVPN"
                                        serverCategory = "openvpn"
                                        enginePrefs.edit().putString("settings_engine_key", "OPENVPN").apply()
                                        connectionMessage = if (language == "فارسی") "پروفایل OpenVPN انتخاب شد." else "OpenVPN profile selected."
                                    },
                                    onDeleteOpenVpn = { id ->
                                        activity?.deleteOpenVpnProfile(id)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        if (selectedOpenVpnId == id) {
                                            selectedOpenVpnId = null
                                            activity?.setActiveOpenVpnProfile(null)
                                            selected = null
                                            importedConfig = ""
                                            protocolChoice = TunnelProtocol.WIREGUARD
                                            settingsEngineKey = "WIREGUARD"
                                        }
                                    },
                                    onImportOpenVpn = { tab = Tab.IMPORT },
                                    onImportWireGuard = { tab = Tab.IMPORT }
                                )

                                Tab.IMPORT -> ImportScreen(
                                    s = s,
                                    engineKey = settingsEngineKey,
                                    onOpenVpnConfig = { config, fileName ->
                                        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                        activity?.saveOpenVpnProfile(id, config, fileName)
                                        activity?.setActiveOpenVpnProfile(id)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        selectedOpenVpnId = id
                                        selected = ServerConfig(id, fileName ?: "OpenVPN server", "🔐", "OpenVPN profile", config)
                                        importedConfig = config
                                        protocolChoice = TunnelProtocol.OPENVPN
                                        settingsEngineKey = "OPENVPN"
                                        serverCategory = "openvpn"
                                        enginePrefs.edit().putString("settings_engine_key", "OPENVPN").apply()
                                        connectionMessage = if (language == "فارسی") "پروفایل OpenVPN وارد شد." else "OpenVPN profile imported."
                                        tab = if (clayMode) Tab.HOME else Tab.SERVERS
                                    },
                                    onConfig = { config, fileName ->
                                        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                        activity?.saveProfile(id, config, fileName)
                                        val targetProtocol = when (AmneziaConfig.detect(config).family) { AmneziaConfig.Family.AMNEZIAWG -> TunnelProtocol.AMNEZIAWG; AmneziaConfig.Family.WIREGUARD -> TunnelProtocol.WIREGUARD }
                                        activity?.setProfileProtocol(id, targetProtocol)
                                        activity?.setActiveProfile(id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        val profile = profiles.firstOrNull { it.id == id }
                                        selected = profile?.let {
                                            ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config)
                                        }
                                        importedConfig = config
                                        protocolChoice = targetProtocol
                                        settingsEngineKey = targetProtocol.name
                                        serverCategory = "wireguard"
                                        enginePrefs.edit().putString("settings_engine_key", targetProtocol.name).apply()
                                        connectionMessage = s.importSuccess
                                        tab = if (clayMode) Tab.HOME else Tab.SERVERS
                                    }
                                )

                                Tab.SETTINGS -> SettingsScreen(
                                    s = s,
                                    language = language,
                                    onLanguage = { language = it },
                                    themeId = themeId,
                                    customPrimaryHex = customPrimaryHex,
                                    customSecondaryHex = customSecondaryHex,
                                    onCustomPrimary = { hex -> customPrimaryHex = hex; themeId = "custom"; themePrefs.edit().putString("custom_primary", hex).putString("theme_id", "custom").apply() },
                                    onCustomSecondary = { hex -> customSecondaryHex = hex; themeId = "custom"; themePrefs.edit().putString("custom_secondary", hex).putString("theme_id", "custom").apply() },
                                    onTheme = { id ->
                                        themeId = id
                                        themePrefs.edit().putString("theme_id", id).apply()
                                    },
                                    glassStyle = glassStyle,
                                    onGlassStyle = { style ->
                                        glassStyle = style
                                        themePrefs.edit()
                                            .putString("glass_style", if (style == GlassStyle.GLASSY) "glassy" else "matte")
                                            .apply()
                                    },
                                    glassIntensity = glassIntensity,
                                    onGlassIntensity = { value ->
                                        glassIntensity = value.coerceIn(0f, 1f)
                                        themePrefs.edit().putInt("glass_intensity", (glassIntensity * 100).toInt()).apply()
                                    },
                                    designMode = designMode,
                                    onSwitchDesign = { },
                                    visualTheme = visualTheme,
                                    onVisualTheme = { value -> changeVisualTheme(value) },
                                    darkGlassMotionLevel = darkGlassMotionLevel,
                                    onDarkGlassMotionLevel = { value -> darkGlassMotionLevel = value.coerceIn(0f, 1f); themePrefs.edit().putInt("dark_glass_motion", (darkGlassMotionLevel * 100).toInt()).apply() },
                                    darkGlassGloss = darkGlassGloss,
                                    onDarkGlassGloss = { value -> darkGlassGloss = value.coerceIn(0f, 1f); themePrefs.edit().putInt("dark_glass_gloss", (darkGlassGloss * 100).toInt()).apply() },
                                    darkGlassBrightness = darkGlassBrightness,
                                    onDarkGlassBrightness = { value -> darkGlassBrightness = value.coerceIn(0.65f, 1.35f); themePrefs.edit().putInt("dark_glass_brightness", (darkGlassBrightness * 100).toInt()).apply() },
                                    protocolChoice = protocolChoice,
                                    settingsEngineKey = settingsEngineKey,
                                    onSettingsEngineChange = { key ->
                                        settingsEngineKey = key
                                        serverCategory = when (key) { "V2RAY" -> "xray"; "OPENVPN" -> "openvpn"; else -> "wireguard" }
                                        enginePrefs.edit().putString("settings_engine_key", key).apply()
                                        if (key != "V2RAY") {
                                            val choice = runCatching { TunnelProtocol.valueOf(key) }.getOrDefault(TunnelProtocol.WIREGUARD)
                                            protocolChoice = choice
                                            if (choice != TunnelProtocol.OPENVPN) selected?.id?.let { id -> activity?.setProfileProtocol(id, choice) }
                                            profiles = activity?.loadProfiles().orEmpty()
                                        }
                                    },
                                    onProtocolChange = {
                                        protocolChoice = it
                                        settingsEngineKey = it.name
                                        serverCategory = if (it == TunnelProtocol.OPENVPN) "openvpn" else "wireguard"
                                        enginePrefs.edit().putString("settings_engine_key", it.name).apply()
                                        if (it != TunnelProtocol.OPENVPN) selected?.id?.let { id -> activity?.setProfileProtocol(id, it) }
                                        profiles = activity?.loadProfiles().orEmpty()
                                    },
                                    enginePrefs = enginePrefs,
                                    installedApps = installedApps
                                )
                            }
                            }
                            Spacer(Modifier.height(if (LocalClay.current) 152.dp else if (LocalDarkGlass.current) 28.dp else 104.dp))
                        }
                    }
                }
            }
        }
        if (!LocalDarkGlass.current) {
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                MinimalNavigation(s = s, tab = tab, connected = connected, onTab = { if (it != tab) { if (it == Tab.SERVERS) openServersOnEngine = false; tab = it } }, onConnect = toggleConnection)
            }
        } else {
            Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 10.dp, start = 24.dp)) {
                val boostGlassState = LocalLiquidGlassState.current
                val boostGlassId = remember { Any() }
                Surface(
                    color = Color(0x553A5D83),
                    shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .20f)),
                    modifier = if (boostGlassState != null) Modifier.liquidGlass(boostGlassState, boostGlassId, radius = 50.dp) else Modifier
                ) {
                    Text("⚡ Boost Now", modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp), color = SoftWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 22.dp)) {
                var menuExpanded by remember { mutableStateOf(false) }
                val menuGlassState = LocalLiquidGlassState.current
                val menuGlassId = remember { Any() }
                Box(
                    Modifier.size(44.dp).then(
                        if (menuGlassState != null) Modifier.liquidGlass(menuGlassState, menuGlassId, radius = 16.dp) else Modifier
                    )
                ) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.Menu, contentDescription = if (language == "فارسی") "منو" else "Menu", tint = SoftWhite)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier
                            .shadow(
                                if (LocalDarkGlass.current) 22.dp else 14.dp,
                                RoundedCornerShape(18.dp),
                                clip = false,
                                ambientColor = LocalPalette.current.accent.copy(alpha = 0.16f),
                                spotColor = Color.Black.copy(alpha = 0.42f)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (LocalDarkGlass.current) 0.17f else 0.10f),
                                        Color(0xD9142A42).copy(alpha = 0.88f),
                                        LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.15f else 0.07f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (LocalDarkGlass.current) 0.48f else 0.30f),
                                        LocalPalette.current.accent.copy(alpha = 0.24f),
                                        Color.White.copy(alpha = 0.14f)
                                    )
                                ),
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        DropdownMenuItem(text = { Text(if (language == "فارسی") "خانه" else "Home") }, onClick = { tab = Tab.HOME; menuExpanded = false })
                        DropdownMenuItem(text = { Text(if (language == "فارسی") "سرورها" else "Servers") }, onClick = { openServersOnEngine = false; tab = Tab.SERVERS; menuExpanded = false })
                        DropdownMenuItem(text = { Text(if (language == "فارسی") "تنظیمات" else "Settings") }, onClick = { tab = Tab.SETTINGS; menuExpanded = false })
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = splashVisible,
            exit = fadeOut(animationSpec = tween(450, easing = FastOutSlowInEasing))
        ) {
            SplashScreen(title = s.appTitle, tagline = s.tagline, isRtl = isRtl)
        }
        if (showOpenVpnCredentials) {
            AlertDialog(
                onDismissRequest = { showOpenVpnCredentials = false },
                modifier = if (LocalClay.current) Modifier else Modifier
                .shadow(
                    if (LocalDarkGlass.current) 26.dp else 16.dp,
                    RoundedCornerShape(24.dp),
                    clip = false,
                    ambientColor = LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.22f else 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.48f)
                )
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (LocalDarkGlass.current) 0.17f else 0.11f),
                            Color(0xD9142A42).copy(alpha = if (LocalDarkGlass.current) 0.90f else 0.78f),
                            LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.15f else 0.08f)
                        )
                    ),
                    RoundedCornerShape(24.dp)
                )
                .border(
                    1.15.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (LocalDarkGlass.current) 0.52f else 0.34f),
                            LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.32f else 0.18f),
                            Color.White.copy(alpha = if (LocalDarkGlass.current) 0.20f else 0.12f)
                        )
                    ),
                    RoundedCornerShape(24.dp)
                ),
                shape = if (LocalClay.current) AlertDialogDefaults.shape else RoundedCornerShape(24.dp),
                tonalElevation = if (LocalClay.current) 6.dp else 0.dp,
                containerColor = if (LocalClay.current) themed(BackgroundMid) else Color.Transparent,
                titleContentColor = SoftWhite,
                textContentColor = SoftWhite,
                title = { Text(if (language == "فارسی") "اطلاعات ورود OpenVPN" else "OpenVPN credentials") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = openVpnUsername, onValueChange = { openVpnUsername = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (language == "فارسی") "نام کاربری" else "Username") })
                        OutlinedTextField(value = openVpnPassword, onValueChange = { openVpnPassword = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (language == "فارسی") "رمز عبور" else "Password") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (openVpnUsername.isBlank() || openVpnPassword.isBlank()) {
                            connectionMessage = if (language == "فارسی") "نام کاربری و رمز عبور را وارد کن." else "Enter your username and password."
                        } else {
                            showOpenVpnCredentials = false
                            connectOpenVpnNow(openVpnUsername, openVpnPassword)
                        }
                    }) { Text(if (language == "فارسی") "اتصال" else "Connect", color = clayReadableAccent(LocalPalette.current.accent)) }
                },
                dismissButton = { TextButton(onClick = { showOpenVpnCredentials = false }) { Text(s.cancel, color = clayAwareMuted()) } }
            )
        }
    }
    }
}
}

// ─── Splash / loading screen ───────────────────────────────────────────────
private const val SPLASH_DURATION_MS = 1800L

@Composable
private fun SplashScreen(title: String, tagline: String, isRtl: Boolean) {
    val accent = LocalPalette.current.accent
    val accentBright = LocalPalette.current.accentBright

    // One-shot entrance
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val logoAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "splash-logo-alpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 140f),
        label = "splash-logo-scale"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(600, delayMillis = 260, easing = FastOutSlowInEasing),
        label = "splash-text-alpha"
    )

    // Looping motion: soft breathing glow + sliding loading bar
    val loop = rememberInfiniteTransition(label = "splash-loop")
    val breathe by loop.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splash-breathe"
    )
    val sweep by loop.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing)),
        label = "splash-sweep"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(backgroundBrush(LocalGlassStyle.current, accent))
            // swallow touches so nothing underneath can be tapped while loading
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center
    ) {
        // Ambient glow behind the logo
        Box(
            Modifier
                .size(340.dp)
                .graphicsLayer { scaleX = breathe; scaleY = breathe; alpha = logoAlpha }
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.ic_hptunnel_mark),
                contentDescription = null,
                modifier = Modifier
                    .size(210.dp)
                    .graphicsLayer {
                        val sc = logoScale * breathe
                        scaleX = sc; scaleY = sc; alpha = logoAlpha
                    }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                title,
                color = clayAwareText(SoftWhite),
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (isRtl) 0.sp else 3.sp,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tagline,
                color = clayAwareMuted(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (isRtl) 0.sp else 1.4.sp,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
            Spacer(Modifier.height(38.dp))
            Canvas(
                Modifier
                    .width(124.dp)
                    .height(4.dp)
                    .graphicsLayer { alpha = textAlpha }
            ) {
                val radius = CornerRadius(size.height / 2f)
                drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = radius)
                val barWidth = size.width * 0.38f
                val x = (size.width + barWidth) * sweep - barWidth
                clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                    drawRoundRect(
                        color = accentBright,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = radius
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidWorldGlobe(modifier: Modifier = Modifier, motion: Float = 0f) {
    val transition = rememberInfiniteTransition(label = "liquid-world-globe")
    // Rotate the map inside a fixed spherical viewport. The sphere itself never
    // turns edge-on, so it remains a convincing circle throughout the animation.
    val longitude by transition.animateFloat(
        initialValue = -180f, targetValue = 180f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "globe-longitude"
    )
    val orbit by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14500, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "globe-network-orbit"
    )
    val pulse by transition.animateFloat(
        initialValue = .72f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "globe-pulse"
    )
    Canvas(modifier) {
        val cx = size.width * .5f
        val cy = size.height * .49f
        val r = size.minDimension * .365f
        val phase = (longitude + motion) * (Math.PI.toFloat() / 180f)
        val globe = Path().apply { addOval(androidx.compose.ui.geometry.Rect(cx-r, cy-r, cx+r, cy+r)) }

        // Deep ocean, luminous rim, volumetric glow and a subtle lens flare.
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFB7F5FF).copy(alpha = .13f * pulse),
                .28f to Color(0xFF36BDF2).copy(alpha = .10f * pulse),
                1f to Color.Transparent,
                center = Offset(cx-r*.55f, cy-r*.62f), radius = r*1.95f
            ), r*1.95f, Offset(cx-r*.55f, cy-r*.62f)
        )
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF67DFFF).copy(alpha = .34f * pulse), Color(0xFF087ACB).copy(alpha = .16f), Color.Transparent),
                center = Offset(cx, cy), radius = r * 1.48f
            ), r * 1.48f, Offset(cx, cy)
        )
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFF164E83), .38f to Color(0xFF0A2E59),
                .76f to Color(0xFF04172F), 1f to Color(0xFF010916),
                center = Offset(cx-r*.34f, cy-r*.43f), radius = r*1.72f
            ), r, Offset(cx, cy)
        )
        clipPath(globe) {
            // Subtle blue ocean illumination from the upper-left.
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFF73E9FF).copy(alpha = .30f), Color(0xFF1A83C5).copy(alpha = .10f), Color.Transparent),
                    center = Offset(cx-r*.42f, cy-r*.48f), radius = r*1.22f
                ), r, Offset(cx, cy)
            )

            // Latitude curves.
            for (lat in listOf(-60f, -30f, 0f, 30f, 60f)) {
                val y = cy - r * kotlin.math.sin(Math.toRadians(lat.toDouble())).toFloat()
                val rx = r * kotlin.math.cos(Math.toRadians(lat.toDouble())).toFloat()
                drawOval(
                    Color(0xFF7BDFFF).copy(alpha = if (lat == 0f) .19f else .105f),
                    topLeft = Offset(cx-rx, y-r*.12f),
                    size = Size(rx*2f, r*.24f),
                    style = Stroke(if (lat == 0f) 1.0.dp.toPx() else .65.dp.toPx())
                )
            }

            // Recognisable simplified continent silhouettes, projected onto the
            // front hemisphere and shifted to simulate the globe's surface rotation.
            val continents = listOf(
                listOf(-168f to 62f, -140f to 70f, -116f to 58f, -104f to 48f, -122f to  30f, -132f to 32f, -117f to 22f, -97f to 18f, -82f to 8f, -78f to 25f, -96f to 34f, -110f to 48f, -130f to 53f),
                listOf(-82f to 12f, -70f to 8f, -50f to -4f, -48f to -18f, -60f to -35f, -70f to -55f, -78f to -30f, -80f to -8f),
                listOf(-12f to 72f, 20f to 70f, 42f to 58f, 35f to 42f, 50f to 30f, 34f to 10f, 20f to -5f, 8f to -35f, -5f to -25f, -17f to 2f, -5f to 28f, -18f to 42f, -8f to 55f),
                listOf(35f to 72f, 75f to 78f, 112f to 65f, 145f to 58f, 155f to 42f, 132f to 32f, 120f to 18f, 105f to 8f, 88f to 22f, 72f to 8f, 55f to 25f, 42f to 38f),
                listOf(112f to -10f, 136f to -12f, 153f to -25f, 145f to -40f, 126f to -44f, 113f to -28f),
                listOf(-48f to 82f, -22f to 78f, -28f to 60f, -45f to 58f, -58f to 70f)
            )
            for (polygon in continents) {
                val points = polygon.mapNotNull { (lon, lat) ->
                    val a = Math.toRadians((lon + longitude + motion).toDouble())
                    val b = Math.toRadians(lat.toDouble())
                    val depth = kotlin.math.cos(b) * kotlin.math.cos(a)
                    if (depth < -.10) null else Offset(
                        cx + r * kotlin.math.cos(b).toFloat() * kotlin.math.sin(a).toFloat(),
                        cy - r * kotlin.math.sin(b).toFloat()
                    )
                }
                if (points.size >= 3) {
                    val land = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                        close()
                    }
                    drawPath(land, Color(0xFF36B9E8).copy(alpha = .34f))
                    drawPath(land, Color(0xFF9CEEFF).copy(alpha = .36f), style = Stroke(.7.dp.toPx()))
                }
            }

            // Moving meridians make the surface visibly rotate without distorting
            // the silhouette of the sphere.
            for (offset in listOf(-120f, -60f, 0f, 60f, 120f)) {
                val angle = Math.toRadians((offset + longitude + motion).toDouble())
                val width = r * kotlin.math.abs(kotlin.math.sin(angle)).toFloat()
                val p = Path().apply {
                    moveTo(cx, cy-r)
                    cubicTo(cx+width, cy-r*.55f, cx+width, cy+r*.55f, cx, cy+r)
                    cubicTo(cx-width, cy+r*.55f, cx-width, cy-r*.55f, cx, cy-r)
                }
                drawPath(p, Color(0xFF8BE7FF).copy(alpha = .10f + .07f*pulse), style = Stroke(.65.dp.toPx()))
            }

            // Specular reflection and a darker terminator on the right edge.
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = .30f*pulse), Color(0xFF8BE8FF).copy(alpha = .12f), Color.Transparent),
                    center = Offset(cx-r*.42f, cy-r*.52f), radius = r*.82f
                ), r*.82f, Offset(cx-r*.42f, cy-r*.52f)
            )
            drawOval(
                Brush.linearGradient(listOf(Color.White.copy(alpha = .18f), Color.Transparent, Color(0xFF67DFFF).copy(alpha = .10f))),
                Offset(cx-r*.78f, cy-r*.88f), Size(r*1.12f, r*.28f)
            )
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Transparent, .55f to Color.Transparent,
                    1f to Color(0xFF010817).copy(alpha = .58f)
                )
            )
        }

        // Fine atmospheric rim with several orbital planes, like the reference artwork.
        drawCircle(Color(0xFF9DEBFF).copy(alpha = .64f + .18f*pulse), r, Offset(cx,cy), style = Stroke(1.15.dp.toPx()))
        drawOval(Color(0xFF67DFFF).copy(alpha = .28f), Offset(cx-r*1.20f, cy-r*.34f), Size(r*2.40f, r*.68f), style = Stroke(.9.dp.toPx()))
        drawOval(Color(0xFFB5F3FF).copy(alpha = .20f), Offset(cx-r*1.12f, cy-r*.70f), Size(r*2.24f, r*1.40f), style = Stroke(.8.dp.toPx()))
        drawOval(Color(0xFF55CFFF).copy(alpha = .18f), Offset(cx-r*.82f, cy-r*.98f), Size(r*1.64f, r*1.96f), style = Stroke(.8.dp.toPx()))
        drawOval(Color(0xFFB5F3FF).copy(alpha = .14f), Offset(cx-r*1.28f, cy-r*.18f), Size(r*2.56f, r*.36f), style = Stroke(.65.dp.toPx()))
        val orbitAngle = Math.toRadians((orbit + motion).toDouble())
        // Long, fine network arcs crossing in front of and behind the planet.
        val networkArc = Path().apply {
            moveTo(cx-r*1.22f, cy+r*.10f)
            cubicTo(cx-r*.46f, cy-r*1.48f, cx+r*.52f, cy-r*1.42f, cx+r*1.18f, cy-r*.02f)
            moveTo(cx-r*1.08f, cy-r*.38f)
            cubicTo(cx-r*.22f, cy+r*1.28f, cx+r*.56f, cy+r*1.26f, cx+r*1.16f, cy+r*.34f)
            moveTo(cx-r*.88f, cy+r*.72f)
            cubicTo(cx-r*.18f, cy-r*.88f, cx+r*.42f, cy-r*.96f, cx+r*.94f, cy-r*.58f)
        }
        drawPath(networkArc, Color(0xFFB5F3FF).copy(alpha = .34f), style = Stroke(.75.dp.toPx()))
        val orbitNodes = listOf(
            Offset(cx-r*1.18f, cy+r*.08f), Offset(cx-r*.76f, cy-r*.82f),
            Offset(cx+r*.35f, cy-r*1.08f), Offset(cx+r*1.16f, cy-r*.02f),
            Offset(cx+r*.72f, cy+r*.76f), Offset(cx-r*.18f, cy+r*1.12f)
        )
        orbitNodes.forEachIndexed { index, point ->
            val shimmer = .55f + .35f * pulse
            drawCircle(Color(0xFFDDFBFF).copy(alpha = shimmer), (1.7f + (index % 2) * .5f).dp.toPx(), point)
            drawCircle(Color(0xFF6DDFFF).copy(alpha = .25f), 5.dp.toPx(), point, style = Stroke(.8.dp.toPx()))
        }
        for (i in 0..6) {
            val a = orbitAngle + i * (Math.PI * 2.0 / 7.0)
            val x = cx + kotlin.math.cos(a).toFloat() * r * 1.20f
            val y = cy + kotlin.math.sin(a).toFloat() * r * .34f
            drawLine(Color(0xFF8BE8FF).copy(alpha = .18f), Offset(cx,cy), Offset(x,y), .6.dp.toPx())
            drawCircle(Color(0xFFD8FAFF).copy(alpha = .68f + .28f*pulse), (1.5f + .45f*pulse).dp.toPx(), Offset(x,y))
            drawCircle(Color(0xFF6DDFFF).copy(alpha = .16f), 5.dp.toPx(), Offset(x,y), style = Stroke(.8.dp.toPx()))
        }
    }
}

@Composable
private fun DarkGlassTrafficCard(label: String, value: Double, tint: Color, downloadSide: Boolean) {
    val motion = rememberInfiniteTransition(label = "dark-glass-traffic-card")
    val phase by motion.animateFloat(
        initialValue = 0f, targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "traffic-wave-phase"
    )
    val level = (kotlin.math.ln(1.0 + value.coerceAtLeast(0.0)) / 5.0).toFloat().coerceIn(.12f, .82f)
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (downloadSide) "↓" else "↑", color = tint, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(7.dp))
                Text(label, color = Color(0xFF9BBBD5), fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(6.dp).clip(CircleShape).background(tint.copy(alpha = .8f)))
            }
            Text(String.format(java.util.Locale.US, "%.2f Mbps", value), color = SoftWhite,
                fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Canvas(Modifier.fillMaxWidth().height(35.dp)) {
                val mid = size.height * .58f
                val amplitude = size.height * (.10f + level * .31f)
                val path = Path()
                val points = 42
                for (i in 0..points) {
                    val x = size.width * i / points
                    val normalized = i.toFloat() / points
                    val wave = kotlin.math.sin(normalized * 11.5f + phase).toFloat()
                    val secondary = kotlin.math.sin(normalized * 23f - phase * .62f).toFloat() * .24f
                    val y = mid - (wave + secondary) * amplitude
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                val fill = Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(tint.copy(alpha = .25f), tint.copy(alpha = .015f))))
                drawPath(path, tint.copy(alpha = .82f), style = Stroke(width = 1.6.dp.toPx()))
                drawLine(tint.copy(alpha = .13f), Offset(0f, mid), Offset(size.width, mid), .6.dp.toPx())
            }
        }
    }
}

// ─── Home ──────────────────────────────────────────────────────────────────
@Composable
private fun HomeScreen(
    s: Strings,
    connected: Boolean,
    connectedSeconds: Long,
    server: ServerConfig?,
    protocol: TunnelProtocol,
    engineKey: String,
    onEngineChange: (String) -> Unit,
    onProtocolChange: (TunnelProtocol) -> Unit,
    onToggle: () -> Unit,
    onChooseServer: () -> Unit,
    onSettings: () -> Unit,
    message: String,
    download: Double,
    upload: Double,
    received: Long,
    sent: Long,
    handshake: String,
    publicIp: String,
    onCheckIp: () -> Unit,
    onSwitchMinimal: () -> Unit,
    language: String = "English",
    profiles: List<StoredProfile> = emptyList(),
    selectedId: String? = null,
    openVpnProfiles: List<OpenVpnProfile> = emptyList(),
    selectedOpenVpnId: String? = null,
    openVpnPings: Map<String, Long?> = emptyMap(),
    onSelectWg: (StoredProfile) -> Unit = {},
    onSelectOpenVpn: (OpenVpnProfile) -> Unit = {},
    onDeleteWg: (StoredProfile) -> Unit = {},
    onDeleteOpenVpn: (OpenVpnProfile) -> Unit = {},
    onPingAllServers: () -> Unit = {},
    serverPickerContent: @Composable () -> Unit = {}
) {
    if (LocalDarkGlass.current) {
        // Keep the compact hero state as the default. The user opens the
        // lower server sheet explicitly, matching the two reference states.
        var serverPickerExpanded by rememberSaveable { mutableStateOf(false) }
        val globeScale by animateFloatAsState(
            targetValue = if (connected) 1.30f else .78f,
            animationSpec = spring(dampingRatio = .72f, stiffness = Spring.StiffnessLow),
            label = "dark-glass-connected-globe-scale"
        )
        val globeStageHeight by animateDpAsState(
            targetValue = if (connected) 390.dp else 286.dp,
            animationSpec = spring(dampingRatio = .82f, stiffness = Spring.StiffnessLow),
            label = "dark-glass-globe-stage-height"
        )
        val haloSize by animateDpAsState(
            targetValue = if (connected) 390.dp else 258.dp,
            animationSpec = spring(dampingRatio = .78f, stiffness = Spring.StiffnessLow),
            label = "dark-glass-globe-halo-size"
        )
        val glowStrength by animateFloatAsState(
            targetValue = if (connected) 1f else .58f,
            animationSpec = tween(900, easing = FastOutSlowInEasing),
            label = "dark-glass-connected-glow"
        )
        val pulse = rememberInfiniteTransition(label = "dark-glass-home-pulse")
        val haloPulse by pulse.animateFloat(
            initialValue = .88f, targetValue = 1.08f,
            animationSpec = infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
            label = "dark-glass-home-halo"
        )
        val connectionBloom by animateFloatAsState(
            targetValue = if (connected) 1f else 0f,
            animationSpec = tween(1100, easing = FastOutSlowInEasing),
            label = "dark-glass-connection-cinematic-bloom"
        )
        val connectButtonScale by animateFloatAsState(
            targetValue = if (connected) 1.06f else 1f,
            animationSpec = spring(dampingRatio = .58f, stiffness = Spring.StiffnessMediumLow),
            label = "dark-glass-connect-button-morph"
        )
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.radialGradient(
                    colors = listOf(Color(0xFF15517B).copy(alpha = .36f), Color(0xFF102B49).copy(alpha = .16f), Color.Transparent),
                    radius = 760f
                ))
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0xFF1F8CCB).copy(alpha = .13f), Color.Transparent)),
                        radius = size.width * .78f, center = Offset(size.width * .5f, size.height * .23f)
                    )
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF061426).copy(alpha = .08f), Color.Transparent, Color(0xFF010916).copy(alpha = .20f))))
                }
                .padding(top = 4.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (connected && serverPickerExpanded) {
                Text(formatDuration(connectedSeconds), color = SoftWhite, fontSize = 27.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Text("CONNECTING TIME", color = Color(0xFF9BBBD5), fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
            } else {
                Text(if (connected) "Secure connection" else "Boost your connection",
                    color = SoftWhite, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = .25.sp)
                Text("SECURE  •  PRIVATE  •  FAST", color = Color(0xFF9BBBD5),
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.7.sp)
            }
            Spacer(Modifier.height(2.dp))
            Box(Modifier.fillMaxWidth().height(globeStageHeight), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(haloSize).graphicsLayer {
                        scaleX = haloPulse * (.92f + .08f * glowStrength)
                        scaleY = haloPulse * (.92f + .08f * glowStrength)
                    }.background(
                        Brush.radialGradient(
                            listOf(Color(0xFF45D9FF).copy(alpha = .32f * glowStrength), Color(0xFF176FC4).copy(alpha = .17f * glowStrength), Color.Transparent)
                        ), CircleShape
                    )
                )
                Box(Modifier.size(haloSize * .96f).background(
                    Brush.radialGradient(listOf(Color(0xFF1D9FEA).copy(alpha = .19f * glowStrength), Color(0xFF0A4D8A).copy(alpha = .07f), Color.Transparent)),
                    CircleShape
                ))
                // Cinematic concentric energy rings expand as the tunnel connects.
                Box(Modifier.size(haloSize * (.72f + .20f * connectionBloom))
                    .graphicsLayer { alpha = .20f + .34f * connectionBloom; rotationZ = -18f }
                    .border((.8f + 1.1f * connectionBloom).dp,
                        Brush.sweepGradient(listOf(Color.Transparent, Color(0xFF8CEBFF), Color(0xFF398DFF), Color.Transparent)),
                        CircleShape))
                Box(Modifier.size(haloSize * (.58f + .16f * connectionBloom))
                    .graphicsLayer { alpha = .12f + .28f * connectionBloom; rotationZ = 22f }
                    .border(1.dp, Color(0xFFB8F4FF).copy(alpha = .62f), CircleShape))
                LiquidWorldGlobe(
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = globeScale; scaleY = globeScale
                        rotationZ = if (connected) 1.2f else 0f
                    }
                )
                // In expanded mode the control floats on the globe. In compact
                // mode it sits below the timer, matching the first reference.
                if (serverPickerExpanded || !connected) {
                    Box(
                        Modifier.align(Alignment.Center).graphicsLayer {
                            scaleX = connectButtonScale; scaleY = connectButtonScale
                            shadowElevation = (10f + 16f * connectionBloom).dp.toPx()
                        }.clip(RoundedCornerShape(50))
                            .background(Brush.verticalGradient(listOf(Color(0xF0357198), Color(0xE8071A32))))
                            .border(1.dp, Color(0xFFC9F5FF).copy(alpha = .78f + .20f * connectionBloom), RoundedCornerShape(50))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle() }
                            .padding(horizontal = 29.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(if (connected) Color(0xFFFF8292) else Color(0xFF69F3D0)))
                            Text(if (connected) "Disconnect" else "Connect",
                                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .35.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            GlassCard(
                Modifier.fillMaxWidth().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null, onClick = { serverPickerExpanded = !serverPickerExpanded }
                )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ACTIVE SERVER", color = Color(0xFF8DAFCB), fontSize = 9.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(if (connected) Color(0xFF58F0C0) else Color(0xFF8194AA)))
                            Text(if (connected) "ACTIVE" else "READY", color = Color(0xFF9DEBFF), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(if (serverPickerExpanded) "⌃" else "⌄", color = Color(0xFF9DEBFF), fontSize = 19.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFF43BFEA).copy(alpha = .38f), Color(0xFF10243E))))
                            .border(1.dp, Color(0xFF9DEBFF).copy(alpha = .62f), CircleShape),
                            contentAlignment = Alignment.Center) { Text(server?.flag ?: "🌐", fontSize = 24.sp) }
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(server?.name ?: "No server selected", color = SoftWhite, fontSize = 16.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(server?.endpoint ?: "Choose a saved server or import a config",
                                color = Color(0xFF9BBBD5), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("›", color = Color(0xFF9DEBFF), fontSize = 27.sp, fontWeight = FontWeight.Light)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF8DEBFF).copy(alpha = .32f), Color.Transparent))))
                    Text("TAP TO BROWSE SAVED SERVERS", color = Color(0xFF83B8D5),
                        fontSize = 8.sp, letterSpacing = 1.0.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (connected && !serverPickerExpanded) {
                Spacer(Modifier.height(15.dp))
                Text(formatDuration(connectedSeconds), color = SoftWhite, fontSize = 32.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Text("CONNECTING TIME", color = Color(0xFF9BBBD5), fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color(0xF0357198), Color(0xE8071A32))))
                        .border(1.dp, Color(0xFFC9F5FF).copy(alpha = .82f), RoundedCornerShape(50))
                        .clickable { onToggle() }
                        .padding(horizontal = 42.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Disconnect", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            AnimatedVisibility(
                visible = serverPickerExpanded,
                enter = fadeIn(tween(160)) + expandVertically(tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(110)) + shrinkVertically(tween(150))
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (engineKey == "WIREGUARD" || engineKey == "AMNEZIAWG" || engineKey == "OPENVPN") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (language == "فارسی") "لیست سرورها" else "SERVER LIST",
                                color = Color(0xFF9DEBFF), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                            Text(if (language == "فارسی") "پینگ همه" else "PING ALL",
                                color = Color(0xFF75DFFF), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onPingAllServers() }.padding(7.dp))
                        }
                        val rows = if (engineKey == "OPENVPN") emptyList() else profiles.filter {
                            if (engineKey == "AMNEZIAWG") it.protocolOverride == "AMNEZIAWG"
                            else it.protocolOverride != "AMNEZIAWG"
                        }
                        if (engineKey == "OPENVPN") {
                            if (openVpnProfiles.isEmpty()) Text(if (language == "فارسی") "هنوز سروری اضافه نشده است." else "No OpenVPN profiles yet.",
                                color = Color(0xFF9BBBD5), fontSize = 12.sp)
                            openVpnProfiles.forEach { profile ->
                                GlassCard(Modifier.fillMaxWidth().clickable { onSelectOpenVpn(profile) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(38.dp).clip(CircleShape)
                                            .background(Brush.radialGradient(listOf(Color(0xFF2D7FAE), Color(0xFF10243E))))
                                            .border(1.dp, Color(0xFF9DEBFF).copy(alpha = .45f), CircleShape),
                                            contentAlignment = Alignment.Center) { Text("🔐", fontSize = 18.sp) }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(profile.name, color = SoftWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("OpenVPN", color = Color(0xFF9BBBD5), fontSize = 10.sp)
                                        }
                                        openVpnPings[profile.id]?.let { Text("$it ms", color = Color(0xFF75DFFF), fontSize = 10.sp) }
                                        if (selectedOpenVpnId == profile.id) Text("✓", color = Color(0xFF69F3D0), fontSize = 18.sp)
                                        Text("×", color = Color(0xFFFF8292), fontSize = 20.sp,
                                            modifier = Modifier.clickable { onDeleteOpenVpn(profile) }.padding(start = 9.dp))
                                    }
                                }
                            }
                        } else {
                            if (rows.isEmpty()) Text(if (language == "فارسی") "هنوز کانفیگی اضافه نشده است." else "No configurations yet.",
                                color = Color(0xFF9BBBD5), fontSize = 12.sp)
                            rows.forEach { profile ->
                                GlassCard(Modifier.fillMaxWidth().clickable { onSelectWg(profile) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(38.dp).clip(CircleShape)
                                            .background(Brush.radialGradient(listOf(Color(0xFF2D7FAE), Color(0xFF10243E))))
                                            .border(1.dp, Color(0xFF9DEBFF).copy(alpha = .45f), CircleShape),
                                            contentAlignment = Alignment.Center) { Text("🌐", fontSize = 18.sp) }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(profile.name, color = SoftWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(profile.endpoint, color = Color(0xFF9BBBD5), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        profile.latencyMs?.let { Text("$it ms", color = Color(0xFF75DFFF), fontSize = 10.sp) }
                                        if (selectedId == profile.id) Text("✓", color = Color(0xFF69F3D0), fontSize = 18.sp)
                                        Text("×", color = Color(0xFFFF8292), fontSize = 20.sp,
                                            modifier = Modifier.clickable { onDeleteWg(profile) }.padding(start = 9.dp))
                                    }
                                }
                            }
                        }
                    }
                    serverPickerContent()
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(Modifier.weight(1f)) { DarkGlassTrafficCard("DOWNLOAD", download, Color(0xFF67DFFF), true) }
                Box(Modifier.weight(1f)) { DarkGlassTrafficCard("UPLOAD", upload, Color(0xFFB28BFF), false) }
            }
        }
        return
    }
    if (LocalMinimalDesign.current) {
        MinimalHomeScreen(
            s = s, connected = connected, server = server, protocol = protocol, engineKey = engineKey, onEngineChange = onEngineChange, onProtocolChange = onProtocolChange, message = message,
            download = download, upload = upload, received = received, sent = sent,
            onToggle = onToggle, onChooseServer = onChooseServer
        )
        return
    }
    val boltFill by animateFloatAsState(        targetValue = if (connected) 1f else 0f,
        animationSpec = tween(durationMillis = 290, easing = FastOutSlowInEasing),
        label = "bolt-fill"
    )
    val fullyFilled = boltFill >= 0.99f
    val pulse by animateFloatAsState(
        targetValue = if (connected && fullyFilled) 1f else 0.92f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "bolt-pulse"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)
    ) {
        // Status label
        val statusText = when {
            !connected -> s.readyToConnect
            fullyFilled -> s.protectedStatus
            else -> s.connecting
        }
        val statusColor by animateColorAsState(
            targetValue = if (connected) LocalPalette.current.accent else Muted,
            animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
            label = "status-color"
        )
        Text(
            statusText,
            color = statusColor,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.6.sp,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(22.dp))

        // Liquid-glass connect core. The layered sphere is enabled only in Dark Glass;
        // the standard theme keeps its original lightning control.
        val darkGlass = LocalDarkGlass.current
        val sphereMotion = rememberInfiniteTransition(label = "dark-glass-connect-sphere")
        val sphereDrift by sphereMotion.animateFloat(
            initialValue = -5f, targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
            label = "sphere-drift"
        )
        val sphereShine by sphereMotion.animateFloat(
            initialValue = -0.75f, targetValue = 0.75f,
            animationSpec = infiniteRepeatable(tween(5600, easing = LinearEasing), repeatMode = RepeatMode.Restart),
            label = "sphere-shine"
        )
        Box(
            Modifier
                .size(if (darkGlass) 224.dp else 220.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle() },
            contentAlignment = Alignment.Center
        ) {
            if (darkGlass) {
                Box(Modifier.size(216.dp).background(
                    Brush.radialGradient(listOf(LocalPalette.current.accent.copy(alpha = if (connected) .34f else .23f), Color(0xFF147FC8).copy(alpha = .10f), Color.Transparent)),
                    CircleShape
                ))
                Box(
                    Modifier.size(178.dp).graphicsLayer { rotationZ = sphereDrift }
                        .shadow(24.dp, CircleShape, ambientColor = LocalPalette.current.accent.copy(alpha = .38f), spotColor = Color.Black.copy(alpha = .7f))
                        .clip(CircleShape)
                        .background(Brush.radialGradient(
                            colors = listOf(Color(0xFFBDEEFF).copy(alpha = .52f), Color(0xFF397EAC).copy(alpha = .34f), Color(0xFF122C4B).copy(alpha = .96f), Color(0xFF071525)),
                            center = androidx.compose.ui.geometry.Offset(54f, 42f), radius = 260f
                        ))
                        .border(1.4.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .86f), LocalPalette.current.accentBright.copy(alpha = .72f), Color.White.copy(alpha = .16f))), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxSize().background(Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = .52f), Color.White.copy(alpha = .12f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(48f + sphereShine * 18f, 30f), radius = 115f
                    )))
                    Box(Modifier.align(Alignment.TopStart).offset(x = 28.dp, y = 18.dp).size(48.dp, 20.dp)
                        .graphicsLayer { rotationZ = -32f }.background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .46f), Color.Transparent)), CircleShape))
                    LiquidWorldGlobe(Modifier.size(154.dp), motion = sphereDrift)
                }
                val sphereAccentBright = LocalPalette.current.accentBright
                Canvas(Modifier.size(202.dp)) {
                    drawCircle(brush = Brush.sweepGradient(listOf(Color.Transparent, sphereAccentBright.copy(alpha = .8f), Color.White.copy(alpha = .7f), Color.Transparent)), style = Stroke(width = 1.4.dp.toPx()), radius = size.minDimension * .48f)
                }
            } else {
                if (connected) {
                    Box(Modifier.size(200.dp).background(
                        Brush.radialGradient(listOf(LocalPalette.current.accent.copy(alpha = .18f), Color.Transparent)), CircleShape
                    ))
                }
                Canvas(Modifier.size(width = 104.dp, height = 144.dp)) {
                    val bolt = Path().apply {
                        moveTo(size.width * .59f, 0f); lineTo(size.width * .13f, size.height * .56f)
                        lineTo(size.width * .43f, size.height * .56f); lineTo(size.width * .31f, size.height)
                        lineTo(size.width * .88f, size.height * .37f); lineTo(size.width * .57f, size.height * .37f); close()
                    }
                    drawPath(bolt, color = Color(0xFF03070D))
                    if (boltFill > 0f) clipPath(bolt) {
                        val fillTop = size.height * (1f - boltFill)
                        drawRect(Brush.verticalGradient(listOf(Color(0xFF8EDBFF), Color(0xFF168BFF), Color(0xFF0756C9)), startY = fillTop, endY = size.height),
                            topLeft = androidx.compose.ui.geometry.Offset(0f, fillTop), size = androidx.compose.ui.geometry.Size(size.width, size.height * boltFill))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            when {
                !connected -> s.connect
                fullyFilled -> s.connected
                else -> s.connectingShort
            },
            color = clayAwareText(SoftWhite),
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            if (connected) s.tapToDisconnect else s.tapToConnect,
            color = clayAwareMuted(),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            color = if (connected) LocalPalette.current.accent else Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(26.dp))

        // Active config card
        GlassCard(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onChooseServer
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        s.activeConfig,
                        color = clayAwareMuted(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        server?.name ?: s.noServerSelected,
                        color = clayAwareText(SoftWhite),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        server?.endpoint ?: s.chooseOrImport,
                        color = clayAwareMuted(),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(s.download, String.format(java.util.Locale.US, "%.2f", download), "Mbps", Modifier.weight(1f))
            StatCard(s.upload, String.format(java.util.Locale.US, "%.2f", upload), "Mbps", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(s.publicIp, publicIp, s.currentRoute, Modifier.weight(1f), fitValue = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(onClick = onCheckIp, modifier = Modifier.fillMaxWidth()) {
                    Text(s.checkIp, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Text(s.checkIpHint, color = clayAwareMuted(), fontSize = 10.sp, lineHeight = 13.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(s.received, formatBytes(received), s.total, Modifier.weight(1f))
            StatCard(s.sent, formatBytes(sent), s.total, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            s.manualNote,
            color = clayAwareMuted().copy(alpha = 0.8f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "${s.lastHandshake}: $handshake",
            color = clayAwareMuted(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(14.dp))
        // The Minimal design is the only supported interface.
    }
}

// ─── Servers ───────────────────────────────────────────────────────────────
@Composable
private fun ServersScreen(
    openOnSelectedEngine: Boolean = false,
    s: Strings, language: String, engineKey: String, serverCategory: String,
    onV2RayProfileSelected: (V2RayProfile?) -> Unit,
    onServerCategoryChange: (String) -> Unit, onImportConfig: (String, String?) -> Unit,
    profiles: List<StoredProfile>, selectedId: String?, connected: Boolean,
    diagnostics: DiagnosticsResult?, diagnosticsRunning: Boolean, diagnosticsMessage: String,
    comparisonReport: ProfileComparisonReport?, comparisonRunning: Boolean, comparisonMessage: String,
    pingRunning: Boolean, pingMessage: String, onRunPingAll: () -> Unit,
    onRunDiagnostics: () -> Unit, onRunComparison: () -> Unit,
    onApplyRecommendation: (String) -> Unit, onSelect: (StoredProfile) -> Unit, onDelete: (String) -> Unit,
    openVpnProfiles: List<OpenVpnProfile> = emptyList(), selectedOpenVpnId: String? = null,
    openVpnPingRunning: Boolean = false, openVpnPingMessage: String = "", openVpnPingResults: Map<String, Long?> = emptyMap(), onRunOpenVpnPingAll: () -> Unit = {},
    onSelectOpenVpn: (OpenVpnProfile) -> Unit = {}, onDeleteOpenVpn: (String) -> Unit = {},
    onImportOpenVpn: () -> Unit = {}, onImportWireGuard: () -> Unit = {}
) {
    data class EngineCard(val key: String, val title: String, val accent: Color, val count: Int, val subtitle: String, val subscriptionCount: Int = 0)
    val context = LocalContext.current
    val isFa = language == "فارسی"
    // The bottom navigation must always open the engine overview, regardless of the active tunnel engine.
    // Use remember (not rememberSaveable) so leaving the Servers tab resets its internal page on re-entry.
    var selectedEngine by remember(openOnSelectedEngine) {
        mutableStateOf(
            if (!openOnSelectedEngine) "ALL"
            else when (serverCategory) {
                "openvpn" -> "OPENVPN"
                "xray", "v2ray" -> "XRAY"
                else -> "WIREGUARD"
            }
        )
    }
    BackHandler(enabled = selectedEngine != "ALL") {
        selectedEngine = "ALL"
    }
    var favorites by rememberSaveable {
        mutableStateOf(context.getSharedPreferences("hptunnel_server_ui", android.content.Context.MODE_PRIVATE)
            .getStringSet("favorites", emptySet()).orEmpty().toSet())
    }
    val wgProfiles = profiles.filter { it.protocolOverride != "AMNEZIAWG" }
    val awgProfiles = profiles.filter { it.protocolOverride == "AMNEZIAWG" }
    val combinedWgProfiles = profiles.filter { it.protocolOverride != "OPENVPN" }
    val v2RayLogo = remember(context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.resources, R.drawable.ic_engine_v2ray_logo)).asImageBitmap()
            } else {
                context.resources.openRawResource(R.drawable.ic_engine_v2ray_logo).use {
                    BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }
        }.getOrNull()
    }
    val xrayStore = remember(context) { V2RayProfileStore(context) }
    val xrayServerCount = runCatching { xrayStore.loadProfiles().size }.getOrDefault(0)
    val xraySubscriptionCount = runCatching { xrayStore.loadSubscriptions().size }.getOrDefault(0)
    val engineCards = listOf(
        EngineCard("WIREGUARD", "WireGuard + AmneziaWG", themed(Color(0xFF398DFF), LocalPalette.current.accent), combinedWgProfiles.size, if (isFa) "WireGuard و نسخه ضد فیلتر Amnezia" else "Standard and obfuscated WireGuard"),
        EngineCard("OPENVPN", "OpenVPN", themed(Color(0xFFFF922E), LocalPalette.current.accent), openVpnProfiles.size, if (isFa) "اتصال منعطف و قابل‌اعتماد" else "Flexible & reliable VPN"),
        EngineCard("XRAY", "V2Ray", themed(Color(0xFF13D6B0), LocalPalette.current.accent), xrayServerCount, if (isFa) "پروکسی پیشرفته و سریع" else "Advanced proxy engine", xraySubscriptionCount)
    )
    fun toggleFavorite(key: String) {
        favorites = if (key in favorites) favorites - key else favorites + key
        context.getSharedPreferences("hptunnel_server_ui", android.content.Context.MODE_PRIVATE)
            .edit().putStringSet("favorites", favorites).apply()
    }
    fun chooseEngine(key: String) {
        selectedEngine = key
        when (key) {
            "WIREGUARD", "AMNEZIAWG" -> onServerCategoryChange("wireguard")
            "OPENVPN" -> onServerCategoryChange("openvpn")
            "XRAY" -> onServerCategoryChange("xray")
        }
    }

    AnimatedContent(
        targetState = selectedEngine,
        transitionSpec = {
            val forward = targetState != "ALL"
            (fadeIn(animationSpec = tween(420, easing = FastOutSlowInEasing)) +
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> if (forward) fullWidth / 5 else -fullWidth / 5 },
                    animationSpec = tween(420, easing = FastOutSlowInEasing)
                )) togetherWith
                (fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> if (forward) -fullWidth / 8 else fullWidth / 8 },
                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                    ))
        },
        label = "engine_page_transition"
    ) { page ->
    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        if (LocalDarkGlass.current) {
            Box(Modifier.fillMaxWidth().height(218.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(250.dp).background(Brush.radialGradient(listOf(Color(0xFF27BDF2).copy(alpha = .20f), Color.Transparent)), CircleShape))
                LiquidWorldGlobe(Modifier.fillMaxSize())
            }
        }
        if (page == "ALL") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (isFa) "سرورها" else "Servers", color = clayAwareText(SoftWhite), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (isFa) "موتور اتصال و پروفایل موردنظرت را انتخاب کن" else "Choose an engine and select a server profile", color = clayAwareMuted(), fontSize = 12.sp)
                }
            }

        engineCards.forEach { card ->
            val selected = page == card.key
            val localizedTitle = if (isFa) when (card.key) {
                "WIREGUARD" -> "سرورهای WireGuard و AmneziaWG"
                "OPENVPN" -> "سرورهای OpenVPN"; else -> "سرورهای V2Ray"
            } else card.title + " servers"
            val isDarkGlassCard = LocalDarkGlass.current
            val liquidGlassState = LocalLiquidGlassState.current
            val engineGlassId = remember(card.key) { Any() }
            Box(Modifier.fillMaxWidth().heightIn(min = 132.dp)
                .then(
                    if (LocalClay.current) Modifier
                        .claySurface(RoundedCornerShape(23.dp), color = clayRaisedColor(), depth = 9.dp)
                        .border(if (selected) 2.dp else 1.dp, if (selected) LocalClayColors.current.accent else card.accent.copy(alpha = 0.30f), RoundedCornerShape(23.dp))
                    else if (LocalDarkGlass.current) Modifier.clip(RoundedCornerShape(25.dp))
                        .background(Brush.linearGradient(listOf(Color(0xCC274A70), Color(0xE810203A), Color(0xDD071426))))
                        .border(if (selected) 1.8.dp else 1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = if (selected) .62f else .28f), card.accent.copy(alpha = if (selected) .92f else .42f), Color.White.copy(alpha = .10f))), RoundedCornerShape(25.dp))
                    else Modifier.clip(RoundedCornerShape(25.dp))
                        .background(Brush.linearGradient(listOf(card.accent.copy(alpha = .24f), Color(0xFF111C35).copy(alpha = .97f), card.accent.copy(alpha = .12f))))
                        .border(if (selected) 1.8.dp else 1.dp, card.accent.copy(alpha = if (selected) .9f else .38f), RoundedCornerShape(25.dp))
                )
                .then(if (!LocalClay.current && liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, engineGlassId, radius = 25.dp, raise = 5.dp) else Modifier)
                .clickable { chooseEngine(card.key) }) {
                if (!LocalClay.current) Canvas(Modifier.matchParentSize()) {
                    for (i in 0..5) drawCircle(card.accent.copy(alpha = .04f + i * .008f), radius = size.height * (.28f + i * .12f), center = Offset(size.width * .9f, size.height * .5f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                    if (isDarkGlassCard) {
                        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .105f), Color.Transparent, Color.Black.copy(alpha = .12f))), cornerRadius = CornerRadius(25.dp.toPx()))
                        drawLine(Color.White.copy(alpha = .20f), Offset(22.dp.toPx(), 1.dp.toPx()), Offset(size.width - 22.dp.toPx(), 1.dp.toPx()), 1.dp.toPx())
                    }
                }
                Row(Modifier.fillMaxSize().padding(horizontal = 17.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(68.dp).clip(CircleShape).background(Brush.radialGradient(listOf(card.accent.copy(alpha = .85f), card.accent.copy(alpha = .22f)))).border(1.dp, card.accent.copy(alpha = .7f), CircleShape), contentAlignment = Alignment.Center) {
                        when (card.key) {
                            "WIREGUARD" -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Image(painter = painterResource(R.drawable.ic_engine_wireguard), contentDescription = "WireGuard", modifier = Modifier.size(29.dp).clip(CircleShape), contentScale = ContentScale.Fit)
                                Image(painter = painterResource(R.drawable.ic_engine_amneziawg), contentDescription = "AmneziaWG", modifier = Modifier.size(29.dp).clip(CircleShape), contentScale = ContentScale.Fit)
                            }
                            "XRAY" -> if (v2RayLogo != null) Image(bitmap = v2RayLogo, contentDescription = "V2Ray", modifier = Modifier.size(43.dp).clip(CircleShape), contentScale = ContentScale.Fit)                                else Image(painter = painterResource(R.drawable.ic_engine_v2ray), contentDescription = "V2Ray", modifier = Modifier.size(43.dp).clip(CircleShape), contentScale = ContentScale.Fit)
                            else -> Image(painter = painterResource(R.drawable.ic_engine_openvpn), contentDescription = "OpenVPN", modifier = Modifier.size(43.dp), contentScale = ContentScale.Fit)
                        }
                    }
                    Spacer(Modifier.width(15.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(localizedTitle, color = clayAwareText(SoftWhite), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(card.subtitle, color = clayAwareMuted(), fontSize = 11.sp, maxLines = 1)
                        if (card.key == "XRAY") {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Storage, null, tint = card.accent, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isFa) "${card.count} سرور" else "${card.count} servers", color = clayReadableAccent(card.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Storage, null, tint = card.accent.copy(alpha = 0.82f), modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isFa) "${card.subscriptionCount} اشتراک" else "${card.subscriptionCount} subscriptions", color = clayReadableAccent(card.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Storage, null, tint = card.accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(card.count.toString() + if (isFa) " سرور" else " servers", color = clayReadableAccent(card.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    Text(if (selected) "⌄" else "›", color = if (LocalClay.current) clayMuted() else Color.White, fontSize = 27.sp)
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (isFa) "برای مشاهده سرورها، یکی از سه کارت بالا را انتخاب کن." else "Select one of the three cards above to view server profiles.", color = clayAwareMuted(), fontSize = 12.sp)
        }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedEngine = "ALL" }) {
                    Text(if (isFa) "‹ بازگشت" else "‹ Back", color = clayReadableAccent(LocalPalette.current.accent), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    when (page) {
                        "WIREGUARD" -> "WireGuard + AmneziaWG"
                        "OPENVPN" -> "OpenVPN"
                        else -> "V2Ray"
                    },
                    color = clayAwareText(SoftWhite), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold
                )
            }
        }
        if (page != "ALL") {
        if (page == "XRAY") {
            V2RayServersPanel(language, onProfileSelected = onV2RayProfileSelected)
        } else {
            val accent = if (page == "WIREGUARD") themed(Color(0xFF398DFF), LocalPalette.current.accent) else themed(Color(0xFFFF922E), LocalPalette.current.accent)
            val wgRows = combinedWgProfiles
            val visibleWg = wgRows
            val visibleOpenVpn = openVpnProfiles

            Text(if (isFa) when (page) {
                "WIREGUARD" -> "سرورهای WireGuard و AmneziaWG"; else -> "سرورهای OpenVPN"
            } else when (page) {
                "WIREGUARD" -> "WireGuard + AmneziaWG servers"; else -> "OpenVPN servers"
            }, color = clayAwareText(SoftWhite), fontSize = 17.sp, fontWeight = FontWeight.Bold)

            if (page == "OPENVPN") {
                SoftButton(onClick = onImportOpenVpn, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isFa) "افزودن پروفایل OpenVPN (.ovpn)" else "Add OpenVPN profile (.ovpn)", fontWeight = FontWeight.Bold)
                }
                if (visibleOpenVpn.isEmpty()) GlassCard(Modifier.fillMaxWidth()) {
                    Text(if (isFa) "هنوز پروفایل OpenVPN اضافه نشده." else "No OpenVPN profiles yet.", color = clayAwareMuted(), fontSize = 12.sp)
                } else visibleOpenVpn.forEach { profile ->
                    val active = selectedOpenVpnId == profile.id
                    val key = "OVPN:" + profile.id
                    val cardScale by animateFloatAsState(if (active) 1.012f else 1f, tween(260, easing = FastOutSlowInEasing), label = "openvpn-server-selected-scale")
                    GlassCard(Modifier.fillMaxWidth().graphicsLayer { scaleX = cardScale; scaleY = cardScale }
                        .border(if (active) 1.5.dp else 1.dp, accent.copy(alpha = if (active) .8f else .28f), RoundedCornerShape(20.dp))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).clickable { onSelectOpenVpn(profile) }) {
                                Text(profile.name, color = clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(Regex("(?im)^\\s*remote\\s+(.+)$").find(profile.config)?.groupValues?.getOrNull(1) ?: "OpenVPN profile", color = clayAwareMuted(), fontSize = 11.sp)
                                Text(if (active) if (isFa) "انتخاب‌شده" else "SELECTED" else "OPENVPN", color = clayReadableAccent(accent), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                if (profile.id in openVpnPingResults) {
                                    val latency = openVpnPingResults[profile.id]
                                    Text(latency?.let { "$it ms" } ?: if (isFa) "بدون پاسخ" else "No response", color = if (latency != null) Success else Danger, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(onClick = { toggleFavorite(key) }) { Text(if (key in favorites) "★" else "☆", color = Color(0xFFFFD76A), fontSize = 20.sp) }
                            TextButton(onClick = { onDeleteOpenVpn(profile.id) }) { Text("×", color = Color(0xFFFF7777), fontSize = 22.sp) }
                        }
                    }
                }
                if (openVpnProfiles.isNotEmpty()) {
                    SoftButton(onClick = onRunOpenVpnPingAll, enabled = !openVpnPingRunning, modifier = Modifier.fillMaxWidth()) {
                        Text(if (openVpnPingRunning) { if (isFa) "در حال بررسی همه…" else "Checking all…" } else { if (isFa) "تست پینگ همه کانفیگ‌ها" else "Check all OpenVPN profiles" })
                    }
                    if (openVpnPingMessage.isNotBlank()) Text(openVpnPingMessage, color = clayAwareMuted(), fontSize = 11.sp)
                    Text(if (isFa) "برای TCP زمان برقراری اتصال و برای UDP تلاش ICMP سنجیده می‌شود؛ نتیجه، تضمین اتصال VPN نیست." else "TCP measures connection setup time; UDP uses an ICMP reachability probe. Neither guarantees VPN authentication or tunnel success.", color = clayAwareMuted().copy(alpha = .8f), fontSize = 10.sp)
                }
            } else {
                SoftButton(onClick = onImportWireGuard, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isFa) "افزودن کانفیگ" else "Add configuration", fontWeight = FontWeight.Bold)
                }
                if (visibleWg.isEmpty()) GlassCard(Modifier.fillMaxWidth()) {
                    Text(if (isFa) "هنوز سروری اضافه نشده." else "No servers added yet.", color = clayAwareMuted(), fontSize = 12.sp)
                } else visibleWg.forEach { profile ->
                    val active = selectedId == profile.id
                    val key = "WG:" + profile.id
                    val profileAccent = if (profile.protocolOverride == "AMNEZIAWG") themed(Color(0xFFB18AFF), LocalPalette.current.accent) else themed(Color(0xFF55B5FF), LocalPalette.current.accent)
                    val cardScale by animateFloatAsState(if (active) 1.012f else 1f, tween(260, easing = FastOutSlowInEasing), label = "wireguard-server-selected-scale")
                    GlassCard(Modifier.fillMaxWidth().graphicsLayer { scaleX = cardScale; scaleY = cardScale }
                        .border(if (active) 1.5.dp else 1.dp, profileAccent.copy(alpha = if (active) .8f else .28f), RoundedCornerShape(20.dp))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).clickable { onSelect(profile) }) {
                                Text(profile.name, color = clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(profile.endpoint, color = clayAwareMuted(), fontSize = 11.sp)
                                Text(if (profile.protocolOverride == "AMNEZIAWG") "AMNEZIAWG" else "WIREGUARD", color = clayReadableAccent(profileAccent), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(if (active) if (isFa) "انتخاب‌شده" else "SELECTED" else (profile.latencyMs?.let { it.toString() + " ms" } ?: "—"), color = clayReadableAccent(profileAccent), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { toggleFavorite(key) }) { Text(if (key in favorites) "★" else "☆", color = Color(0xFFFFD76A), fontSize = 20.sp) }
                            TextButton(onClick = { onDelete(profile.id) }) { Text("×", color = Color(0xFFFF7777), fontSize = 22.sp) }
                        }
                    }
                }
            }
        }
        if (pingMessage.isNotBlank()) Text(pingMessage, color = clayAwareMuted(), fontSize = 11.sp)
        if (profiles.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(onClick = onRunPingAll, enabled = !pingRunning, modifier = Modifier.weight(1f)) { Text(if (isFa) "تست پینگ" else "Ping all") }
                SoftButton(onClick = onRunDiagnostics, enabled = connected && !diagnosticsRunning, modifier = Modifier.weight(1f)) { Text(if (isFa) "عیب‌یابی" else "Diagnostics") }
            }
            SoftButton(onClick = onRunComparison, enabled = connected && profiles.size > 1 && !comparisonRunning, modifier = Modifier.fillMaxWidth()) {
                Text(if (isFa) "مقایسه سرورها" else "Compare servers")
            }
            if (diagnosticsMessage.isNotBlank()) Text(diagnosticsMessage, color = clayAwareMuted(), fontSize = 11.sp)
            if (comparisonMessage.isNotBlank()) Text(comparisonMessage, color = clayAwareMuted(), fontSize = 11.sp)
        }
        }
    }
    }
}


@Composable
private fun ImportScreen(s: Strings, engineKey: String, onOpenVpnConfig: (String, String?) -> Unit, onConfig: (String, String?) -> Unit) {
    val context = LocalContext.current
    val isAmnezia = engineKey == "AMNEZIAWG"
    val isOpenVpn = engineKey == "OPENVPN"
    val importDescription = when {
        isOpenVpn -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "فایل پیکربندی OpenVPN با پسوند ovpn را وارد کن." else "Import an OpenVPN tunnel profile (.ovpn)."
        isAmnezia -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "فایل یا متن پیکربندی تونل AmneziaWG را وارد کن." else "Import an AmneziaWG tunnel configuration."
        else -> s.importDesc
    }
    val fileTitle = when {
        isAmnezia -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "وارد کردن فایل AmneziaWG (.conf)" else "Import AmneziaWG (.conf)"
        else -> s.importFile
    }
    val fileHint = when {
        isAmnezia -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "انتخاب فایل پیکربندی AmneziaWG" else "Choose an AmneziaWG configuration file"
        else -> s.importFileHint
    }
    val qrTitle = when {
        isAmnezia -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "اسکن QR امنزیا" else "Scan AmneziaWG QR code"
        else -> s.scanQr
    }
    val qrHint = when {
        isAmnezia -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "خواندن QR کانفیگ AmneziaWG" else "Read an AmneziaWG configuration QR"
        else -> s.scanQrHint
    }
    val pasteTitle = if (isAmnezia) {
        if (LocalLayoutDirection.current == LayoutDirection.Rtl) "چسباندن کانفیگ AmneziaWG" else "Paste AmneziaWG config"
    } else s.pasteTitle
    val pasteHint = if (isAmnezia) {
        if (LocalLayoutDirection.current == LayoutDirection.Rtl) "متن [Interface] و [Peer] کانفیگ امنزیا را وارد کن" else "Paste the AmneziaWG [Interface] and [Peer] text"
    } else s.pasteConfigHint
    val pastePlaceholder = if (isAmnezia) "[Interface]\\nPrivateKey = …\\n\\n[Peer]\\n…" else s.pastePlaceholder
    val privacyNote = when {
        isOpenVpn -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "فایل پروفایل و اطلاعات ورود OpenVPN روی همین دستگاه باقی می‌مانند. فایل‌های خصوصی را با دیگران به اشتراک نگذار." else "Your OpenVPN profile and credentials stay on this device. Never share private profile files or login details."
        isAmnezia -> if (LocalLayoutDirection.current == LayoutDirection.Rtl) "کلید خصوصی AmneziaWG روی همین دستگاه باقی می‌ماند. فایل کانفیگ یا کلید خصوصی را به اشتراک نگذار." else "Your AmneziaWG private key stays on this device. Never share your configuration file or private key."
        else -> s.privacyNote
    }
    var showPaste by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }
    var pendingOpenVpnImport by remember { mutableStateOf<Pair<String, String?>?>(null) }

    val openVpnMaterialPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val pending = pendingOpenVpnImport
        pendingOpenVpnImport = null
        if (pending != null) {
            runCatching {
                val files = uris.mapNotNull { uri ->
                    val fileName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: return@mapNotNull null
                    val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@mapNotNull null
                    fileName.substringAfterLast('/').substringAfterLast('\\').lowercase() to content
                }.toMap()
                var resolved = pending.first
                val refs = Regex("""(?im)^\s*(ca|cert|key|dh|tls-auth|tls-crypt|tls-crypt-v2|extra-certs|crl-verify|secret)\s+["']?([^\s"']+)["']?(?:\s+(\S+))?\s*(?:#.*)?$""").findAll(resolved).toList()
                val missing = refs.map { it.groupValues[2].substringAfterLast('/').substringAfterLast('\\').lowercase() }.distinct().filterNot(files::containsKey)
                require(missing.isEmpty()) { "Missing OpenVPN profile files: ${missing.joinToString()}" }
                refs.forEach { match ->
                    val directive = match.groupValues[1].lowercase()
                    val fileName = match.groupValues[2].substringAfterLast('/').substringAfterLast('\\').lowercase()
                    val body = files.getValue(fileName).trim()
                    val replacement = "<${directive}>\n${body}\n</${directive}>" +
                        if (directive == "tls-auth" && match.groupValues.getOrNull(3).orEmpty().isNotBlank()) "\nkey-direction ${match.groupValues[3]}" else ""
                    resolved = resolved.replace(match.value, replacement)
                }
                resolved = Regex("""(?im)^\s*auth-user-pass\s+\S+\s*$""").replace(resolved, "auth-user-pass")
                require(!Regex("""(?im)^\s*(pkcs12|askpass)\s+\S+""").containsMatchIn(resolved)) {
                    "This profile references a PKCS#12 bundle or key passphrase file. Export its certificate and key as PEM files, then import those files with the profile."
                }
                resolved
            }.onSuccess { config -> onOpenVpnConfig(config, pending.second) }
                .onFailure { Toast.makeText(context, it.message ?: s.readFailed, Toast.LENGTH_LONG).show() }
        }
    }

    val openVpnFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }?.substringBeforeLast('.', missingDelimiterValue = "")?.takeIf { it.isNotBlank() }
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                require(text.contains("client", ignoreCase = true) && Regex("(?im)^\\s*remote\\s+\\S+").containsMatchIn(text)) { "Invalid .ovpn profile: client and remote directives are required." }
                name to text
            }.onSuccess { (name, config) ->
                val refs = Regex("""(?im)^\s*(ca|cert|key|dh|tls-auth|tls-crypt|tls-crypt-v2|extra-certs|crl-verify|secret)\s+["']?([^\s"']+)""").findAll(config).toList()
                if (refs.isEmpty()) onOpenVpnConfig(Regex("""(?im)^\s*auth-user-pass\s+\S+\s*$""").replace(config, "auth-user-pass"), name)
                else {
                    pendingOpenVpnImport = config to name
                    openVpnMaterialPicker.launch(arrayOf("*/*"))
                }
            }
                .onFailure { Toast.makeText(context, it.message ?: s.readFailed, Toast.LENGTH_LONG).show() }
        }
    }

    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            if (contents.contains("[Interface]") && contents.contains("[Peer]")) onConfig(contents, null)
            else Toast.makeText(context, s.qrInvalid, Toast.LENGTH_LONG).show()
        }
    }
    val importScope = rememberCoroutineScope()
    val qrGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importScope.launch {
            val decoded = withContext(Dispatchers.IO) { runCatching { decodeQrFromImage(context, uri) } }
            decoded.onSuccess { contents ->
                if (contents.contains("[Interface]") && contents.contains("[Peer]")) onConfig(contents, null)
                else Toast.makeText(context, s.qrInvalid, Toast.LENGTH_LONG).show()
            }.onFailure { Toast.makeText(context, it.message ?: s.qrInvalid, Toast.LENGTH_LONG).show() }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }?.substringBeforeLast('.', missingDelimiterValue = "")?.takeIf { it.isNotBlank() }
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                displayName to text
            }
                .onSuccess { (displayName, text) ->
                    if (text.contains("[Interface]") && text.contains("[Peer]")) onConfig(text, displayName)
                    else Toast.makeText(context, s.confInvalid, Toast.LENGTH_LONG).show()
                }
                .onFailure {
                    Toast.makeText(context, it.message ?: s.readFailed, Toast.LENGTH_LONG).show()
                }
        }
    }

    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
        Text(s.addConfig, color = clayAwareText(SoftWhite), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(importDescription, color = clayAwareMuted(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(22.dp))

        if (engineKey == "OPENVPN") ImportTile(
            title = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "وارد کردن فایل OpenVPN (.ovpn)" else "Import OpenVPN (.ovpn)",
            subtitle = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "پروفایل OpenVPN را جداگانه اضافه کن" else "Add a separate OpenVPN server profile",
            icon = Icons.Default.Shield,
            onClick = { openVpnFilePicker.launch(arrayOf("*/*")) }
        )
        Spacer(Modifier.height(12.dp))
        if (engineKey != "OPENVPN") ImportTile(
            title = fileTitle,
            subtitle = fileHint,
            icon = Icons.Default.Add,
            onClick = { filePicker.launch(arrayOf("*/*")) }
        )
        Spacer(Modifier.height(12.dp))
        if (engineKey != "OPENVPN") ImportTile(
            title = qrTitle,
            subtitle = qrHint,
            icon = Icons.Default.QrCodeScanner,
            onClick = {
                val options = ScanOptions()
                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt(qrTitle)
                    .setBeepEnabled(false)
                    .setOrientationLocked(false)
                qrScanner.launch(options)
            }
        )
        if (engineKey != "OPENVPN") Spacer(Modifier.height(12.dp))
        if (engineKey != "OPENVPN") ImportTile(
            title = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "انتخاب QR از گالری" else "Choose QR from gallery",
            subtitle = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "تصویر حاوی QR کانفیگ را انتخاب کن" else "Import a configuration QR image",
            icon = Icons.Default.Image,
            onClick = { qrGalleryPicker.launch("image/*") }
        )
        if (engineKey != "OPENVPN") Spacer(Modifier.height(12.dp))
        if (engineKey != "OPENVPN") ImportTile(
            title = if (isAmnezia) { if (LocalLayoutDirection.current == LayoutDirection.Rtl) "چسباندن کانفیگ AmneziaWG" else "Paste AmneziaWG config" } else s.pasteConfig,
            subtitle = pasteHint,
            icon = Icons.Default.Storage,
            onClick = { showPaste = true }
        )

        Spacer(Modifier.height(16.dp))
        Text(privacyNote, color = clayAwareMuted(), fontSize = 11.sp, lineHeight = 15.sp)
    }

    if (showPaste) {
        AlertDialog(
            onDismissRequest = { showPaste = false },
            modifier = if (LocalClay.current) Modifier else Modifier
                .shadow(
                    if (LocalDarkGlass.current) 26.dp else 16.dp,
                    RoundedCornerShape(24.dp),
                    clip = false,
                    ambientColor = LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.22f else 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.48f)
                )
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (LocalDarkGlass.current) 0.17f else 0.11f),
                            Color(0xD9142A42).copy(alpha = if (LocalDarkGlass.current) 0.90f else 0.78f),
                            LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.15f else 0.08f)
                        )
                    ),
                    RoundedCornerShape(24.dp)
                )
                .border(
                    1.15.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (LocalDarkGlass.current) 0.52f else 0.34f),
                            LocalPalette.current.accent.copy(alpha = if (LocalDarkGlass.current) 0.32f else 0.18f),
                            Color.White.copy(alpha = if (LocalDarkGlass.current) 0.20f else 0.12f)
                        )
                    ),
                    RoundedCornerShape(24.dp)
                ),
            shape = if (LocalClay.current) AlertDialogDefaults.shape else RoundedCornerShape(24.dp),
            tonalElevation = if (LocalClay.current) 6.dp else 0.dp,
            containerColor = if (LocalClay.current) themed(BackgroundMid) else Color.Transparent,
            titleContentColor = SoftWhite,
            textContentColor = SoftWhite,
            title = {
                Text(pasteTitle, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    placeholder = { Text(pastePlaceholder, color = clayAwareMuted()) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LocalPalette.current.accent,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = SoftWhite,
                        unfocusedTextColor = SoftWhite,
                        cursorColor = LocalPalette.current.accent
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pastedText.contains("[Interface]") && pastedText.contains("[Peer]")) {
                        onConfig(pastedText, null)
                        showPaste = false
                    } else {
                        Toast.makeText(context, s.pasteInvalid, Toast.LENGTH_LONG).show()
                    }
                }) {
                    Text(s.importBtn, color = clayReadableAccent(LocalPalette.current.accent), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaste = false }) {
                    Text(s.cancel, color = clayAwareMuted(), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ImportTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val clay = LocalClay.current
    val liquidGlassState = LocalLiquidGlassState.current
    val liquidGlassId = remember { Any() }
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (clay) Modifier.claySurface(shape, depth = 8.dp)
                else Modifier
                    .then(if (liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, liquidGlassId, radius = 20.dp) else Modifier)
                    .clip(shape)
                    .background(LocalPalette.current.accent.copy(alpha = 0.10f))
                    .border(1.dp, LocalPalette.current.accent.copy(alpha = 0.24f), shape)
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp)
                .then(if (clay) Modifier.claySurface(RoundedCornerShape(15.dp), color = clayBase(LocalPalette.current.accent), depth = 5.dp) else Modifier.clip(RoundedCornerShape(15.dp)).background(LocalPalette.current.accent.copy(alpha = 0.14f))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (clay) clayAwareText(LocalPalette.current.accent) else LocalPalette.current.accent, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(subtitle, color = clayAwareMuted(), fontSize = 12.sp)
        }
    }
}

// ─── Settings ──────────────────────────────────────────────────────────────
@Composable
private fun SettingsScreen(
    s: Strings,
    language: String,
    onLanguage: (String) -> Unit,
    themeId: String,
    customPrimaryHex: String,
    customSecondaryHex: String,
    onCustomPrimary: (String) -> Unit,
    onCustomSecondary: (String) -> Unit,
    onTheme: (String) -> Unit,
    glassStyle: GlassStyle,
    onGlassStyle: (GlassStyle) -> Unit,
    glassIntensity: Float,
    onGlassIntensity: (Float) -> Unit,
    designMode: Boolean,
    onSwitchDesign: (Boolean) -> Unit,
    visualTheme: String,
    onVisualTheme: (String) -> Unit,
    darkGlassMotionLevel: Float,
    onDarkGlassMotionLevel: (Float) -> Unit,
    darkGlassGloss: Float,
    onDarkGlassGloss: (Float) -> Unit,
    darkGlassBrightness: Float,
    onDarkGlassBrightness: (Float) -> Unit,
    protocolChoice: TunnelProtocol,
    settingsEngineKey: String,
    onSettingsEngineChange: (String) -> Unit,
    onProtocolChange: (TunnelProtocol) -> Unit,
    enginePrefs: android.content.SharedPreferences,
    installedApps: List<InstalledApp>
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
        Text(s.settings, color = clayAwareText(SoftWhite), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(s.settingsDesc, color = clayAwareMuted(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(20.dp))

        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (language == "فارسی") "تم رابط کاربری" else "INTERFACE THEME", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Spacer(Modifier.height(7.dp))
            Text(if (language == "فارسی") "تم اصلی و Dark Glass مستقل هستند؛ تمام بخش‌ها و قابلیت‌ها در هر دو در دسترس می‌مانند." else "Switch the visual style without removing any app feature.", color = clayAwareMuted(), fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                listOf("minimal" to (if (language == "فارسی") "Minimal" else "Minimal"), "dark_glass" to "Dark Glass", "clay" to "Clay UI").forEach { (id, label) ->
                    val active = visualTheme == id
                    val liquidGlassState = LocalLiquidGlassState.current
                    val themeGlassId = remember(id) { Any() }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .then(if (LocalClay.current) Modifier.claySurface(RoundedCornerShape(16.dp), color = if (active) androidx.compose.ui.graphics.lerp(clayRaisedColor(), LocalClayColors.current.accent, 0.16f) else clayRaisedColor(), depth = if (active) 7.dp else 4.dp) else Modifier.background(if (active) LocalPalette.current.accent.copy(alpha = 0.16f) else Color(0x221A2636)).border(if (active) 1.5.dp else 1.dp, if (active) LocalPalette.current.accent else GlassBorder, RoundedCornerShape(16.dp)))
                        .then(if (!LocalClay.current && liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, themeGlassId, radius = 16.dp, selected = active, raise = 3.dp) else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onVisualTheme(id) }
                        .padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (id == "clay") Brush.linearGradient(listOf(LocalPalette.current.accent, LocalPalette.current.accentBright)) else if (id == "dark_glass") Brush.linearGradient(listOf(Color(0xFF07111F), Color(0xFF183451), Color(0xFF07111F))) else Brush.linearGradient(listOf(Color(0xFF171719), Color(0xFF242429)))))
                        Spacer(Modifier.height(8.dp))
                        Text(label, color = if (active) LocalPalette.current.accent else clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(if (active) (if (language == "فارسی") "فعال" else "ACTIVE") else (if (language == "فارسی") "انتخاب" else "SELECT"), color = clayAwareMuted(), fontSize = 9.sp)
                    }
                }
            }
        }
        if (visualTheme == "dark_glass") {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text(if (language == "فارسی") "میزان براقیت شیشه" else "GLASS GLOSSINESS", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(5.dp))
                Text(if (language == "فارسی") "از شیشه مات و کم‌انعکاس تا سطح براق با هایلایت‌های درخشان." else "From soft frosted glass to glossy surfaces with bright reflections.", color = clayAwareMuted(), fontSize = 12.sp)
                Slider(value = darkGlassGloss, onValueChange = onDarkGlassGloss, valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = LocalPalette.current.accentBright, activeTrackColor = LocalPalette.current.accent, inactiveTrackColor = GlassBorder))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (language == "فارسی") "مات" else "MATTE", color = clayAwareMuted(), fontSize = 10.sp)
                    Text("${(darkGlassGloss * 100).toInt()}%", color = clayReadableAccent(LocalPalette.current.accentBright), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (language == "فارسی") "براق" else "GLOSSY", color = clayAwareMuted(), fontSize = 10.sp)
                }
                Spacer(Modifier.height(14.dp))
                Text(if (language == "فارسی") "روشنایی شیشه" else "GLASS BRIGHTNESS", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (language == "فارسی") "روشنایی شکست نور و سطح شیشه را تنظیم کن." else "Adjust the brightness of refracted light and glass surfaces.", color = clayAwareMuted(), fontSize = 12.sp)
                Slider(value = darkGlassBrightness, onValueChange = onDarkGlassBrightness, valueRange = 0.65f..1.35f, colors = SliderDefaults.colors(thumbColor = LocalPalette.current.accentBright, activeTrackColor = LocalPalette.current.accent, inactiveTrackColor = GlassBorder))
                Text((darkGlassBrightness * 100).toInt().toString() + "%", color = clayReadableAccent(LocalPalette.current.accentBright), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))
                Spacer(Modifier.height(14.dp))
                Text(if (language == "فارسی") "شدت انیمیشن و افکت‌ها" else "MOTION & EFFECT INTENSITY", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(5.dp))
                Text(if (language == "فارسی") "سرعت حرکت نورها و جلوه‌های محیطی را تنظیم کن." else "Tune ambient light movement and visual effects.", color = clayAwareMuted(), fontSize = 12.sp)
                Slider(value = darkGlassMotionLevel, onValueChange = onDarkGlassMotionLevel, valueRange = 0.15f..1f, colors = SliderDefaults.colors(thumbColor = LocalPalette.current.accentBright, activeTrackColor = LocalPalette.current.accent, inactiveTrackColor = GlassBorder))
                Text("${(darkGlassMotionLevel * 100).toInt()}%", color = clayReadableAccent(LocalPalette.current.accentBright), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.End))
            }
        }
        Spacer(Modifier.height(12.dp))

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Language, contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.language, color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("English", "فارسی").forEach { lang ->
                    val selected = language == lang
                    val bg by animateColorAsState(
                        targetValue = if (selected) LocalPalette.current.accent.copy(alpha = 0.18f) else Color.Transparent,
                        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
                        label = "lang-chip-bg"
                    )
                    val border by animateColorAsState(
                        targetValue = if (selected) LocalPalette.current.accent.copy(alpha = 0.55f) else GlassBorder,
                        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
                        label = "lang-chip-border"
                    )
                    val languageGlassState = LocalLiquidGlassState.current
                    val languageGlassId = remember(lang) { Any() }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(16.dp))
                            .then(if (!LocalClay.current && languageGlassState != null) Modifier.liquidGlass(languageGlassState, languageGlassId, radius = 16.dp, selected = selected, raise = 2.dp) else Modifier)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onLanguage(lang) }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            lang,
                            color = if (selected) LocalPalette.current.accentBright else clayAwareMuted(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        MinimalEngineSettingsSection(
            protocol = protocolChoice,
            settingsEngineKey = settingsEngineKey,
            onSettingsEngineChange = onSettingsEngineChange,
            onProtocolChange = onProtocolChange,
            prefs = enginePrefs,
            installedApps = installedApps,
            language = language
        )

        if (!designMode) {
        GlassCard {
            Text(s.glassStyle, color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.glassStyleHint, color = clayAwareMuted(), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    GlassStyle.MATTE to s.glassMatte,
                    GlassStyle.GLASSY to s.glassIos
                ).forEach { (style, label) ->
                    val selected = glassStyle == style
                    val bg by animateColorAsState(
                        targetValue = if (selected) LocalPalette.current.accent.copy(alpha = 0.22f) else Color.Transparent,
                        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
                        label = "glass-style-bg"
                    )
                    val border by animateColorAsState(
                        targetValue = if (selected) LocalPalette.current.accent.copy(alpha = 0.6f) else GlassBorder,
                        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
                        label = "glass-style-border"
                    )
                    val glassStyleState = LocalLiquidGlassState.current
                    val glassStyleId = remember(style) { Any() }
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(16.dp))
                            .then(if (!LocalClay.current && glassStyleState != null) Modifier.liquidGlass(glassStyleState, glassStyleId, radius = 16.dp, selected = selected, raise = 2.dp) else Modifier)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onGlassStyle(style) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) LocalPalette.current.accentBright else clayAwareMuted(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        }

        if (LocalClay.current) ClayColorCard(language) else GlassCard {
            Text(s.themeColor, color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.themeColorHint, color = clayAwareMuted(), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            ThemePresets.chunked(4).forEach { rowPresets ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowPresets.forEach { preset ->
                        val selected = themeId == preset.id
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                                .background(if (selected) preset.accent.copy(alpha = 0.20f) else Color.Transparent)
                                .border(if (selected) 2.dp else 1.dp, if (selected) preset.accentBright else GlassBorder, RoundedCornerShape(13.dp))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTheme(preset.id) }
                                .padding(vertical = 8.dp, horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(preset.accent, preset.accentBright))))
                            Spacer(Modifier.height(5.dp))
                            Text(preset.id.replace("_", " ").uppercase(), color = if (selected) preset.accentBright else clayAwareMuted(), fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    repeat(4 - rowPresets.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }

            var colorTarget by rememberSaveable { mutableStateOf("primary") }
            Spacer(Modifier.height(10.dp))
            Text(if (language == "فارسی") "ترکیب دلخواه دو رنگ" else "CUSTOM TWO-COLOR COMBINATION", color = clayReadableAccent(LocalPalette.current.accentBright), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("primary" to (if (language == "فارسی") "رنگ اول" else "COLOR 1"), "secondary" to (if (language == "فارسی") "رنگ دوم" else "COLOR 2")).forEach { (target, label) ->
                    val active = colorTarget == target
                    Surface(Modifier.weight(1f).clickable { colorTarget = target }, color = if (active) LocalPalette.current.accent.copy(alpha = 0.20f) else Color.Transparent, shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (active) LocalPalette.current.accentBright else GlassBorder)) {
                        Text(label, Modifier.padding(vertical = 10.dp), color = if (active) LocalPalette.current.accentBright else clayAwareMuted(), textAlign = TextAlign.Center, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            val colorChoices = listOf("#EF4444", "#F97316", "#EAB308", "#84CC16", "#22C55E", "#14B8A6", "#38BDF8", "#0EA5E9", "#075BCE", "#6366F1", "#A855F7", "#EC4899", "#FFFFFF", "#9CA3AF", "#202020")
            colorChoices.chunked(5).forEach { colors ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    colors.forEach { hex ->
                        val selected = if (colorTarget == "primary") customPrimaryHex.equals(hex, true) else customSecondaryHex.equals(hex, true)
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(android.graphics.Color.parseColor(hex))).border(if (selected) 3.dp else 1.dp, if (selected) LocalPalette.current.accentBright else GlassBorder, CircleShape).clickable { if (colorTarget == "primary") onCustomPrimary(hex) else onCustomSecondary(hex) })
                    }
                    repeat(5 - colors.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(7.dp))
            }
            Text(if (language == "فارسی") "رنگ اول: $customPrimaryHex  •  رنگ دوم: $customSecondaryHex" else "Color 1: $customPrimaryHex  •  Color 2: $customSecondaryHex", color = clayAwareMuted(), fontSize = 10.sp)
        }

        Spacer(Modifier.height(12.dp))

        if (!designMode) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Speed,
                    contentDescription = null,
                    tint = LocalPalette.current.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(s.iosGlass, color = clayAwareMuted(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(s.glassIntensity, color = clayAwareText(SoftWhite), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(s.glassIntensityHint, color = clayAwareMuted(), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("0%", color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = glassIntensity,
                    onValueChange = onGlassIntensity,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f),
                    enabled = glassStyle == GlassStyle.GLASSY,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalPalette.current.accentBright,
                        activeTrackColor = LocalPalette.current.accent,
                        inactiveTrackColor = GlassBorder
                    )
                )
                Text("100%", color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                (glassIntensity * 100).toInt().toString() + "%",
                color = clayReadableAccent(LocalPalette.current.accentBright),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.End)
            )
        }

        Spacer(Modifier.height(12.dp))

        }

        // Design switching is no longer available.

        Spacer(Modifier.height(12.dp))

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.privacyBehavior, color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(s.noBgScans, color = clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(s.noAutoSwitch, color = clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(s.manualOnly, color = clayReadableAccent(LocalPalette.current.accent), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))

        GlassCard {
            Text(s.about, color = clayAwareMuted(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.aboutVersion, color = clayAwareText(SoftWhite), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(s.aboutDeveloper, color = clayReadableAccent(LocalPalette.current.accent), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}


private val MinimalCyan = Color(0xFF22D3EE)

@Composable
private fun MinimalEngineSettingsSection(
    protocol: TunnelProtocol,
    settingsEngineKey: String,
    onSettingsEngineChange: (String) -> Unit,
    onProtocolChange: (TunnelProtocol) -> Unit,
    prefs: android.content.SharedPreferences,
    installedApps: List<InstalledApp>,
    language: String
) {
    val fa = language == "فارسی"
    val key = settingsEngineKey
    var dns by remember(key) { mutableStateOf(prefs.getString("dns_$key", "") ?: "") }
    var mtu by remember(key) { mutableStateOf(prefs.getString("mtu_$key", "") ?: "") }
    var appMode by remember(key) { mutableStateOf(prefs.getString("app_mode_$key", "all") ?: "all") }
    var selectedApps by remember(key) { mutableStateOf(prefs.getStringSet("apps_$key", emptySet()).orEmpty()) }
    var search by remember(key) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (fa) "تنظیمات موتور تونل" else "TUNNEL ENGINE", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(if (fa) "تنظیمات هر موتور جداگانه ذخیره می‌شود." else "Settings are saved separately for each engine.", color = clayAwareMuted(), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "WIREGUARD" to "WireGuard",
                    "AMNEZIAWG" to "AmneziaWG",
                    "OPENVPN" to "OpenVPN",
                    "V2RAY" to "V2Ray"
                ).forEach { (engine, label) ->
                    val selectedEngine = key == engine
                    val engineScale by animateFloatAsState(if (selectedEngine) 1.035f else 1f, tween(220, easing = FastOutSlowInEasing), label = "settings-engine-scale")
                    val engineSurface by animateColorAsState(
                        if (selectedEngine) LocalPalette.current.accent.copy(alpha = 0.30f) else Color(0x160FFFFFF),
                        tween(230), label = "settings-engine-surface"
                    )
                    val engineBorder by animateColorAsState(
                        if (selectedEngine) LocalPalette.current.accentBright.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.18f),
                        tween(230), label = "settings-engine-border"
                    )
                    val engineGlassState = LocalLiquidGlassState.current
                    val engineGlassId = remember(engine) { Any() }
                    Surface(
                        modifier = Modifier.weight(1f).graphicsLayer { scaleX = engineScale; scaleY = engineScale }
                            .then(if (!LocalClay.current && engineGlassState != null) Modifier.liquidGlass(engineGlassState, engineGlassId, radius = 12.dp, selected = selectedEngine, raise = 2.dp) else Modifier)
                            .clickable {
                                onSettingsEngineChange(engine)
                                if (engine != "V2RAY") onProtocolChange(TunnelProtocol.valueOf(engine))
                            },
                        color = engineSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, engineBorder)
                    ) {
                        Text(label, modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                            color = if (selectedEngine) LocalPalette.current.accentBright else clayAwareMuted(),
                            maxLines = 1, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (fa) "DNS اختصاصی" else "CUSTOM DNS", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(if (fa) "چند DNS را با ویرگول جدا کن؛ خالی = DNS کانفیگ." else "Separate multiple DNS addresses with commas. Blank keeps the profile DNS.", color = clayAwareMuted(), fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = dns,
                onValueChange = { dns = it; prefs.edit().putString("dns_$key", it).apply() },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("1.1.1.1, 1.0.0.1") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LocalPalette.current.accent,
                    unfocusedBorderColor = if (LocalClay.current) clayMuted().copy(alpha = 0.48f) else Color(0xFF3A3A40),
                    focusedTextColor = clayAwareText(SoftWhite),
                    unfocusedTextColor = clayAwareText(SoftWhite)
                )
            )
            Spacer(Modifier.height(12.dp))
            Text("MTU", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(if (fa) "مقدار مجاز: 576 تا 9000؛ خالی = مقدار کانفیگ." else "Valid range: 576–9000. Blank keeps the profile value.", color = clayAwareMuted(), fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = mtu,
                onValueChange = { value ->
                    val clean = value.filter(Char::isDigit).take(4)
                    mtu = clean
                    prefs.edit().putString("mtu_$key", clean).apply()
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("1420") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = mtu.isNotBlank() && (mtu.toIntOrNull()?.let { it !in 576..9000 } ?: true),
                supportingText = {
                    if (mtu.isNotBlank() && (mtu.toIntOrNull()?.let { it !in 576..9000 } ?: true))
                        Text(if (fa) "MTU باید بین 576 و 9000 باشد." else "Enter a value from 576 to 9000.")
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LocalPalette.current.accent,
                    unfocusedBorderColor = if (LocalClay.current) clayMuted().copy(alpha = 0.48f) else Color(0xFF3A3A40),
                    focusedTextColor = clayAwareText(SoftWhite),
                    unfocusedTextColor = clayAwareText(SoftWhite)
                )
            )
        }

        if (key == "OPENVPN") {
            var ipv6Enabled by remember(key) { mutableStateOf(prefs.getBoolean("openvpn_ipv6", true)) }
            var redirectGateway by remember(key) { mutableStateOf(prefs.getBoolean("openvpn_redirect_gateway", true)) }
            var blockOutsideDns by remember(key) { mutableStateOf(prefs.getBoolean("openvpn_block_outside_dns", true)) }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(if (fa) "تنظیمات اختصاصی OpenVPN" else "OPENVPN ADVANCED", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(if (fa) "این گزینه‌ها فقط برای پروفایل‌های OpenVPN ذخیره می‌شوند." else "These options apply only to OpenVPN profiles.", color = clayAwareMuted(), fontSize = 11.sp)
                listOf(
                    Triple(if (fa) "پشتیبانی IPv6" else "Enable IPv6", ipv6Enabled, { value: Boolean -> ipv6Enabled = value; prefs.edit().putBoolean("openvpn_ipv6", value).apply() }),
                    Triple(if (fa) "استفاده از مسیر پیش‌فرض VPN" else "Redirect default gateway", redirectGateway, { value: Boolean -> redirectGateway = value; prefs.edit().putBoolean("openvpn_redirect_gateway", value).apply() }),
                    Triple(if (fa) "جلوگیری از نشت DNS" else "Block DNS outside tunnel", blockOutsideDns, { value: Boolean -> blockOutsideDns = value; prefs.edit().putBoolean("openvpn_block_outside_dns", value).apply() })
                ).forEach { (label, checked, onChange) ->
                    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = clayAwareText(SoftWhite), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Switch(checked = checked, onCheckedChange = onChange)
                    }
                }
            }
        }

        var tunnelAppsExpanded by rememberSaveable { mutableStateOf(false) }
        GlassCard(Modifier.fillMaxWidth().clickable { tunnelAppsExpanded = !tunnelAppsExpanded }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (fa) "مسیریابی برنامه‌ها" else "APP-BASED ROUTING", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (fa) "تعیین کن کدام برنامه‌ها از VPN استفاده کنند." else "Choose which installed apps use the VPN tunnel.", color = clayAwareMuted(), fontSize = 11.sp)
                }
                Icon(if (tunnelAppsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = LocalPalette.current.accent)
            }
            AnimatedVisibility(visible = tunnelAppsExpanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(
                    "all" to if (fa) "همه برنامه‌ها از VPN" else "All apps use VPN",
                    "include" to if (fa) "فقط برنامه‌های انتخاب‌شده" else "Only selected apps",
                    "exclude" to if (fa) "همه به‌جز انتخاب‌شده‌ها" else "All except selected"
                ).forEach { (mode, label) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            appMode = mode
                            prefs.edit().putString("app_mode_$key", mode).apply()
                        }.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = appMode == mode,
                            onClick = { appMode = mode; prefs.edit().putString("app_mode_$key", mode).apply() },
                            colors = RadioButtonDefaults.colors(selectedColor = LocalPalette.current.accent)
                        )
                        Text(label, color = if (appMode == mode) clayAwareText(SoftWhite) else clayAwareMuted(), fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (fa) "جستجوی برنامه..." else "Search apps...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LocalPalette.current.accent,
                    unfocusedBorderColor = if (LocalClay.current) clayMuted().copy(alpha = 0.48f) else Color(0xFF3A3A40),
                    focusedTextColor = clayAwareText(SoftWhite),
                    unfocusedTextColor = clayAwareText(SoftWhite)
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(if (fa) "${selectedApps.size} برنامه انتخاب شده" else "${selectedApps.size} apps selected", color = clayReadableAccent(LocalPalette.current.accent), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            val filteredApps = remember(installedApps, search) {
                installedApps.filter { it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true) }
            }
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            val updated = selectedApps.toMutableSet()
                            if (!updated.add(app.packageName)) updated.remove(app.packageName)
                            selectedApps = updated
                            prefs.edit().putStringSet("apps_$key", updated).apply()
                        }.padding(vertical = 5.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = app.packageName in selectedApps,
                            onCheckedChange = { checked ->
                                val updated = selectedApps.toMutableSet()
                                if (checked) updated.add(app.packageName) else updated.remove(app.packageName)
                                selectedApps = updated
                                prefs.edit().putStringSet("apps_$key", updated).apply()
                            },
                            colors = CheckboxDefaults.colors(checkedColor = LocalPalette.current.accent)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(app.label, color = clayAwareText(SoftWhite), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, color = clayAwareMuted(), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            }
        }
    }
}

}

// ─── Minimal design system ──────────────────────────────────────────────────
@Composable
private fun ClayPageHeader(title: String, connected: Boolean, connectedSeconds: Long) {
    Row(
        Modifier.fillMaxWidth().height(64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = clayAwareText(Color.White), fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.35).sp)
            if (title != "HPTunnel") Text("HPTunnel", color = clayAwareMuted(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(
            Modifier.claySurface(RoundedCornerShape(18.dp), color = clayRaisedColor(), depth = 6.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (connected) Color(0xFF31B879) else clayMuted()))
            Spacer(Modifier.width(8.dp))
            Text(
                if (connected) formatDuration(connectedSeconds) else "Offline",
                color = clayAwareText(Color.White),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (connected) FontFamily.Monospace else FontFamily.Default
            )
        }
    }
}

@Composable
private fun MinimalHeader(connected: Boolean, connectedSeconds: Long) {
    val liquidGlassState = LocalLiquidGlassState.current
    val statusGlassId = remember { Any() }
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("HPTunnel", color = clayAwareText(Color(0xFFF4F4F8)), fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.weight(1f))
        Surface(color = if (LocalClay.current) Color.Transparent else Color(0xFF1F2025), shape = RoundedCornerShape(50), border = if (LocalClay.current) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E2E32)), modifier = if (LocalClay.current) Modifier.claySurface(RoundedCornerShape(18.dp), depth = 6.dp) else if (liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, statusGlassId, radius = 25.dp) else Modifier) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (connected) themed(Color(0xFF22D3EE), LocalPalette.current.accent) else themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0))))
                Spacer(Modifier.width(7.dp))
                Text(if (connected) formatDuration(connectedSeconds) else "Offline", color = clayAwareText(Color(0xFFF4F4F8)), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = if (connected) FontFamily.Monospace else FontFamily.Default)
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun BoltGlyph(fill: Float, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier) {
        val bolt = Path().apply {
            moveTo(size.width * 0.56f, 0f)
            lineTo(size.width * 0.18f, size.height * 0.53f)
            lineTo(size.width * 0.43f, size.height * 0.53f)
            lineTo(size.width * 0.29f, size.height)
            lineTo(size.width * 0.78f, size.height * 0.36f)
            lineTo(size.width * 0.53f, size.height * 0.36f)
            close()
        }
        drawPath(bolt, Color(0xFF9299A5).copy(alpha = if (fill <= 0.001f) 1f else 0.22f))
        val amount = fill.coerceIn(0f, 1f)
        if (amount > 0f) {
            clipPath(bolt) {
                val top = size.height * (1f - amount)
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(palette.accentBright, palette.accent, palette.accentDeep),
                        startY = top,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, size.height * amount)
                )
            }
        }
    }
}

@Composable
private fun MinimalArrowGlyph(fill: Float, modifier: Modifier = Modifier, tint: Color) {
    Canvas(modifier) {
        val arrow = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.43f)
            lineTo(size.width * 0.62f, size.height * 0.43f)
            lineTo(size.width * 0.62f, size.height * 0.16f)
            lineTo(size.width * 0.94f, size.height * 0.50f)
            lineTo(size.width * 0.62f, size.height * 0.84f)
            lineTo(size.width * 0.62f, size.height * 0.57f)
            lineTo(size.width * 0.12f, size.height * 0.57f)
            close()
        }
        drawPath(arrow, color = Color(0xFF071018).copy(alpha = 0.92f))
        if (fill > 0f) {
            clipPath(arrow) {
                val fillWidth = size.width * fill.coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.horizontalGradient(listOf(tint.copy(alpha = 0.55f), tint, Color.White.copy(alpha = 0.95f))),
                    size = Size(fillWidth, size.height)
                )
            }
        }
    }
}

@Composable
private fun MinimalHomeScreen(
    s: Strings, connected: Boolean, server: ServerConfig?, protocol: TunnelProtocol,
    engineKey: String, onEngineChange: (String) -> Unit,
    onProtocolChange: (TunnelProtocol) -> Unit, message: String,
    download: Double, upload: Double, received: Long, sent: Long,
    onToggle: () -> Unit, onChooseServer: () -> Unit
) {
    val palette = LocalPalette.current
    val darkGlass = LocalDarkGlass.current
    val motion = LocalDarkGlassMotion.current
    val orbitTransition = rememberInfiniteTransition(label = "dark-glass-core")
    val orbitAngle by orbitTransition.animateFloat(initialValue = 0f, targetValue = 360f, animationSpec = infiniteRepeatable(tween((12000 / motion.coerceAtLeast(0.15f)).toInt(), easing = LinearEasing)), label = "dark-glass-orbit")
    val energyPulse by orbitTransition.animateFloat(initialValue = 0.86f, targetValue = 1.08f, animationSpec = infiniteRepeatable(tween((2200 / motion.coerceAtLeast(0.15f)).toInt(), easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse), label = "dark-glass-energy")
    val arrowFill by animateFloatAsState(targetValue = if (connected) 1f else 0f, animationSpec = tween(290, easing = FastOutSlowInEasing), label = "minimal-arrow-fill")
    val pulse by animateFloatAsState(targetValue = if (connected && arrowFill >= 0.99f) 1.02f else 1f, animationSpec = tween(900, easing = FastOutSlowInEasing), label = "minimal-ring-pulse")
    val statusGlassState = LocalLiquidGlassState.current
    val statusGlassId = remember { Any() }
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = if (LocalClay.current) Color.Transparent else if (connected) palette.accent.copy(alpha = 0.22f) else Color(0xFF1F2025), shape = RoundedCornerShape(50), modifier = if (LocalClay.current) Modifier.claySurface(RoundedCornerShape(20.dp), pressed = connected, depth = 7.dp) else if (statusGlassState != null) Modifier.liquidGlass(statusGlassState, statusGlassId, radius = 25.dp, selected = connected) else Modifier) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (connected) palette.accent else themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0))))
                Spacer(Modifier.width(9.dp))
                Text(if (connected) s.protectedStatus else s.readyToConnect, color = if (connected) clayReadableAccent(palette.accent) else themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Box(Modifier.size(190.dp).graphicsLayer { scaleX = pulse * if (darkGlass) energyPulse else 1f; scaleY = pulse * if (darkGlass) energyPulse else 1f }, contentAlignment = Alignment.Center) {
            val clay = LocalClay.current
            val clayColor = clayBase(palette.accent)
            if (clay) {
                // Soft raised clay disc — neumorphic core of the home screen
                Box(
                    Modifier
                        .size(168.dp)
                        .claySurface(CircleShape, color = clayColor, pressed = connected, depth = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle inner ring tinted with accent
                    Box(
                        Modifier
                            .size(148.dp)
                            .border(
                                1.2.dp,
                                Brush.linearGradient(
                                    listOf(
                                        palette.accent.copy(alpha = 0.35f),
                                        Color.Transparent,
                                        palette.accentDeep.copy(alpha = 0.28f)
                                    )
                                ),
                                CircleShape
                            )
                    )
                    BoltGlyph(fill = arrowFill, modifier = Modifier.size(72.dp))
                }
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    if (darkGlass) {
                        drawCircle(brush = Brush.radialGradient(listOf(palette.accent.copy(alpha = 0.34f), palette.accentDeep.copy(alpha = 0.12f), Color.Transparent), center, size.minDimension * 0.49f), radius = size.minDimension * 0.49f)
                        drawCircle(color = palette.accent.copy(alpha = 0.12f), radius = size.minDimension * 0.43f, style = Stroke(width = 1.dp.toPx()))
                        drawCircle(color = palette.accentBright.copy(alpha = 0.20f), radius = size.minDimension * 0.36f, style = Stroke(width = 1.dp.toPx()))
                        val orbitRadius = size.minDimension * 0.43f
                        repeat(3) { index ->
                            val angle = Math.toRadians((orbitAngle + index * 120f).toDouble())
                            val point = Offset(center.x + kotlin.math.cos(angle).toFloat() * orbitRadius, center.y + kotlin.math.sin(angle).toFloat() * orbitRadius)
                            drawCircle(color = palette.accentBright.copy(alpha = 0.88f), radius = (3.2f + index * 0.7f).dp.toPx(), center = point)
                            drawCircle(color = palette.accent.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = point)
                        }
                    }
                    drawCircle(brush = Brush.sweepGradient(listOf(palette.accent, palette.accentDeep, palette.accentBright, palette.accent)), style = Stroke(width = if (darkGlass) 5.dp.toPx() else 7.dp.toPx()), radius = size.minDimension / 2f - 5.dp.toPx())
                    drawCircle(color = if (darkGlass) Color(0xFF091525) else Color(0xFF0B0C12), radius = size.minDimension / 2f - 12.dp.toPx())
                }
                BoltGlyph(fill = arrowFill, modifier = Modifier.size(if (darkGlass) 82.dp else 76.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(if (connected) s.connected else s.connect, color = Color(0xFFF4F4F8), fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(if (connected) s.tapToDisconnect else s.tapToConnect, color = themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        InteractiveConnectButton(label = if (connected) s.connected else s.connect, connected = connected, accent = palette.accent, accentBright = palette.accentBright, accentDeep = palette.accentDeep, onClick = onToggle)
        if (message.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = if (connected) clayReadableAccent(palette.accent) else themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 18.dp))
        }
        Spacer(Modifier.height(24.dp))
        GlassCard(Modifier.fillMaxWidth().clickable { onChooseServer() }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .then(
                            if (LocalClay.current) Modifier.claySurface(RoundedCornerShape(16.dp), depth = 5.dp)
                            else Modifier.clip(RoundedCornerShape(16.dp)).background(themed(Color(0xFF202126)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = palette.accent, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(server?.name ?: s.noServerSelected, color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(server?.endpoint ?: s.chooseOrImport, color = themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("›", color = palette.accent, fontSize = 28.sp, fontWeight = FontWeight.Light)
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.download, color = themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(String.format("%.1f Mbps", download), color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.upload, color = themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(String.format("%.1f Mbps", upload), color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.total, color = themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatBytes(received + sent), color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

    }
}


@Composable
private fun InteractiveConnectButton(
    label: String,
    connected: Boolean,
    accent: Color,
    accentBright: Color,
    accentDeep: Color,
    onClick: () -> Unit
) {
    val clay = LocalClay.current
    val liquidGlassState = LocalLiquidGlassState.current
    val liquidGlassId = remember { Any() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val transition = rememberInfiniteTransition(label = "interactive-connect-button")
    val shine by transition.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "connect-button-shine"
    )
    val glow by animateFloatAsState(
        targetValue = if (connected) 0.42f else 0.22f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "connect-button-glow"
    )
    val scale by animateFloatAsState(
        targetValue = if (connected || pressed) 0.985f else 1f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "connect-button-state-scale"
    )
    if (clay) {
        // Soft raised clay pill — neumorphic primary action
        val surfaceColor = if (connected) accent else clayBase(accent)
        val labelColor = if (connected || accent.luminance() > 0.35f) Color(0xFF15151A) else Color.White
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 42.dp)
                .height(58.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .claySurface(
                    shape = RoundedCornerShape(22.dp),
                    color = surfaceColor,
                    pressed = connected || pressed,
                    depth = 12.dp
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    label,
                    color = labelColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.width(10.dp))
                Text(if (connected) "Ⅱ" else "⏻", color = labelColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 42.dp)
            .height(58.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, liquidGlassId, radius = 20.dp, pressed = pressed) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    if (connected) listOf(Color(0xFF163A45), accentDeep, Color(0xFF102B3A))
                    else listOf(accentBright, accent, accentDeep)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.34f)
                    .graphicsLayer { translationX = size.width * shine }
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.20f + glow * 0.25f), Color.Transparent)
                        )
                    )
            )
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    label,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.width(10.dp))
                Text(if (connected) "Ⅱ" else "⏻", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MinimalQuickTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = LocalPalette.current.accent
    GlassCard(modifier.clickable { onClick() }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = Color(0xFFF4F4F8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MinimalNavigation(s: Strings, tab: Tab, connected: Boolean, onTab: (Tab) -> Unit, onConnect: () -> Unit) {
    if (LocalClay.current) {
        ClayNav(
            selected = when (tab) { Tab.HOME -> "home"; Tab.SETTINGS -> "settings"; else -> "home" },
            connected = connected,
            onHome = { onTab(Tab.HOME) },
            onSettings = { onTab(Tab.SETTINGS) },
            onConnect = onConnect
        )
        return
    }
    val palette = LocalPalette.current
    val darkGlass = LocalDarkGlass.current
    val liquidGlassState = LocalLiquidGlassState.current
    val liquidGlassNavId = remember { Any() }
    val connectGlassId = remember { Any() }
    val navArrowFill by animateFloatAsState(targetValue = if (connected) 1f else 0f, animationSpec = tween(290, easing = FastOutSlowInEasing), label = "minimal-nav-arrow-fill")
    val clay = LocalClay.current
    Surface(color = if (clay) Color.Transparent else if (darkGlass) Color(0xA6102034) else Color(0xC9121214), shape = RoundedCornerShape(if (clay) 24.dp else 26.dp), border = if (clay) null else androidx.compose.foundation.BorderStroke(1.dp, palette.accent.copy(alpha = if (darkGlass) 0.62f else 0.28f)), modifier = Modifier.fillMaxWidth().height(76.dp)
        .then(if (liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, liquidGlassNavId, radius = 26.dp) else Modifier)
        .then(if (clay) Modifier.claySurface(RoundedCornerShape(24.dp), depth = 11.dp) else Modifier)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            MinimalNavItem(s.navHome, Icons.Default.Home, tab == Tab.HOME, Modifier.weight(1f)) { onTab(Tab.HOME) }
            MinimalNavItem(s.navServers, Icons.Default.Storage, tab == Tab.SERVERS, Modifier.weight(1f)) { onTab(Tab.SERVERS) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (clay) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .claySurface(CircleShape, color = if (connected) palette.accent else clayBase(palette.accent), pressed = connected, depth = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BoltGlyph(fill = navArrowFill, modifier = Modifier.size(28.dp))
                    }
                } else {
                    Box(
                        Modifier.size(58.dp)
                            .then(if (liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, connectGlassId, radius = 29.dp, selected = connected, pressed = connected, raise = 4.dp) else Modifier)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(palette.accentBright, palette.accentDeep, palette.accent)))
                            .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (darkGlass) Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent))))
                        BoltGlyph(fill = navArrowFill, modifier = Modifier.size(30.dp))
                    }
                }
            }
            MinimalNavItem(s.navSettings, Icons.Default.Settings, tab == Tab.SETTINGS, Modifier.weight(1f)) { onTab(Tab.SETTINGS) }
        }
    }
}

@Composable
private fun ClayServersNavigation(
    connected: Boolean,
    selectedTab: Tab,
    onHome: () -> Unit,
    onSettings: () -> Unit,
    onConnect: () -> Unit
) {
    val accent = LocalClayColors.current.accent
    val raised = clayRaisedColor()
    Row(
        Modifier.fillMaxWidth().height(78.dp)
            .claySurface(RoundedCornerShape(28.dp), raised, depth = 13.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onHome).padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Home, contentDescription = "Home", tint = if (selectedTab == Tab.HOME) accent else clayMuted(), modifier = Modifier.size(21.dp))
            Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "خانه" else "Home", color = if (selectedTab == Tab.HOME) clayReadableAccent(accent) else clayMuted(), fontSize = 10.sp)
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                .background(accent.copy(alpha = 0.16f))
                .padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Storage, contentDescription = "Servers", tint = accent, modifier = Modifier.size(22.dp))
            Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "سرورها" else "Servers", color = clayReadableAccent(accent), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(58.dp).claySurface(CircleShape, color = if (connected) accent else raised, pressed = connected, depth = 9.dp)
                    .clickable(onClick = onConnect),
                contentAlignment = Alignment.Center
            ) { BoltGlyph(fill = if (connected) 1f else 0f, modifier = Modifier.size(29.dp)) }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp))
                .then(if (selectedTab == Tab.SETTINGS) Modifier.background(accent.copy(alpha = 0.16f)) else Modifier)
                .clickable(onClick = onSettings).padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = if (selectedTab == Tab.SETTINGS) accent else clayMuted(), modifier = Modifier.size(21.dp))
            Text(if (LocalLayoutDirection.current == LayoutDirection.Rtl) "تنظیمات" else "Settings", color = if (selectedTab == Tab.SETTINGS) clayReadableAccent(accent) else clayMuted(), fontSize = 10.sp)
        }
    }
}

@Composable
private fun MinimalNavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = LocalPalette.current.accent
    val liquidGlassState = LocalLiquidGlassState.current
    val glassId = remember(label) { Any() }
    Column(
        modifier.fillMaxWidth()
            .then(if (!LocalClay.current && liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, glassId, radius = 16.dp, selected = selected, raise = 2.dp) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) accent else themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (selected) accent else themed(Color(0xFF9AA0B4), Color(0xFFD8CDD0)), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ─── Shared components ─────────────────────────────────────────────────────
@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier = Modifier, fitValue: Boolean = false) {
    GlassCard(modifier) {
        Text(
            label,
            color = clayAwareMuted(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        Spacer(Modifier.height(6.dp))
        if (fitValue) {
            FitValueText(value)
        } else {
            Text(
                value,
                color = clayAwareText(SoftWhite),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (unit.isNotBlank()) {
            Text(unit, color = clayReadableAccent(LocalPalette.current.accent), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/**
 * Shows the whole value (e.g. a public IP) instead of cutting it with "…".
 * The text shrinks from 17sp down to 12sp on one line; if it still doesn't fit
 * (long IPv6 addresses) it is allowed to wrap onto a second line and may shrink to 10sp.
 */
@Composable
private fun FitValueText(value: String) {
    var sizeSp by remember(value) { mutableStateOf(17f) }
    val twoLines = sizeSp <= 12f
    Text(
        value,
        color = clayAwareText(SoftWhite),
        fontWeight = FontWeight.ExtraBold,
        fontSize = sizeSp.sp,
        maxLines = if (twoLines) 2 else 1,
        softWrap = twoLines,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && sizeSp > 10f) sizeSp -= 1f
        }
    )
}

/** HH:MM:SS (hours grow past two digits only after 99h). */
@Composable
private fun DarkGlassAtmosphere(modifier: Modifier = Modifier, intensity: Float) {
    val transition = rememberInfiniteTransition(label = "dark-glass-atmosphere")
    val drift by transition.animateFloat(initialValue = -0.10f, targetValue = 0.10f, animationSpec = infiniteRepeatable(tween((9000 / intensity.coerceAtLeast(0.15f)).toInt(), easing = LinearEasing), repeatMode = RepeatMode.Reverse), label = "ambient-drift")
    val breathe by transition.animateFloat(initialValue = 0.58f, targetValue = 1f, animationSpec = infiniteRepeatable(tween((4200 / intensity.coerceAtLeast(0.15f)).toInt(), easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse), label = "ambient-breathe")
    Canvas(modifier) {
        val alpha = intensity.coerceIn(0.15f, 1f)
        drawCircle(brush = Brush.radialGradient(listOf(Color(0xFF1476C8).copy(alpha = 0.22f * breathe * alpha), Color.Transparent), center = Offset(size.width * (0.18f + drift), size.height * 0.18f), radius = size.minDimension * 0.72f), radius = size.minDimension * 0.72f, center = Offset(size.width * (0.18f + drift), size.height * 0.18f))
        drawCircle(brush = Brush.radialGradient(listOf(Color(0xFF3155A8).copy(alpha = 0.15f * (1f - drift) * alpha), Color.Transparent), center = Offset(size.width * 0.88f, size.height * 0.58f), radius = size.minDimension * 0.66f), radius = size.minDimension * 0.66f, center = Offset(size.width * 0.88f, size.height * 0.58f))
        repeat(22) { index ->
            val x = ((index * 73 + 31) % 997) / 997f * size.width
            val y = ((index * 137 + 79) % 991) / 991f * size.height
            val twinkle = 0.16f + 0.22f * ((index % 4) / 3f) * breathe
            drawCircle(Color(0xFF9AD9FF).copy(alpha = twinkle * alpha), radius = (1.0f + (index % 3) * 0.45f).dp.toPx(), center = Offset(x, y))
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val t = totalSeconds.coerceAtLeast(0L)
    return String.format(java.util.Locale.US, "%02d:%02d:%02d", t / 3600, (t % 3600) / 60, t % 60)
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(java.util.Locale.US, "%.2f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> String.format(java.util.Locale.US, "%.2f MB", bytes / 1_000_000.0)
    bytes >= 1_000 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1_000.0)
    else -> "$bytes B"
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val style = LocalGlassStyle.current
    val accent = LocalPalette.current.accent
    val tokens = tokensFor(style, accent, LocalGlassIntensity.current)
    val minimal = LocalMinimalDesign.current
    val darkGlass = LocalDarkGlass.current
    val shape = RoundedCornerShape(if (minimal) 28.dp else tokens.corner)
    if (LocalClay.current) {
        Column(modifier.claySurface(RoundedCornerShape(22.dp), depth = 9.dp).padding(16.dp), content = content)
        return
    }
    val liquidGlassState = LocalLiquidGlassState.current
    val liquidGlassId = remember { Any() }
    val liquidGlassModifier = if (liquidGlassState != null) {
        Modifier.liquidGlass(liquidGlassState, liquidGlassId, radius = if (minimal) 28.dp else tokens.corner)
    } else Modifier
    Box(
        modifier.then(liquidGlassModifier).then(
            if (darkGlass) Modifier
                .hazeEffect(state = LocalHazeState.current) {
                    // Haze 1.x background blur API; translucent tint follows
                    // the active user palette while preserving the source colors.
                    blurRadius = 18.dp
                    tints = listOf(HazeTint(accent.copy(alpha = 0.13f)))
                    noiseFactor = 0.035f
                }
                .shadow(18.dp, shape, clip = false, ambientColor = accent.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.55f))
            else Modifier
        ).clip(shape).then(
            when {
                darkGlass -> {
                    val gloss = LocalDarkGlassGloss.current.coerceIn(0f, 1f)
                    Modifier
                        // Lower opacity lets the atmospheric layers show through;
                        // the card reads as glass instead of a glowing opaque tile.
                        .background(Brush.linearGradient(listOf(
                            Color.White.copy(alpha = 0.08f + 0.05f * gloss),
                            Color(0xFF10243D).copy(alpha = 0.22f + 0.10f * gloss),
                            accent.copy(alpha = 0.08f + 0.10f * gloss)
                        )))
                        .border((0.8f + 0.8f * gloss).dp, Brush.linearGradient(listOf(
                            Color.White.copy(alpha = 0.30f + 0.45f * gloss),
                            accent.copy(alpha = 0.12f + 0.22f * gloss),
                            Color.White.copy(alpha = 0.16f + 0.36f * gloss)
                        )), shape)
                }
                minimal -> Modifier.background(Brush.linearGradient(listOf(Color(0x421A2636), Color(0x30101828), accent.copy(alpha = 0.045f)))).border(0.8.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), accent.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f))), shape)
                else -> Modifier.background(Brush.linearGradient(listOf(tokens.cardTop, tokens.cardBottom, accent.copy(alpha = 0.10f)))).border(tokens.cardBorderWidth, tokens.cardBorder, shape)
            }
        )
    ) {
        if (darkGlass) {
            val gloss = LocalDarkGlassGloss.current.coerceIn(0f, 1f)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.045f + 0.22f * gloss),
                Color.White.copy(alpha = 0.012f + 0.045f * gloss),
                Color.Transparent,
                accent.copy(alpha = 0.035f + 0.09f * gloss)
            ))))
            // Broad, soft specular reflection and a cool refracted edge tint.
            Box(Modifier.matchParentSize().background(Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.10f + 0.10f * gloss),
                    0.48f to LocalPalette.current.accentBright.copy(alpha = 0.045f + 0.045f * gloss),
                    1.0f to Color.Transparent
                ),
                center = Offset(0.12f, 0.02f),
                radius = 620f
            )))
            Box(Modifier.matchParentSize().border(
                1.dp,
                Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.20f + 0.18f * gloss),
                    Color.Transparent,
                    accent.copy(alpha = 0.10f + 0.12f * gloss)
                )),
                shape
            ))
            Box(Modifier.fillMaxWidth().height((0.5f + 1.2f * gloss).dp).background(Brush.horizontalGradient(listOf(
                Color.Transparent, Color.White.copy(alpha = 0.10f + 0.58f * gloss), Color.Transparent
            ))))
            if (gloss > 0.05f) {
                Box(Modifier.fillMaxWidth(0.72f).height((10f + 18f * gloss).dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.025f + 0.11f * gloss), Color.Transparent))))
            }
            // Static specular sheen keeps large server lists GPU-light; the animated
            // hero sphere carries the continuous reflection motion for this theme.
            Box(
                Modifier.matchParentSize().background(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.025f + 0.055f * gloss), accent.copy(alpha = 0.02f), Color.Transparent),
                        start = Offset(x = 0f, y = 0f),
                        end = Offset(x = 720f, y = 460f)
                    )
                )
            )
        }
        if (!minimal) {
            if (style == GlassStyle.GLASSY) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.08f + 0.32f * LocalGlassIntensity.current),
                    accent.copy(alpha = 0.04f + 0.08f * LocalGlassIntensity.current),
                    Color.Transparent,
                    accent.copy(alpha = 0.05f + 0.13f * LocalGlassIntensity.current)
                ))))
            } else {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.10f), Color.Transparent))))
            }
        }
        // Avoid relaying out every card through animateContentSize during frequent
        // state updates (traffic counters, ping status and selection changes).
        Column(Modifier.padding(16.dp), content = content)
    }
}
@Composable
private fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = tokensFor(LocalGlassStyle.current, LocalPalette.current.accent, LocalGlassIntensity.current)
    val buttonInteraction = remember { MutableInteractionSource() }
    val buttonPressed by buttonInteraction.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (enabled && buttonPressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
        label = "button-press-scale"
    )
    val bg by animateColorAsState(
        targetValue = if (enabled) LocalPalette.current.accent.copy(alpha = tokens.buttonBgAlpha) else Color(0x22FFFFFF),
        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
        label = "btn-bg"
    )
    val border by animateColorAsState(
        targetValue = if (enabled)
            LocalPalette.current.accent.copy(alpha = tokens.buttonBorderAlpha)
        else GlassBorder,
        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
        label = "btn-border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) LocalPalette.current.accentBright else Muted,
        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
        label = "btn-content"
    )
    val liquidGlassState = LocalLiquidGlassState.current
    val liquidGlassId = remember { Any() }
    val liquidGlassModifier = if (!LocalClay.current && liquidGlassState != null) {
        Modifier.liquidGlass(liquidGlassState, liquidGlassId, radius = 16.dp, pressed = buttonPressed)
    } else Modifier
    Box(
        modifier
            .then(liquidGlassModifier)
            .graphicsLayer { scaleX = buttonScale; scaleY = buttonScale }
            .then(
                if (LocalClay.current) Modifier.claySurface(
                    RoundedCornerShape(18.dp),
                    if (enabled) LocalPalette.current.accent else clayBase(LocalPalette.current.accent),
                    pressed = buttonPressed || !enabled,
                    depth = 8.dp
                )
                else Modifier.clip(RoundedCornerShape(16.dp)).background(bg).border(1.dp, border, RoundedCornerShape(16.dp))
            )
            .clickable(
                interactionSource = buttonInteraction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val clayContent = if (LocalPalette.current.accent.luminance() > 0.3f) Color(0xFF15151A) else Color.White
        CompositionLocalProvider(LocalContentColor provides if (LocalClay.current && enabled) clayContent else contentColor) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

@Composable
private fun FloatingNavigation(s: Strings, tab: Tab, onTab: (Tab) -> Unit) {
    val tokens = tokensFor(LocalGlassStyle.current, LocalPalette.current.accent, LocalGlassIntensity.current)
    val barShape = RoundedCornerShape(50)
    val liquidGlassState = LocalLiquidGlassState.current
    val liquidGlassId = remember { Any() }
    Box(
        Modifier
            .fillMaxWidth(0.92f)
            .heightIn(min = 66.dp)
            .clip(barShape)
            // Preserve Clay's original opaque navigation; glass themes keep the backdrop visible.
            .background(
                if (LocalClay.current) {
                    Brush.verticalGradient(listOf(Color(0xF21A2636), Color(0xF50D1726), Color(0xF7101D2D)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xA21A2636), Color(0x86101D2D), Color(0x78101D2D)))
                }
            )
            .border(1.25.dp, tokens.navBorder.copy(alpha = 0.72f), barShape)
            .then(if (!LocalClay.current && liquidGlassState != null) Modifier.liquidGlass(liquidGlassState, liquidGlassId, radius = 50.dp) else Modifier)
    ) {
        // Restrained glass highlight on top of the dark, text-blocking surface.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f),
                            LocalPalette.current.accent.copy(alpha = 0.035f),
                            Color.Transparent
                        )
                    )
                )
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(s.navHome, Icons.Default.Home, tab == Tab.HOME) { onTab(Tab.HOME) }
            NavItem(s.navServers, Icons.Default.Storage, tab == Tab.SERVERS) { onTab(Tab.SERVERS) }
            NavItem(s.navSettings, Icons.Default.Settings, tab == Tab.SETTINGS) { onTab(Tab.SETTINGS) }
        }
    }
}

@Composable
private fun NavItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val navInteraction = remember { MutableInteractionSource() }
    val navGlassState = LocalLiquidGlassState.current
    val navGlassId = remember(label) { Any() }
    val navPressed by navInteraction.collectIsPressedAsState()
    val navScale by animateFloatAsState(
        targetValue = if (navPressed) 0.98f else if (selected) 1.015f else 1f,
        animationSpec = tween(durationMillis = 95, easing = FastOutSlowInEasing),
        label = "nav-press-scale"
    )
    val capsuleColor by animateColorAsState(
        targetValue = if (selected) LocalPalette.current.accent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
        label = "nav-capsule"
    )
    val iconSize by animateDpAsState(
        targetValue = if (selected) 24.dp else 22.dp,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "nav-icon-size"
    )

    Column(
        Modifier
            .graphicsLayer { scaleX = navScale; scaleY = navScale }
            .then(if (!LocalClay.current && navGlassState != null) Modifier.liquidGlass(navGlassState, navGlassId, radius = 15.dp, selected = selected, pressed = navPressed, raise = 2.dp) else Modifier)
            .clip(RoundedCornerShape(15.dp))
            .background(capsuleColor)
            .clickable(
                interactionSource = navInteraction,
                indication = null
            ) { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) LocalPalette.current.accentBright else SoftWhite.copy(alpha = 0.88f),
            modifier = Modifier.size(iconSize)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            color = if (selected) LocalPalette.current.accentBright else SoftWhite.copy(alpha = 0.9f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}