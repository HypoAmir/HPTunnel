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
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import android.content.Intent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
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
import com.hptunnel.vpn.StoredProfile
import com.hptunnel.vpn.OpenVpnProfile
import com.hptunnel.vpn.TunnelProtocol
import com.hptunnel.vpn.DiagnosticsResult
import com.hptunnel.vpn.ProfileComparisonReport
import com.hptunnel.vpn.TunnelOptions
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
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
    AppPalette("lime", Color(0xFFBEF264), Color(0xFFD9F99D), Color(0xFF84CC16))
)

internal val LocalPalette = staticCompositionLocalOf { ThemePresets.first() }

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
    val protocolAuto: String,
    val protocolWg: String,
    val protocolAwg: String,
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
    protocolAuto = "AUTO",
    protocolWg = "WIREGUARD",
    protocolAwg = "AMNEZIAWG",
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
    protocolAuto = "خودکار",
    protocolWg = "وایرگارد",
    protocolAwg = "امنزیا",
    protocolHint = "اگر این پروفایل فقط در اپ Amnezia وصل می‌شود، گزینه امنزیا را انتخاب کن."
)

private fun stringsFor(lang: String) = if (lang == "فارسی") Fa else En

// ─── Root ──────────────────────────────────────────────────────────────────
@Composable
fun HPTunnelApp() {
    val context = LocalContext.current
    val activity = context as? MainActivity
    var tab by remember { mutableStateOf(Tab.HOME) }
    var connected by remember { mutableStateOf(false) }
    // Decrypting saved profiles touches Android Keystore and must never block the UI thread.
    var profiles by remember { mutableStateOf<List<StoredProfile>>(emptyList()) }
    var openVpnProfiles by remember { mutableStateOf<List<OpenVpnProfile>>(emptyList()) }
    var selectedOpenVpnId by remember { mutableStateOf<String?>(null) }
    var importedConfig by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ServerConfig?>(null) }
    var protocolChoice by remember { mutableStateOf(TunnelProtocol.AUTO) }
    val enginePrefs = remember { context.getSharedPreferences("hptunnel_engine_settings", android.content.Context.MODE_PRIVATE) }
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
            Triple(activity?.loadProfiles().orEmpty(), activity?.loadActiveOpenVpnProfile(), activity?.loadOpenVpnProfiles().orEmpty() to activity?.loadConfig().orEmpty())
        }
        profiles = startupData.first
        openVpnProfiles = startupData.third.first
        importedConfig = startupData.second?.config ?: startupData.third.second
        selectedOpenVpnId = startupData.second?.id
        selected = startupData.second?.let { ServerConfig(it.id, it.name, "🔐", "OpenVPN profile", it.config) }
            ?: profiles.firstOrNull { it.config == importedConfig }?.let {
            ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config)
        }
        protocolChoice = if (startupData.second != null) TunnelProtocol.OPENVPN else profiles.firstOrNull { it.id == selected?.id }?.protocolOverride
            ?.let { runCatching { TunnelProtocol.valueOf(it) }.getOrDefault(TunnelProtocol.AUTO) }
            ?: TunnelProtocol.AUTO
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
    var showOpenVpnCredentials by remember { mutableStateOf(false) }
    var openVpnUsername by remember { mutableStateOf("") }
    var openVpnPassword by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("English") }
    val themePrefs = remember { context.getSharedPreferences("hptunnel_theme", android.content.Context.MODE_PRIVATE) }
    var designMode by remember { mutableStateOf(themePrefs.getString("design_mode", "original") == "minimal") }
    var designSwitchLoading by remember { mutableStateOf(false) }
    var themeId by remember { mutableStateOf(themePrefs.getString("theme_id", "ice") ?: "ice") }
    var glassStyle by remember {
        mutableStateOf(
            if ((themePrefs.getString("glass_style", "matte") ?: "matte") in setOf("glassy", "ios")) GlassStyle.GLASSY else GlassStyle.MATTE
        )
    }
    var glassIntensity by remember {
        mutableStateOf(themePrefs.getInt("glass_intensity", 72).coerceIn(0, 100) / 100f)
    }
    val palette = if (designMode) MinimalPalette else (ThemePresets.firstOrNull { it.id == themeId } ?: ThemePresets.first())
    var diagnostics by remember { mutableStateOf<DiagnosticsResult?>(null) }
    var diagnosticsRunning by remember { mutableStateOf(false) }
    var diagnosticsMessage by remember { mutableStateOf("") }
    var comparisonReport by remember { mutableStateOf<ProfileComparisonReport?>(null) }
    var comparisonRunning by remember { mutableStateOf(false) }
    var pingRunning by remember { mutableStateOf(false) }
    var pingMessage by remember { mutableStateOf("") }
    var comparisonMessage by remember { mutableStateOf("") }

    val s = stringsFor(language)
    val isRtl = language == "فارسی"
    val designScope = rememberCoroutineScope()
    val switchDesign: (Boolean) -> Unit = { target ->
        if (target != designMode && !designSwitchLoading) {
            designScope.launch {
                designSwitchLoading = true
                delay(950)
                themePrefs.edit().putString("design_mode", if (target) "minimal" else "original").apply()
                designMode = target
                tab = Tab.HOME
                designSwitchLoading = false
            }
        }
    }
    val toggleConnection: () -> Unit = {
        if (connected) {
            if (protocolChoice == TunnelProtocol.OPENVPN) {
                activity?.disconnectOpenVpn { result ->
                    result.onSuccess { connected = false; connectionMessage = s.disconnected }
                        .onFailure { connectionMessage = it.message ?: s.disconnectFailed }
                }
            } else activity?.disconnectWireGuard { result ->
                result.onSuccess { connected = false; connectionMessage = s.disconnected }
                    .onFailure { connectionMessage = it.message ?: s.disconnectFailed }
            }
        } else if (protocolChoice == TunnelProtocol.OPENVPN) {
            if (selectedOpenVpnId == null || importedConfig.isBlank()) {
                connectionMessage = if (language == "فارسی") "ابتدا یک پروفایل .ovpn از بخش Import اضافه و انتخاب کن." else "Import and select an .ovpn profile first."
            } else if (Regex("(?im)^\\s*auth-user-pass\\s*$").containsMatchIn(importedConfig)) {
                showOpenVpnCredentials = true
            } else {
                connectionMessage = s.requestingPermission
                activity?.connectOpenVpn(importedConfig, dnsServers = enginePrefs.getString("dns_OPENVPN", "").orEmpty(),
                    mtu = enginePrefs.getString("mtu_OPENVPN", "").orEmpty().toIntOrNull(),
                    ipv6Enabled = enginePrefs.getBoolean("openvpn_ipv6", true),
                    redirectGateway = enginePrefs.getBoolean("openvpn_redirect_gateway", true),
                    blockOutsideDns = enginePrefs.getBoolean("openvpn_block_outside_dns", true)) { result ->
                    result.onSuccess { connected = true; connectionMessage = s.tunnelUp }
                        .onFailure { connected = false; connectionMessage = it.message ?: s.connectionFailed }
                }
            }
        } else if (importedConfig.isBlank()) {
            connectionMessage = s.needConfig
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
                        result.onSuccess {
                            connected = true
                            connectionMessage = s.tunnelUp
                        }.onFailure { err ->
                            connected = false
                            connectionMessage = err.message?.takeIf { it.isNotBlank() } ?: s.connectionFailed
                        }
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

    LaunchedEffect(connected) {
        if (connected) {
            while (true) {
                activity?.readTunnelStats { result ->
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
        delay(SPLASH_MIN_ANIMATION_MS)
        // Keep the splash visible until background profile decryption is complete.
        while (!startupDataLoaded) delay(50)
        splashVisible = false
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalPalette provides palette,
        LocalGlassStyle provides if (designMode) GlassStyle.MATTE else glassStyle,
        LocalGlassIntensity provides if (designMode) 0.12f else glassIntensity,
        LocalMinimalDesign provides designMode
    ) {
        Box(Modifier.fillMaxSize()) {
        // Main app content. The floating capsule keeps its translucent glass finish.
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = SoftWhite
        ) { innerPadding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (LocalMinimalDesign.current) Brush.verticalGradient(listOf(Color(0xFF07080B), Color(0xFF07080B)))
                        else backgroundBrush(LocalGlassStyle.current, LocalPalette.current.accent, LocalGlassIntensity.current)
                    )
                    .padding(innerPadding)
            ) {
                // Soft ambient glow
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-80).dp)
                        .size(280.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(LocalPalette.current.accent.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                )

                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                ) {
                    // The capsule adds 6dp above/below the content, so the spacers shrink by the same
                    // amount (2 + 6 instead of 8 + 12) and everything under the header stays where it was.
                    Spacer(Modifier.height(2.dp))

                    if (!designMode) {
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
                                color = SoftWhite,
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
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .widthIn(min = 116.dp),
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
                                        formatDuration(connectedSeconds),
                                        color = if (connected) LocalPalette.current.accentBright else SoftWhite.copy(alpha = 0.75f),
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
                        MinimalHeader(
                            connected = connected,
                            connectedSeconds = connectedSeconds,
                            onSwitchOriginal = { switchDesign(false) }
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    val scrollState = rememberScrollState()
                    LaunchedEffect(tab) { scrollState.scrollTo(0) }

                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                        ) {
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(170, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(
                                            animationSpec = tween(210, easing = FastOutSlowInEasing),
                                            initialOffsetX = { fullWidth -> fullWidth / 18 }
                                        )) togetherWith
                                        (fadeOut(animationSpec = tween(110)) +
                                            slideOutHorizontally(
                                                animationSpec = tween(150, easing = FastOutSlowInEasing),
                                                targetOffsetX = { fullWidth -> -fullWidth / 24 }
                                            ))
                                },
                                label = "screen-transition"
                            ) { page ->
                            when (page) {
                                Tab.HOME -> HomeScreen(
                                    s = s,
                                    connected = connected,
                                    server = selected,
                                    protocol = protocolChoice,
                                    onProtocolChange = { choice ->
                                        protocolChoice = choice
                                        if (choice != TunnelProtocol.OPENVPN && selectedOpenVpnId != null) {
                                            selectedOpenVpnId = null
                                            activity?.setActiveOpenVpnProfile(null)
                                            selected = null
                                            importedConfig = ""
                                        }
                                        if (selectedOpenVpnId == null) selected?.id?.let { id -> activity?.setProfileProtocol(id, choice) }
                                        profiles = activity?.loadProfiles().orEmpty()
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
                                    onChooseServer = { tab = Tab.SERVERS },
                                    onCheckIp = {
                                        activity?.fetchPublicIp {
                                            it.onSuccess { ip -> publicIp = ip }
                                                .onFailure { publicIp = s.checkFailed }
                                        }
                                    },
                                    onSwitchMinimal = { switchDesign(true) }
                                )

                                Tab.SERVERS -> ServersScreen(
                                    s = s,
                                    profiles = profiles,
                                    openVpnProfiles = openVpnProfiles,
                                    selectedId = selected?.id,
                                    selectedOpenVpnId = selectedOpenVpnId,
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
                                            protocolChoice = runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.AUTO)
                                        }
                                    },
                                    onSelectOpenVpn = { profile ->
                                        selectedOpenVpnId = profile.id
                                        activity?.setActiveOpenVpnProfile(profile.id)
                                        selected = ServerConfig(profile.id, profile.name, "🔐", "OpenVPN profile", profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = TunnelProtocol.OPENVPN
                                    },
                                    onDeleteOpenVpn = { id ->
                                        activity?.deleteOpenVpnProfile(id)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        if (selectedOpenVpnId == id) {
                                            selectedOpenVpnId = null
                                            activity?.setActiveOpenVpnProfile(null)
                                            selected = null
                                            importedConfig = ""
                                            protocolChoice = TunnelProtocol.AUTO
                                        }
                                    },
                                    onSelect = { profile ->
                                        selectedOpenVpnId = null
                                        activity?.setActiveOpenVpnProfile(null)
                                        activity?.setActiveProfile(profile.id)
                                        selected = ServerConfig(profile.id, profile.name, "🔒", profile.endpoint, profile.config)
                                        importedConfig = profile.config
                                        protocolChoice = runCatching { TunnelProtocol.valueOf(profile.protocolOverride) }.getOrDefault(TunnelProtocol.AUTO)
                                    },
                                    onDelete = { id ->
                                        activity?.deleteProfile(id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        if (selected?.id == id) selected = null
                                    }
                                )

                                Tab.IMPORT -> ImportScreen(
                                    s = s,
                                    onOpenVpnConfig = { config, fileName ->
                                        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                        activity?.saveOpenVpnProfile(id, config, fileName)
                                        activity?.setActiveOpenVpnProfile(id)
                                        openVpnProfiles = activity?.loadOpenVpnProfiles().orEmpty()
                                        selectedOpenVpnId = id
                                        selected = ServerConfig(id, fileName ?: "OpenVPN server", "🔐", "OpenVPN profile", config)
                                        importedConfig = config
                                        protocolChoice = TunnelProtocol.OPENVPN
                                        connectionMessage = if (language == "فارسی") "پروفایل OpenVPN جداگانه ذخیره شد." else "OpenVPN profile saved separately."
                                        tab = Tab.SERVERS
                                    },
                                    onConfig = { config, fileName ->
                                        val id = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
                                        activity?.saveProfile(id, config, fileName)
                                        activity?.setActiveProfile(id)
                                        profiles = activity?.loadProfiles().orEmpty()
                                        val profile = profiles.firstOrNull { it.id == id }
                                        selected = profile?.let {
                                            ServerConfig(it.id, it.name, "🔒", it.endpoint, it.config)
                                        }
                                        importedConfig = config
                                        selectedOpenVpnId = null
                                        activity?.setActiveOpenVpnProfile(null)
                                        protocolChoice = TunnelProtocol.AUTO
                                        connectionMessage = s.importSuccess
                                        tab = Tab.SERVERS
                                    }
                                )

                                Tab.SETTINGS -> SettingsScreen(
                                    s = s,
                                    language = language,
                                    onLanguage = { language = it },
                                    themeId = themeId,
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
                                    onSwitchDesign = switchDesign,
                                    protocolChoice = protocolChoice,
                                    onProtocolChange = {
                                        protocolChoice = it
                                        if (it != TunnelProtocol.OPENVPN && selectedOpenVpnId != null) {
                                            selectedOpenVpnId = null
                                            activity?.setActiveOpenVpnProfile(null)
                                            selected = null
                                            importedConfig = ""
                                        }
                                        if (selectedOpenVpnId == null) selected?.id?.let { id -> activity?.setProfileProtocol(id, it) }
                                        profiles = activity?.loadProfiles().orEmpty()
                                    },
                                    enginePrefs = enginePrefs,
                                    installedApps = installedApps
                                )
                            }
                            }
                            Spacer(Modifier.height(104.dp))
                        }
                    }
                }
            }
        }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (designMode) MinimalNavigation(s = s, tab = tab, connected = connected, onTab = { if (it != tab) tab = it }, onConnect = toggleConnection)
            else FloatingNavigation(s = s, tab = tab, onTab = { if (it != tab) tab = it })
        }
        AnimatedVisibility(
            visible = designSwitchLoading,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(180))
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xF207080B)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFF22D3EE), strokeWidth = 3.dp, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(18.dp))
                    Text("Switching design…", color = Color(0xFFF4F4F8), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
        AnimatedVisibility(
            visible = splashVisible,
            exit = fadeOut(animationSpec = tween(450, easing = FastOutSlowInEasing))
        ) {
            SplashScreen(title = s.appTitle, tagline = s.tagline, isRtl = isRtl)
        }
        }
    }
    if (showOpenVpnCredentials) {
        AlertDialog(
            onDismissRequest = { showOpenVpnCredentials = false },
            containerColor = BackgroundMid,
            titleContentColor = SoftWhite,
            textContentColor = SoftWhite,
            title = { Text(if (language == "فارسی") "ورود به سرور OpenVPN" else "OpenVPN credentials", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = openVpnUsername, onValueChange = { openVpnUsername = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (language == "فارسی") "نام کاربری" else "Username") })
                    OutlinedTextField(value = openVpnPassword, onValueChange = { openVpnPassword = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (language == "فارسی") "رمز عبور" else "Password") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (openVpnUsername.isBlank() || openVpnPassword.isBlank()) {
                        Toast.makeText(context, if (language == "فارسی") "نام کاربری و رمز عبور را وارد کن." else "Enter your username and password.", Toast.LENGTH_SHORT).show()
                    } else {
                        showOpenVpnCredentials = false
                        connectionMessage = s.requestingPermission
                        activity?.connectOpenVpn(importedConfig, openVpnUsername, openVpnPassword, dnsServers = enginePrefs.getString("dns_OPENVPN", "").orEmpty(),
                                                mtu = enginePrefs.getString("mtu_OPENVPN", "").orEmpty().toIntOrNull(),
                                                ipv6Enabled = enginePrefs.getBoolean("openvpn_ipv6", true),
                                                redirectGateway = enginePrefs.getBoolean("openvpn_redirect_gateway", true),
                                                blockOutsideDns = enginePrefs.getBoolean("openvpn_block_outside_dns", true)) { result ->
                            result.onSuccess { connected = true; connectionMessage = s.tunnelUp }
                                .onFailure { connected = false; connectionMessage = it.message ?: s.connectionFailed }
                        }
                    }
                }) { Text(if (language == "فارسی") "اتصال" else "Connect", color = Color(0xFFA9D7F5), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showOpenVpnCredentials = false }) { Text(s.cancel, color = Muted) } }
        )
    }
}

// ─── Splash / loading screen ───────────────────────────────────────────────
private const val SPLASH_MIN_ANIMATION_MS = 1050L

@Composable
private fun SplashScreen(title: String, tagline: String, isRtl: Boolean) {
    val accent = LocalPalette.current.accent
    val accentBright = LocalPalette.current.accentBright

    // The logo is revealed as if it is being assembled from a digital signal.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val morph by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(1050, easing = FastOutSlowInEasing),
        label = "splash-logo-morph"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(650, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "splash-logo-alpha"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(560, delayMillis = 520, easing = FastOutSlowInEasing),
        label = "splash-text-alpha"
    )

    val motion = rememberInfiniteTransition(label = "splash-tech-motion")
    val gradientPhase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing)),
        label = "splash-gradient-phase"
    )
    val scanPhase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1850, easing = LinearEasing)),
        label = "splash-scan-phase"
    )
    val pulse by motion.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1450, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "splash-pulse"
    )

    val background = Brush.linearGradient(
        colors = listOf(
            Color(0xFF050A16),
            Color(0xFF0A1B32),
            Color(0xFF102B45),
            Color(0xFF07111F),
            Color(0xFF050A16)
        ),
        start = Offset(gradientPhase * 900f - 350f, 0f),
        end = Offset(gradientPhase * 900f + 420f, 1500f)
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { },
        contentAlignment = Alignment.Center
    ) {
        // Fine circuit grid, moving signal traces and tiny data nodes.
        Canvas(Modifier.fillMaxSize()) {
            val gridStep = 42.dp.toPx()
            val gridColor = accent.copy(alpha = 0.075f)
            var x = 0f
            while (x <= size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 0.7.dp.toPx())
                x += gridStep
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 0.7.dp.toPx())
                y += gridStep
            }

            val nodes = listOf(
                0.12f to 0.22f, 0.82f to 0.18f, 0.18f to 0.72f,
                0.88f to 0.78f, 0.28f to 0.38f, 0.73f to 0.58f,
                0.52f to 0.12f, 0.48f to 0.88f
            )
            nodes.forEachIndexed { index, node ->
                val nx = size.width * node.first
                val ny = size.height * node.second
                val phase = (scanPhase + index * 0.137f) % 1f
                val radius = (1.2f + phase * 1.6f) * density
                drawCircle(
                    accentBright.copy(alpha = (0.12f + 0.28f * (1f - phase))),
                    radius = radius,
                    center = Offset(nx, ny)
                )
                if (index % 2 == 0) {
                    val endX = nx + if (index % 4 == 0) 34.dp.toPx() else -34.dp.toPx()
                    drawLine(
                        accent.copy(alpha = 0.12f + 0.08f * pulse),
                        Offset(nx, ny),
                        Offset(endX, ny),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            // A restrained horizontal scan line gives the background a live signal feel.
            val scanY = size.height * scanPhase
            drawLine(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, accent.copy(alpha = 0.20f), Color.Transparent)
                ),
                Offset(0f, scanY),
                Offset(size.width, scanY),
                strokeWidth = 1.2.dp.toPx()
            )
        }

        // Soft moving light field behind the mark.
        Canvas(
            Modifier
                .size(360.dp)
                .graphicsLayer { alpha = 0.65f * pulse }
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        accent.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * (0.34f + 0.05f * pulse)
                ),
                radius = size.minDimension * 0.48f
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(244.dp),
                contentAlignment = Alignment.Center
            ) {
                // Orbiting technical rings; they settle as the logo finishes forming.
                Canvas(Modifier.fillMaxSize()) {
                    val c = center
                    val radius = size.minDimension * 0.405f
                    drawCircle(
                        color = accent.copy(alpha = 0.13f),
                        radius = radius,
                        center = c,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = accentBright.copy(alpha = 0.34f * (1f - morph * 0.35f)),
                        radius = radius * (0.82f + 0.08f * scanPhase),
                        center = c,
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                    drawArc(
                        color = accentBright.copy(alpha = 0.88f),
                        startAngle = scanPhase * 360f,
                        sweepAngle = 64f,
                        useCenter = false,
                        topLeft = Offset(c.x - radius, c.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    repeat(8) { index ->
                        val angle = Math.toRadians(index * 45.0)
                        val inner = radius * 1.02f
                        val outer = radius * 1.10f
                        val p1 = Offset(
                            c.x + kotlin.math.cos(angle).toFloat() * inner,
                            c.y + kotlin.math.sin(angle).toFloat() * inner
                        )
                        val p2 = Offset(
                            c.x + kotlin.math.cos(angle).toFloat() * outer,
                            c.y + kotlin.math.sin(angle).toFloat() * outer
                        )
                        drawLine(accent.copy(alpha = 0.45f), p1, p2, 1.5.dp.toPx())
                    }
                }

                Image(
                    painter = painterResource(R.drawable.ic_hptunnel_mark),
                    contentDescription = "HPTunnel",
                    modifier = Modifier
                        .size(176.dp)
                        .graphicsLayer {
                            alpha = logoAlpha
                            // Horizontal compression + slight 3D turn creates a morph/assembly reveal.
                            scaleX = 0.16f + 0.84f * morph
                            scaleY = 0.82f + 0.18f * morph
                            rotationY = (1f - morph) * -68f
                            rotationZ = (1f - morph) * -8f
                            shadowElevation = 18.dp.toPx() * morph
                        }
                )
            }

            Spacer(Modifier.height(2.dp))
            Text(
                title,
                color = SoftWhite,
                fontSize = 31.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (isRtl) 0.sp else 3.2.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha
                    translationY = (1f - textAlpha) * 12.dp.toPx()
                }
            )
            Spacer(Modifier.height(7.dp))
            Text(
                tagline,
                color = accentBright.copy(alpha = 0.78f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (isRtl) 0.sp else 1.5.sp,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )

            Spacer(Modifier.height(42.dp))
            Canvas(
                Modifier
                    .width(142.dp)
                    .height(3.dp)
                    .graphicsLayer { alpha = 0.9f }
            ) {
                val radius = CornerRadius(size.height / 2f)
                drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = radius)
                val barWidth = size.width * 0.30f
                val x = (size.width + barWidth) * scanPhase - barWidth
                clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(accent, accentBright, Color.White)),
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = radius
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (isRtl) "در حال آماده‌سازی" else "INITIALIZING",
                color = Muted.copy(alpha = 0.68f),
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (isRtl) 0.sp else 2.1.sp,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
        }
    }
}

// ─── Home ──────────────────────────────────────────────────────────────────
@Composable
private fun HomeScreen(
    s: Strings,
    connected: Boolean,
    server: ServerConfig?,
    protocol: TunnelProtocol,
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
    onSwitchMinimal: () -> Unit
) {
    if (LocalMinimalDesign.current) {
        MinimalHomeScreen(
            s = s, connected = connected, server = server, protocol = protocol, onProtocolChange = onProtocolChange, message = message,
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
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 760f),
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

        // Lightning bolt button
        Box(
            Modifier
                .size(220.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onToggle() },
            contentAlignment = Alignment.Center
        ) {
            // Soft glow ring when connected
            if (connected) {
                Box(
                    Modifier
                        .size(200.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(LocalPalette.current.accent.copy(alpha = 0.18f), Color.Transparent)
                            ),
                            shape = CircleShape
                        )
                )
            }
            Canvas(Modifier.size(width = 104.dp, height = 144.dp)) {
                val bolt = Path().apply {
                    moveTo(size.width * .59f, 0f)
                    lineTo(size.width * .13f, size.height * .56f)
                    lineTo(size.width * .43f, size.height * .56f)
                    lineTo(size.width * .31f, size.height)
                    lineTo(size.width * .88f, size.height * .37f)
                    lineTo(size.width * .57f, size.height * .37f)
                    close()
                }
                drawPath(bolt, color = Color(0xFF03070D))
                if (boltFill > 0f) {
                    clipPath(bolt) {
                        val fillTop = size.height * (1f - boltFill)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFF8EDBFF), Color(0xFF168BFF), Color(0xFF0756C9)),
                                startY = fillTop,
                                endY = size.height
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(0f, fillTop),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height * boltFill)
                        )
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
            color = SoftWhite,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            if (connected) s.tapToDisconnect else s.tapToConnect,
            color = Muted,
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
                        color = Muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        server?.name ?: s.noServerSelected,
                        color = SoftWhite,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        server?.endpoint ?: s.chooseOrImport,
                        color = Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(Modifier.fillMaxWidth()) {
            Text(s.protocolLabel, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    TunnelProtocol.AUTO to s.protocolAuto,
                    TunnelProtocol.WIREGUARD to s.protocolWg,
                    TunnelProtocol.AMNEZIAWG to s.protocolAwg,
                    TunnelProtocol.OPENVPN to "OpenVPN"
                ).forEach { (value, label) ->
                    val active = protocol == value
                    Surface(
                        modifier = Modifier.weight(1f).clickable(enabled = !connected) { onProtocolChange(value) },
                        color = if (active) LocalPalette.current.accent.copy(alpha = 0.24f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) LocalPalette.current.accent else GlassBorder)
                    ) {
                        Text(label, modifier = Modifier.padding(vertical = 10.dp, horizontal = 3.dp), color = if (active) LocalPalette.current.accent else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(s.protocolHint, color = Muted, fontSize = 10.sp, lineHeight = 13.sp)
        }

        Spacer(Modifier.height(12.dp))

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
                Text(s.checkIpHint, color = Muted, fontSize = 10.sp, lineHeight = 13.sp)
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
            color = Muted.copy(alpha = 0.8f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "${s.lastHandshake}: $handshake",
            color = Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onSwitchMinimal,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF22D3EE),
                contentColor = Color(0xFF071015)
            )
        ) {
            Text(
                if (s.lastHandshake == "آخرین دست‌دهی") "ورود به طراحی Minimal" else "Open Minimal",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }
    }
}

// ─── Servers ───────────────────────────────────────────────────────────────
@Composable
private fun ServersScreen(
    s: Strings,
    profiles: List<StoredProfile>,
    openVpnProfiles: List<OpenVpnProfile>,
    selectedId: String?,
    selectedOpenVpnId: String?,
    connected: Boolean,
    diagnostics: DiagnosticsResult?,
    diagnosticsRunning: Boolean,
    diagnosticsMessage: String,
    comparisonReport: ProfileComparisonReport?,
    comparisonRunning: Boolean,
    comparisonMessage: String,
    pingRunning: Boolean,
    pingMessage: String,
    onRunPingAll: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onRunComparison: () -> Unit,
    onApplyRecommendation: (String) -> Unit,
    onSelectOpenVpn: (OpenVpnProfile) -> Unit,
    onDeleteOpenVpn: (String) -> Unit,
    onSelect: (StoredProfile) -> Unit,
    onDelete: (String) -> Unit
) {
    val context = LocalContext.current
    val isFa = LocalLayoutDirection.current == LayoutDirection.Rtl
    val xrayProfiles = remember(context) {
        runCatching { com.hptunnel.vpn.v2ray.V2RayProfileStore(context).loadProfiles() }.getOrDefault(emptyList())
    }
    var selectedEngine by rememberSaveable { mutableStateOf("ALL") }
    var activeFilter by rememberSaveable { mutableStateOf("ALL") }
    var query by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable {
        mutableStateOf(context.getSharedPreferences("hptunnel_server_ui", android.content.Context.MODE_PRIVATE)
            .getStringSet("favorites", emptySet()).orEmpty().toSet())
    }
    val wgProfiles = profiles.filter { !it.protocolOverride.contains("AMNEZIA", true) }
    val awgProfiles = profiles.filter { it.protocolOverride.contains("AMNEZIA", true) }
    val allCount = profiles.size + openVpnProfiles.size + xrayProfiles.size
    val engineCards = listOf(
        Triple("WIREGUARD", "WireGuard", Color(0xFF168BFF)) to Triple(wgProfiles.size, "High performance & secure", "عملکرد بالا و امن"),
        Triple("AMNEZIA", "AmneziaWG", Color(0xFF9B4DFF)) to Triple(awgProfiles.size, "Next-gen WireGuard fork", "نسل جدید و ضد فیلتر WireGuard"),
        Triple("OPENVPN", "OpenVPN", Color(0xFFFF922E)) to Triple(openVpnProfiles.size, "Flexible & reliable VPN", "اتصال منعطف و قابل‌اعتماد"),
        Triple("XRAY", "Xray", Color(0xFF13D6B0)) to Triple(xrayProfiles.size, "Advanced proxy solution", "راهکار پیشرفته پراکسی")
    )
    val visibleWg = wgProfiles.filter { it.name.contains(query, true) || it.endpoint.contains(query, true) }
        .filter { activeFilter != "FAVORITES" || "WG:${it.id}" in favorites }
    val visibleAwg = awgProfiles.filter { it.name.contains(query, true) || it.endpoint.contains(query, true) }
        .filter { activeFilter != "FAVORITES" || "WG:${it.id}" in favorites }
    val visibleOpenVpn = openVpnProfiles.filter { it.name.contains(query, true) }
        .filter { activeFilter != "FAVORITES" || "OVPN:${it.id}" in favorites }

    fun toggleFavorite(key: String) {
        favorites = if (key in favorites) favorites - key else favorites + key
        context.getSharedPreferences("hptunnel_server_ui", android.content.Context.MODE_PRIVATE)
            .edit().putStringSet("favorites", favorites).apply()
    }

    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("HPTunnel", color = SoftWhite, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (isFa) "اتصال امن • سریع • آزاد" else "Secure • Fast • Free", color = Muted, fontSize = 12.sp)
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF172744)).border(1.dp, Color(0xFF5579C8).copy(alpha=.35f), CircleShape).clickable { activeFilter = "ALL"; query = "" }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Speed, null, tint = Color(0xFF9FCBFF), modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF172744)).border(1.dp, Color(0xFF5579C8).copy(alpha=.35f), CircleShape).clickable { onRunPingAll() }, contentAlignment = Alignment.Center) {
                if (pingRunning) CircularProgressIndicator(Modifier.size(18.dp), color = Color(0xFF58B8FF), strokeWidth = 2.dp)
                else Icon(Icons.Default.Storage, null, tint = Color(0xFF9FCBFF), modifier = Modifier.size(21.dp))
            }
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (isFa) "جست‌وجوی سرور..." else "Search servers...", color = Muted) },
            leadingIcon = { Text("⌕", color = Muted, fontSize = 25.sp) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = SoftWhite, unfocusedTextColor = SoftWhite,
                focusedBorderColor = Color(0xFF3B8DFF), unfocusedBorderColor = Color(0x334D75B5),
                cursorColor = Color(0xFF58B8FF), focusedContainerColor = Color(0x9915233A),
                unfocusedContainerColor = Color(0x7715233A)
            )
        )

        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color(0xFF151F39)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("ALL" to if (isFa) "همه" else "All", "SERVERS" to if (isFa) "سرورها" else "Servers", "FAVORITES" to if (isFa) "علاقه‌مندی‌ها" else "Favorites").forEach { (key, label) ->
                val active = activeFilter == key
                Box(Modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(if (active) Brush.horizontalGradient(listOf(Color(0xFF176BFF), Color(0xFF21A7FF))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))).clickable { activeFilter = key }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (active) Color.White else Color(0xFFAAB9DD), fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        if (pingMessage.isNotBlank()) Text(pingMessage, color = Muted, fontSize = 11.sp)

        engineCards.forEach { (meta, details) ->
            val (key, title, accent) = meta
            val (count, subtitleEn, subtitleFa) = details
            val selected = selectedEngine == key
            val subtitle = if (isFa) subtitleFa else subtitleEn
            val iconLabel = when (key) { "WIREGUARD" -> "W"; "AMNEZIA" -> "A"; "OPENVPN" -> "O"; else -> "X" }
            Box(
                Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(27.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha=.24f), Color(0xFF111C35).copy(alpha=.97f), accent.copy(alpha=.12f))))
                    .border(if (selected) 1.8.dp else 1.dp, accent.copy(alpha=if (selected) .9f else .38f), RoundedCornerShape(27.dp))
                    .clickable { selectedEngine = if (selected) "ALL" else key }
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val stroke = 1.3.dp.toPx()
                    for (i in 0..5) {
                        drawCircle(accent.copy(alpha=.035f + i*.008f), radius=size.height*(.28f+i*.12f), center=Offset(size.width*.88f,size.height*.52f), style=Stroke(stroke))
                    }
                }
                Row(Modifier.fillMaxSize().padding(horizontal=19.dp, vertical=15.dp), verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(76.dp).clip(CircleShape).background(Brush.radialGradient(listOf(accent.copy(alpha=.85f), accent.copy(alpha=.22f)))).border(1.dp, accent.copy(alpha=.7f), CircleShape), contentAlignment=Alignment.Center) {
                        Text(iconLabel, color = Color.White, fontSize = 35.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(17.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (isFa) when(key) { "WIREGUARD" -> "سرورهای WireGuard"; "AMNEZIA" -> "سرورهای AmneziaWG"; "OPENVPN" -> "سرورهای OpenVPN"; else -> "سرورهای Xray" } else "$title Servers", color = SoftWhite, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(subtitle, color = Color(0xFFB4C3E2), fontSize = 12.sp, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, null, tint = accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(if (isFa) "$count سرور" else "$count Servers", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(Modifier.size(39.dp).clip(CircleShape).background(Color.White.copy(alpha=.08f)), contentAlignment = Alignment.Center) {
                        Text(if (selected) "⌄" else "›", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Light)
                    }
                }
            }
        }

        if (selectedEngine != "ALL") {
            val engineTitle = when (selectedEngine) {
                "WIREGUARD" -> if (isFa) "سرورهای WireGuard" else "WireGuard servers"
                "AMNEZIA" -> if (isFa) "سرورهای AmneziaWG" else "AmneziaWG servers"
                "OPENVPN" -> if (isFa) "سرورهای OpenVPN" else "OpenVPN servers"
                else -> if (isFa) "سرورهای Xray" else "Xray servers"
            }
            Text(engineTitle, color = SoftWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            when (selectedEngine) {
                "WIREGUARD", "AMNEZIA" -> {
                    val rows = if (selectedEngine == "WIREGUARD") visibleWg else visibleAwg
                    if (rows.isEmpty()) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(if (isFa) "هنوز سروری وارد نشده" else "No servers added yet", color = SoftWhite, fontWeight = FontWeight.Bold)
                            Text(if (isFa) "از بخش ورود، فایل کانفیگ را اضافه کن." else "Import a configuration to add your first server.", color = Muted, fontSize = 12.sp)
                        }
                    } else rows.forEach { profile ->
                        val active = selectedId == profile.id
                        val favKey = "WG:${profile.id}"
                        ServerGlassRow(profile.name, profile.endpoint, if (active) (if (isFa) "انتخاب‌شده" else "SELECTED") else "${profile.latencyMs?.let { "$it ms" } ?: "—"}", active, favKey in favorites, if (selectedEngine == "AMNEZIA") Color(0xFF9B4DFF) else Color(0xFF168BFF), { onSelect(profile) }, { toggleFavorite(favKey) }) {
                            onDelete(profile.id)
                        }
                    }
                    if (selectedEngine == "WIREGUARD" && profiles.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        SoftButton(onClick = onRunPingAll, enabled = !pingRunning) {
                            Icon(Icons.Default.Speed, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(7.dp)); Text(if (isFa) "پینگ همه سرورها" else "Ping all servers")
                        }
                    }
                }
                "OPENVPN" -> {
                    if (visibleOpenVpn.isEmpty()) {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(if (isFa) "هنوز پروفایل OpenVPN وارد نشده" else "No OpenVPN profiles imported", color = SoftWhite, fontWeight = FontWeight.Bold)
                            Text(if (isFa) "فایل‌های .ovpn به‌صورت مستقل در این بخش نمایش داده می‌شوند." else "Imported .ovpn profiles appear here, separately from other engines.", color = Muted, fontSize = 12.sp)
                        }
                    } else visibleOpenVpn.forEach { profile ->
                        val active = selectedOpenVpnId == profile.id
                        val favKey = "OVPN:${profile.id}"
                        ServerGlassRow(profile.name, ".ovpn • OpenVPN 3 Core", if (active) (if (isFa) "انتخاب‌شده" else "SELECTED") else if (isFa) "برای انتخاب لمس کن" else "TAP TO SELECT", active, favKey in favorites, Color(0xFFFF922E), { onSelectOpenVpn(profile) }, { toggleFavorite(favKey) }) { onDeleteOpenVpn(profile.id) }
                    }
                }
                "XRAY" -> {
                    if (activeFilter == "FAVORITES") {
                        Text(if (isFa) "علاقه‌مندی‌های Xray از داخل فهرست Xray مدیریت می‌شوند." else "Manage Xray favorites from the Xray profile list.", color = Muted, fontSize = 12.sp)
                    }
                    V2RayServersPanel(language = if (isFa) "فارسی" else "English")
                }
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ⓘ", color = Color(0xFF55B8FF), fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (isFa) "برای مشاهده جزئیات و اتصال، یکی از موتورهای بالا را انتخاب کن." else "Choose an engine above to view its servers and connect.", color = Color(0xFFB9C9EA), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ServerGlassRow(
    title: String, subtitle: String, status: String, selected: Boolean, favorite: Boolean,
    accent: Color, onSelect: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha=.17f), Color(0xCC17243B))))
            .border(1.dp, accent.copy(alpha=if (selected) .75f else .3f), RoundedCornerShape(19.dp))
            .padding(start=14.dp, end=8.dp, top=12.dp, bottom=12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha=.22f)), contentAlignment = Alignment.Center) {
            Icon(if (selected) Icons.Default.CheckCircle else Icons.Default.Storage, null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f).clickable(onClick = onSelect), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = SoftWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onFavorite) {
            Text(if (favorite) "★" else "☆", color = if (favorite) Color(0xFFFFD76A) else Muted, fontSize = 22.sp)
        }
        IconButton(onClick = onDelete) {
            Text("×", color = Danger, fontSize = 23.sp)
        }
    }
}

@Composable
private fun ImportScreen(s: Strings, onOpenVpnConfig: (String, String?) -> Unit, onConfig: (String, String?) -> Unit) {
    val context = LocalContext.current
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
        Text(s.addConfig, color = SoftWhite, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(s.importDesc, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(22.dp))

        ImportTile(
            title = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "وارد کردن فایل OpenVPN (.ovpn)" else "Import OpenVPN (.ovpn)",
            subtitle = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "پروفایل OpenVPN را جداگانه اضافه کن" else "Add a separate OpenVPN server profile",
            icon = Icons.Default.Shield,
            onClick = { openVpnFilePicker.launch(arrayOf("*/*")) }
        )
        Spacer(Modifier.height(12.dp))
        ImportTile(
            title = s.importFile,
            subtitle = s.importFileHint,
            icon = Icons.Default.Add,
            onClick = { filePicker.launch(arrayOf("*/*")) }
        )
        Spacer(Modifier.height(12.dp))
        ImportTile(
            title = s.scanQr,
            subtitle = s.scanQrHint,
            icon = Icons.Default.QrCodeScanner,
            onClick = {
                val options = ScanOptions()
                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt(s.scanQr)
                    .setBeepEnabled(false)
                    .setOrientationLocked(false)
                qrScanner.launch(options)
            }
        )
        Spacer(Modifier.height(12.dp))
        ImportTile(
            title = s.pasteConfig,
            subtitle = s.pasteConfigHint,
            icon = Icons.Default.Storage,
            onClick = { showPaste = true }
        )

        Spacer(Modifier.height(16.dp))
        Text(s.privacyNote, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
    }

    if (showPaste) {
        AlertDialog(
            onDismissRequest = { showPaste = false },
            containerColor = BackgroundMid,
            titleContentColor = SoftWhite,
            textContentColor = SoftWhite,
            title = {
                Text(s.pasteTitle, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    placeholder = { Text(s.pastePlaceholder, color = Muted) },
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
                    Text(s.importBtn, color = LocalPalette.current.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPaste = false }) {
                    Text(s.cancel, color = Muted, fontWeight = FontWeight.Bold)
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
    GlassCard(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LocalPalette.current.accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = SoftWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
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
    onTheme: (String) -> Unit,
    glassStyle: GlassStyle,
    onGlassStyle: (GlassStyle) -> Unit,
    glassIntensity: Float,
    onGlassIntensity: (Float) -> Unit,
    designMode: Boolean,
    onSwitchDesign: (Boolean) -> Unit,
    protocolChoice: TunnelProtocol,
    onProtocolChange: (TunnelProtocol) -> Unit,
    enginePrefs: android.content.SharedPreferences,
    installedApps: List<InstalledApp>
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
        Text(s.settings, color = SoftWhite, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(s.settingsDesc, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(20.dp))

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Language, contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.language, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onLanguage(lang) }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            lang,
                            color = if (selected) LocalPalette.current.accentBright else Muted,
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
            onProtocolChange = onProtocolChange,
            prefs = enginePrefs,
            installedApps = installedApps,
            language = language
        )

        if (!designMode) {
        GlassCard {
            Text(s.glassStyle, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.glassStyleHint, color = Muted, fontSize = 12.sp)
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
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onGlassStyle(style) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) LocalPalette.current.accentBright else Muted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard {
            Text(s.themeColor, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.themeColorHint, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePresets.take(4).forEach { preset ->
                    val selected = themeId == preset.id
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(preset.accent.copy(alpha = if (selected) 0.35f else 0.18f))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) preset.accentBright else GlassBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTheme(preset.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(preset.accent)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePresets.drop(4).forEach { preset ->
                    val selected = themeId == preset.id
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(preset.accent.copy(alpha = if (selected) 0.35f else 0.18f))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) preset.accentBright else GlassBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTheme(preset.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(preset.accent)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Speed,
                    contentDescription = null,
                    tint = LocalPalette.current.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(s.iosGlass, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(s.glassIntensity, color = SoftWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(s.glassIntensityHint, color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("0%", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                Text("100%", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                (glassIntensity * 100).toInt().toString() + "%",
                color = LocalPalette.current.accentBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.End)
            )
        }

        Spacer(Modifier.height(12.dp))

        }

        if (designMode) GlassCard(Modifier.fillMaxWidth()) {
            Text("DESIGN LANGUAGE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                if (designMode) "You are using Minimal. Switch back to the original HPTunnel design anytime."
                else "Try a different interface while keeping your VPN profiles and connection engine.",
                color = SoftWhite, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSwitchDesign(!designMode) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE), contentColor = Color(0xFF071015))
            ) {
                Text(if (designMode) "Switch to Original" else "Open Minimal", fontWeight = FontWeight.ExtraBold)
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = LocalPalette.current.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.privacyBehavior, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(s.noBgScans, color = SoftWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(s.noAutoSwitch, color = SoftWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(s.manualOnly, color = LocalPalette.current.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))

        GlassCard {
            Text(s.about, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(s.aboutVersion, color = SoftWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(s.aboutDeveloper, color = LocalPalette.current.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}


private val MinimalCyan = Color(0xFF22D3EE)

@Composable
private fun MinimalEngineSettingsSection(
    protocol: TunnelProtocol,
    onProtocolChange: (TunnelProtocol) -> Unit,
    prefs: android.content.SharedPreferences,
    installedApps: List<InstalledApp>,
    language: String
) {
    val fa = language == "فارسی"
    val key = protocol.name
    var dns by remember(protocol) { mutableStateOf(prefs.getString("dns_$key", "") ?: "") }
    var mtu by remember(protocol) { mutableStateOf(prefs.getString("mtu_$key", "") ?: "") }
    var appMode by remember(protocol) { mutableStateOf(prefs.getString("app_mode_$key", "all") ?: "all") }
    var selectedApps by remember(protocol) { mutableStateOf(prefs.getStringSet("apps_$key", emptySet()).orEmpty()) }
    var search by remember(protocol) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (fa) "تنظیمات موتور تونل" else "TUNNEL ENGINE", color = MinimalCyan, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Text(if (fa) "تنظیمات هر موتور جداگانه ذخیره می‌شود." else "Settings are saved separately for each engine.", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    TunnelProtocol.AUTO to "Auto",
                    TunnelProtocol.WIREGUARD to "WireGuard",
                    TunnelProtocol.AMNEZIAWG to "AmneziaWG",
                    TunnelProtocol.OPENVPN to "OpenVPN"
                ).forEach { (engine, label) ->
                    FilterChip(
                        selected = protocol == engine,
                        onClick = { onProtocolChange(engine) },
                        label = { Text(label, maxLines = 1, fontSize = 10.sp) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MinimalCyan.copy(alpha = 0.18f),
                            selectedLabelColor = MinimalCyan
                        )
                    )
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (fa) "DNS اختصاصی" else "CUSTOM DNS", color = MinimalCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(if (fa) "چند DNS را با ویرگول جدا کن؛ خالی = DNS کانفیگ." else "Separate multiple DNS addresses with commas. Blank keeps the profile DNS.", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = dns,
                onValueChange = { dns = it; prefs.edit().putString("dns_$key", it).apply() },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("1.1.1.1, 1.0.0.1") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MinimalCyan,
                    unfocusedBorderColor = Color(0xFF3A3A40),
                    focusedTextColor = SoftWhite,
                    unfocusedTextColor = SoftWhite
                )
            )
            Spacer(Modifier.height(12.dp))
            Text("MTU", color = MinimalCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(if (fa) "مقدار مجاز: 576 تا 9000؛ خالی = مقدار کانفیگ." else "Valid range: 576–9000. Blank keeps the profile value.", color = Muted, fontSize = 11.sp)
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
                    focusedBorderColor = MinimalCyan,
                    unfocusedBorderColor = Color(0xFF3A3A40),
                    focusedTextColor = SoftWhite,
                    unfocusedTextColor = SoftWhite
                )
            )
        }

        if (protocol == TunnelProtocol.OPENVPN) {
            var ipv6Enabled by remember { mutableStateOf(prefs.getBoolean("openvpn_ipv6", true)) }
            var redirectGateway by remember { mutableStateOf(prefs.getBoolean("openvpn_redirect_gateway", true)) }
            var blockOutsideDns by remember { mutableStateOf(prefs.getBoolean("openvpn_block_outside_dns", true)) }
            GlassCard(Modifier.fillMaxWidth()) {
                Text(if (fa) "تنظیمات اختصاصی OpenVPN" else "OPENVPN ADVANCED", color = MinimalCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(if (fa) "این گزینه‌ها فقط برای پروفایل‌های OpenVPN ذخیره می‌شوند." else "These options are stored only for OpenVPN profiles.", color = Muted, fontSize = 11.sp)
                listOf(
                    Triple(if (fa) "پشتیبانی IPv6" else "Enable IPv6", ipv6Enabled) { value: Boolean -> ipv6Enabled = value; prefs.edit().putBoolean("openvpn_ipv6", value).apply() },
                    Triple(if (fa) "استفاده از مسیر پیش‌فرض VPN" else "Redirect default gateway", redirectGateway) { value: Boolean -> redirectGateway = value; prefs.edit().putBoolean("openvpn_redirect_gateway", value).apply() },
                    Triple(if (fa) "جلوگیری از نشت DNS" else "Block DNS outside tunnel", blockOutsideDns) { value: Boolean -> blockOutsideDns = value; prefs.edit().putBoolean("openvpn_block_outside_dns", value).apply() }
                ).forEach { (label, checked, onChange) ->
                    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = SoftWhite, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Switch(checked = checked, onCheckedChange = onChange)
                    }
                }
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            Text(if (fa) "مسیریابی برنامه‌ها" else "APP-BASED ROUTING", color = MinimalCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(if (fa) "تعیین کن کدام برنامه‌ها از VPN استفاده کنند." else "Choose which installed apps use the VPN tunnel.", color = Muted, fontSize = 11.sp)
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
                            colors = RadioButtonDefaults.colors(selectedColor = MinimalCyan)
                        )
                        Text(label, color = if (appMode == mode) SoftWhite else Muted, fontSize = 12.sp)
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
                    focusedBorderColor = MinimalCyan,
                    unfocusedBorderColor = Color(0xFF3A3A40),
                    focusedTextColor = SoftWhite,
                    unfocusedTextColor = SoftWhite
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(if (fa) "${selectedApps.size} برنامه انتخاب شده" else "${selectedApps.size} apps selected", color = MinimalCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            installedApps.filter { it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true) }.forEach { app ->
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
                        colors = CheckboxDefaults.colors(checkedColor = MinimalCyan)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = SoftWhite, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ─── Minimal design system ──────────────────────────────────────────────────
@Composable
private fun MinimalHeader(connected: Boolean, connectedSeconds: Long, onSwitchOriginal: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Minimal", color = Color(0xFFF4F4F8), fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.weight(1f))
        Surface(color = Color(0xFF1F2025), shape = RoundedCornerShape(50), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E2E32))) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (connected) Color(0xFF22D3EE) else Color(0xFF9AA0B4)))
                Spacer(Modifier.width(7.dp))
                Text(formatDuration(connectedSeconds), color = Color(0xFFF4F4F8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
            }
        }
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = onSwitchOriginal, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
            Text("Original", color = Color(0xFF22D3EE), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
    onProtocolChange: (TunnelProtocol) -> Unit, message: String,
    download: Double, upload: Double, received: Long, sent: Long,
    onToggle: () -> Unit, onChooseServer: () -> Unit
) {
    val arrowFill by animateFloatAsState(targetValue = if (connected) 1f else 0f, animationSpec = tween(290, easing = FastOutSlowInEasing), label = "minimal-arrow-fill")
    val pulse by animateFloatAsState(targetValue = if (connected && arrowFill >= 0.99f) 1.02f else 1f, animationSpec = tween(900, easing = FastOutSlowInEasing), label = "minimal-ring-pulse")
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(color = if (connected) Color(0xFF1C3A40) else Color(0xFF1F2025), shape = RoundedCornerShape(50)) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (connected) Color(0xFF22D3EE) else Color(0xFF9AA0B4)))
                Spacer(Modifier.width(9.dp))
                Text(if (connected) s.protectedStatus else s.readyToConnect, color = if (connected) Color(0xFF22D3EE) else Color(0xFF9AA0B4), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Box(Modifier.size(190.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onToggle() }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(brush = Brush.sweepGradient(listOf(Color(0xFF22D3EE), Color(0xFF4A9AF8), Color(0xFFA24CF7), Color(0xFF22D3EE))), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 7.dp.toPx()), radius = size.minDimension / 2f - 5.dp.toPx())
                drawCircle(color = Color(0xFF0B0C12), radius = size.minDimension / 2f - 12.dp.toPx())
            }
            MinimalArrowGlyph(fill = arrowFill, modifier = Modifier.size(76.dp), tint = Color(0xFF22D3EE))
        }
        Spacer(Modifier.height(14.dp))
        Text(if (connected) s.connected else s.connect, color = Color(0xFFF4F4F8), fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(if (connected) s.tapToDisconnect else s.tapToConnect, color = Color(0xFF9AA0B4), fontSize = 13.sp)
        if (message.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = if (connected) Color(0xFF22D3EE) else Color(0xFF9AA0B4), fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 18.dp))
        }
        Spacer(Modifier.height(24.dp))
        GlassCard(Modifier.fillMaxWidth().clickable { onChooseServer() }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF202126)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(server?.name ?: s.noServerSelected, color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(server?.endpoint ?: s.chooseOrImport, color = Color(0xFF9AA0B4), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("›", color = Color(0xFF22D3EE), fontSize = 28.sp, fontWeight = FontWeight.Light)
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.download, color = Color(0xFF9AA0B4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(String.format("%.1f Mbps", download), color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.upload, color = Color(0xFF9AA0B4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(String.format("%.1f Mbps", upload), color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.total, color = Color(0xFF9AA0B4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatBytes(received + sent), color = Color(0xFFF4F4F8), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text(s.protocolLabel, color = Color(0xFF9AA0B4), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    TunnelProtocol.AUTO to s.protocolAuto,
                    TunnelProtocol.WIREGUARD to s.protocolWg,
                    TunnelProtocol.AMNEZIAWG to s.protocolAwg,
                    TunnelProtocol.OPENVPN to "OpenVPN"
                ).forEach { (value, label) ->
                    val active = protocol == value
                    Surface(
                        modifier = Modifier.weight(1f).clickable(enabled = !connected) { onProtocolChange(value) },
                        color = if (active) Color(0xFF22D3EE).copy(alpha = 0.16f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) Color(0xFF22D3EE) else Color(0xFF38383D))
                    ) {
                        Text(label, modifier = Modifier.padding(vertical = 11.dp, horizontal = 3.dp), color = if (active) Color(0xFF22D3EE) else Color(0xFF9AA0B4), fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(s.protocolHint, color = Color(0xFF9AA0B4), fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun MinimalQuickTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    GlassCard(modifier.clickable { onClick() }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF1C3A40)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = Color(0xFFF4F4F8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xFF9AA0B4), fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MinimalNavigation(s: Strings, tab: Tab, connected: Boolean, onTab: (Tab) -> Unit, onConnect: () -> Unit) {
    val navArrowFill by animateFloatAsState(targetValue = if (connected) 1f else 0f, animationSpec = tween(290, easing = FastOutSlowInEasing), label = "minimal-nav-arrow-fill")
    Surface(color = Color(0xFF121214), shape = RoundedCornerShape(26.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E2E32)), modifier = Modifier.fillMaxWidth().height(76.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            MinimalNavItem(s.navHome, Icons.Default.Home, tab == Tab.HOME) { onTab(Tab.HOME) }
            MinimalNavItem(s.navServers, Icons.Default.Storage, tab == Tab.SERVERS) { onTab(Tab.SERVERS) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF22D3EE), Color(0xFF4A9AF8), Color(0xFFA24CF7)))).clickable(onClick = onConnect), contentAlignment = Alignment.Center) {
                    MinimalArrowGlyph(fill = navArrowFill, modifier = Modifier.size(30.dp), tint = Color.White)
                }
            }
            MinimalNavItem(s.navImport, Icons.Default.Add, tab == Tab.IMPORT) { onTab(Tab.IMPORT) }
            MinimalNavItem(s.navSettings, Icons.Default.Settings, tab == Tab.SETTINGS) { onTab(Tab.SETTINGS) }
        }
    }
}

@Composable
private fun MinimalNavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(62.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 3.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = if (selected) Color(0xFF22D3EE) else Color(0xFF9AA0B4), modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (selected) Color(0xFF22D3EE) else Color(0xFF9AA0B4), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ─── Shared components ─────────────────────────────────────────────────────
@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier = Modifier, fitValue: Boolean = false) {
    GlassCard(modifier) {
        Text(
            label,
            color = Muted,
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
                color = SoftWhite,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (unit.isNotBlank()) {
            Text(unit, color = LocalPalette.current.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
        color = SoftWhite,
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
    val shape = RoundedCornerShape(if (minimal) 28.dp else tokens.corner)
    Box(
        modifier.clip(shape).then(
            if (minimal) Modifier.background(Color(0xFF1A1A1B)).border(1.dp, Color(0xFF2E2E32), shape)
            else Modifier.background(Brush.linearGradient(listOf(tokens.cardTop, tokens.cardBottom, accent.copy(alpha = 0.10f)))).border(tokens.cardBorderWidth, tokens.cardBorder, shape)
        )
    ) {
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
        Column(Modifier.animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 650f)).padding(16.dp), content = content)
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
        targetValue = if (enabled && buttonPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 900f),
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
    Box(
        modifier
            .graphicsLayer { scaleX = buttonScale; scaleY = buttonScale }
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = buttonInteraction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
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
    Box(
        Modifier
            .fillMaxWidth(0.92f)
            .heightIn(min = 66.dp)
            .clip(barShape)
            // Opaque deep navy surface intentionally masks scrolling text behind the nav.
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF21A2636),
                        Color(0xF50D1726),
                        Color(0xF7101D2D)
                    )
                )
            )
            .border(1.25.dp, tokens.navBorder.copy(alpha = 0.72f), barShape)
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
            NavItem(s.navImport, Icons.Default.Add, tab == Tab.IMPORT) { onTab(Tab.IMPORT) }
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
    val navPressed by navInteraction.collectIsPressedAsState()
    val navScale by animateFloatAsState(
        targetValue = if (navPressed) 0.92f else if (selected) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 950f),
        label = "nav-press-scale"
    )
    val capsuleColor by animateColorAsState(
        targetValue = if (selected) LocalPalette.current.accent.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(durationMillis = 105, easing = FastOutSlowInEasing),
        label = "nav-capsule"
    )
    val iconSize by animateDpAsState(
        targetValue = if (selected) 24.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 850f),
        label = "nav-icon-size"
    )

    Column(
        Modifier
            .graphicsLayer { scaleX = navScale; scaleY = navScale }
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
