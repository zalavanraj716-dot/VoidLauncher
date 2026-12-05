package com.vanraj.ios26

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

object ExtractedIosIconCache {
    private val edgeColorCache = java.util.concurrent.ConcurrentHashMap<String, Color>()
    private var glassIcon: ImageBitmap? = null
    fun getOrSampleEdgeColor(pkg: String, bmp: ImageBitmap): Color = edgeColorCache.getOrPut(pkg) { sampleEdgeFillColor(bmp) }
    private var glassChecked = false

    fun loadGlassAppIcon(context: Context): ImageBitmap? {
        if (glassChecked) return glassIcon
        glassChecked = true
        glassIcon = runCatching {
            context.assets.open("ios_icons/glass.png").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        return glassIcon
    }
}

private enum class SystemIosIconType {
    PHONE, MESSAGES, CAMERA, PHOTOS, SETTINGS, CLOCK, CALCULATOR,
    CONTACTS, CALENDAR, FILES, BROWSER, MAIL, MAPS, WEATHER,
    NOTES, RECORDER, STORE, COMPASS
}

private fun detectSystemIosIcon(app: HomeAppItem): SystemIosIconType? {
    val p = app.pkg.lowercase()
    val l = app.name.trim().lowercase()

    val knownCoreSystemPkgs = setOf(
        "com.android.vending",
        "com.google.android.gm",
        "com.google.android.apps.maps",
        "com.google.android.apps.photos",
        "com.google.android.apps.messaging",
        "com.google.android.dialer",
        "com.google.android.contacts",
        "com.google.android.calendar",
        "com.google.android.deskclock",
        "com.google.android.calculator",
        "com.google.android.keep",
        "com.google.android.apps.nbu.files",
        "com.android.chrome"
    )
    val hasSystemVendorPrefix = p.startsWith("com.android.") ||
        p.startsWith("com.sec.android.") ||
        p.startsWith("com.samsung.android.") ||
        p.startsWith("com.miui.") ||
        p.startsWith("com.coloros.") ||
        p.startsWith("com.oplus.") ||
        p.startsWith("com.vivo.") ||
        p.startsWith("com.oneplus.")

    val isSystemApp = !app.canUninstall || hasSystemVendorPrefix || p in knownCoreSystemPkgs
    if (!isSystemApp) return null

    val keepOwnLogo = listOf(
        "youtube", "facebook", "instagram", "whatsapp", "spotify", "netflix",
        "linkedin", "microsoft", "onedrive", "office", "outlook", "gemini",
        "drive", "docs", "sheets", "meet", "googlequicksearchbox"
    )
    if (keepOwnLogo.any { p.contains(it) }) return null

    return when {
        p.contains("dialer") || p.contains("incallui") || p == "com.android.phone" ||
            l == "phone" || l == "call" -> SystemIosIconType.PHONE

        p.contains("messaging") || p == "com.android.mms" ||
            l == "messages" || l == "messaging" -> SystemIosIconType.MESSAGES

        (p.contains("camera") && !p.contains("scanner")) ||
            l == "camera" -> SystemIosIconType.CAMERA

        p.contains("gallery") || p == "com.google.android.apps.photos" ||
            l == "gallery" || l == "photos" -> SystemIosIconType.PHOTOS

        p == "com.android.settings" || p.endsWith(".settings") ||
            l == "settings" -> SystemIosIconType.SETTINGS

        p.contains("deskclock") || p.contains("clockpackage") ||
            l == "clock" -> SystemIosIconType.CLOCK

        p.contains("calculator") || p.contains("popupcalculator") ||
            l == "calculator" -> SystemIosIconType.CALCULATOR

        p.contains(".contacts") || p == "com.android.contacts" ||
            l == "contacts" -> SystemIosIconType.CONTACTS

        p.contains(".calendar") || p == "com.android.calendar" ||
            l == "calendar" -> SystemIosIconType.CALENDAR

        p.contains("myfiles") || p.contains("documentsui") || p == "com.google.android.apps.nbu.files" ||
            l == "my files" || l == "files" -> SystemIosIconType.FILES

        p.contains("sbrowser") || p == "com.android.browser" || p == "com.android.chrome" ||
            l == "internet" || l == "samsung internet" || l == "chrome" -> SystemIosIconType.BROWSER

        p == "com.google.android.gm" || p.contains(".email") ||
            l == "gmail" || l == "email" || l == "mail" -> SystemIosIconType.MAIL

        p == "com.google.android.apps.maps" || l == "maps" -> SystemIosIconType.MAPS

        p.contains("weather") || l == "weather" -> SystemIosIconType.WEATHER

        p.contains("notes") || p == "com.google.android.keep" ||
            l == "notes" || l == "samsung notes" -> SystemIosIconType.NOTES

        p.contains("voicerecorder") || p.contains("soundrecorder") ||
            l == "voice recorder" || l == "recorder" -> SystemIosIconType.RECORDER

        p == "com.android.vending" || p.contains("samsungapps") ||
            l == "play store" || l == "galaxy store" -> SystemIosIconType.STORE

        p.contains("compass") || l == "compass" -> SystemIosIconType.COMPASS

        else -> null
    }
}

private fun sampleEdgeFillColor(bmp: ImageBitmap): Color {
    return runCatching {
        val w = bmp.width
        val h = bmp.height
        if (w < 8 || h < 8) return Color.White
        val px = IntArray(w * h)
        bmp.readPixels(px)
        val coords = listOf(
            (w / 2) to 2, (w / 2) to (h - 3),
            2 to (h / 2), (w - 3) to (h / 2),
            (w / 4) to 3, (w * 3 / 4) to 3
        )
        var rSum = 0L; var gSum = 0L; var bSum = 0L; var cnt = 0L
        for ((x, y) in coords) {
            val c = px[y * w + x]
            if (((c ushr 24) and 0xFF) > 210) {
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
                cnt++
            }
        }
        if (cnt > 0L) {
            val r = (rSum / cnt).toInt().coerceIn(0, 255)
            val g = (gSum / cnt).toInt().coerceIn(0, 255)
            val b = (bSum / cnt).toInt().coerceIn(0, 255)
            // Snap slightly dull off-white edges to pure luminous iPhone White!
            if (r > 224 && g > 224 && b > 224) Color.White
            else Color(red = r, green = g, blue = b, alpha = 255)
        } else Color.White
    }.getOrDefault(Color.White)
}

@Composable
fun IosAppIconView(
    app: HomeAppItem,
    size: Dp,
    useIphoneIcons: Boolean,
    modifier: Modifier = Modifier
) {
    val _voidState = LocalVoidDesign.current
    if (_voidState.enabled) {
        VoidThemedAppIcon(
            app = app,
            size = size,
            theme = _voidState.iconTheme,
            cornerPercent = _voidState.iconCornerPercent, modifier = modifier
        )
        return
    }
    val corner = (size.value * 0.228f).dp
    val shape = RoundedCornerShape(corner)
    val sysType = remember(app.pkg, app.name, app.canUninstall, useIphoneIcons) {
        if (useIphoneIcons) detectSystemIosIcon(app) else null
    }

    if (sysType != null) {
        SystemIphone27IconArt(type = sysType, size = size, shape = shape, modifier = modifier)
    } else {
        // WhatsApp-grade vivid pop + pure luminous iPhone white for all downloaded apps
        val iconBright = LocalIconBrightness.current
        val iconFilter = rememberIphoneIconVividFilter(iconBright)
        val bgFill = remember(app.pkg) { ExtractedIosIconCache.getOrSampleEdgeColor(app.pkg, app.icon) }
        val isWhiteBg = bgFill == Color.White
        val rimBrush = remember(isWhiteBg) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isWhiteBg) 0.95f else 0.58f),
                    Color.White.copy(alpha = if (isWhiteBg) 0.42f else 0.14f),
                    if (isWhiteBg) Color(0xFFDDE3EE).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.24f)
                )
            )
        }

        Box(
            modifier = modifier
                .size(size)
                .shadow(
                    elevation = 5.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.32f)
                )
                .clip(shape)
                .background(
                    if (isWhiteBg) Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFAFBFD), Color(0xFFF3F6FB)))
                    else Brush.verticalGradient(listOf(bgFill, bgFill))
                )
                .border(0.85.dp, rimBrush, shape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.name,
                contentScale = ContentScale.Crop,
                colorFilter = iconFilter,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SystemIphone27IconArt(
    type: SystemIosIconType,
    size: Dp,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val nowCal = remember { Calendar.getInstance() }
    val dayNum = remember { nowCal.get(Calendar.DAY_OF_MONTH).toString() }
    val dayName = remember {
        val days = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
        days[(nowCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
    }
    val curHour = remember { nowCal.get(Calendar.HOUR) }
    val curMin = remember { nowCal.get(Calendar.MINUTE) }
    val curSec = remember { nowCal.get(Calendar.SECOND) }

    val rimBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.72f),
                Color.White.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.30f)
            )
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 5.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.34f)
            )
            .clip(shape)
            .border(0.85.dp, rimBrush, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.5f

            // Pure luminous iPhone Ceramic White gradient used across all white system icons
            val iphoneCeramicWhite = Brush.verticalGradient(
                listOf(Color(0xFFFFFFFF), Color(0xFFFCFDFF), Color(0xFFF2F5FA))
            )

            when (type) {
                SystemIosIconType.PHONE -> {
                    // Electric WhatsApp-matching vivid iOS green (zero milky haze!)
                    drawRect(
                        Brush.verticalGradient(listOf(Color(0xFF39F65F), Color(0xFF1AD643), Color(0xFF0BB832)))
                    )
                    drawPhoneHandset(cx, cy + h * 0.02f, w * 0.56f, Color.Black.copy(alpha = 0.14f))
                    drawPhoneHandset(cx, cy, w * 0.56f, Color.White)
                }

                SystemIosIconType.MESSAGES -> {
                    // Electric WhatsApp-matching vivid iOS green
                    drawRect(
                        Brush.verticalGradient(listOf(Color(0xFF3AF760), Color(0xFF1BD744), Color(0xFF0BB832)))
                    )
                    drawOval(Color.Black.copy(alpha = 0.12f), Offset(w * 0.17f, h * 0.23f), Size(w * 0.66f, h * 0.50f))
                    drawOval(Color.White, Offset(w * 0.17f, h * 0.20f), Size(w * 0.66f, h * 0.50f))
                    val tail = Path().apply {
                        moveTo(w * 0.34f, h * 0.63f)
                        lineTo(w * 0.20f, h * 0.79f)
                        lineTo(w * 0.48f, h * 0.67f)
                        close()
                    }
                    drawPath(tail, Color.White)
                }

                SystemIosIconType.CAMERA -> {
                    // Crisp luminous Apple Pearl White-Silver backdrop
                    drawRect(
                        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE6EAF2), Color(0xFFC5CCD8)))
                    )
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.20f),
                        Offset(w * 0.13f, h * 0.29f),
                        Size(w * 0.74f, h * 0.49f),
                        CornerRadius(w * 0.11f, w * 0.11f)
                    )
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF333742), Color(0xFF14171D))),
                        Offset(w * 0.13f, h * 0.26f),
                        Size(w * 0.74f, h * 0.49f),
                        CornerRadius(w * 0.11f, w * 0.11f)
                    )
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF3C414D), Color(0xFF1D2028))),
                        Offset(w * 0.33f, h * 0.18f),
                        Size(w * 0.34f, h * 0.13f),
                        CornerRadius(w * 0.045f, w * 0.045f)
                    )
                    drawRoundRect(Color(0xFF565C6B), Offset(w * 0.19f, h * 0.22f), Size(w * 0.09f, h * 0.05f), CornerRadius(w * 0.02f, w * 0.02f))
                    drawCircle(Color(0xFFFFD60A), w * 0.035f, Offset(w * 0.76f, h * 0.36f))
                    drawCircle(Brush.linearGradient(listOf(Color(0xFFEDF1F7), Color(0xFF7D8594))), w * 0.195f, Offset(cx, h * 0.51f))
                    drawCircle(Color(0xFF0A0D14), w * 0.158f, Offset(cx, h * 0.51f))
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color(0xFF3E8EFF), Color(0xFF123688), Color(0xFF070C1E)),
                            Offset(cx - w * 0.03f, h * 0.48f),
                            w * 0.13f
                        ),
                        w * 0.115f,
                        Offset(cx, h * 0.51f)
                    )
                    drawCircle(Color(0xFFA8ECFF).copy(alpha = 0.85f), w * 0.032f, Offset(cx - w * 0.04f, h * 0.47f))
                    drawCircle(Color(0xFFD6B0FF).copy(alpha = 0.55f), w * 0.018f, Offset(cx + w * 0.045f, h * 0.545f))
                }

                SystemIosIconType.PHOTOS -> {
                    drawRect(iphoneCeramicWhite)
                    val petalColors = listOf(
                        Color(0xFFFF2D20), Color(0xFFFF8C00), Color(0xFFFFCC00), Color(0xFF24D848),
                        Color(0xFF00C7BE), Color(0xFF007AFF), Color(0xFF5856D6), Color(0xFFBF38FF)
                    )
                    for (i in 0 until 8) {
                        rotate(degrees = i * 45f, pivot = Offset(cx, cy)) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(petalColors[i], petalColors[i].copy(alpha = 0.82f))
                                ),
                                topLeft = Offset(cx - w * 0.092f, h * 0.105f),
                                size = Size(w * 0.184f, h * 0.335f),
                                cornerRadius = CornerRadius(w * 0.092f, w * 0.092f)
                            )
                        }
                    }
                    drawCircle(Color.White, w * 0.065f, Offset(cx, cy))
                }

                SystemIosIconType.SETTINGS -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFFF6F8FC), Color(0xFFC2C9D6), Color(0xFF8C94A4))))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFF393E49), Color(0xFF191C22))), w * 0.405f, Offset(cx, cy))
                    for (i in 0 until 18) {
                        val ang = Math.toRadians(i * 20.0)
                        drawLine(
                            color = Color(0xFFF2F5FA),
                            start = Offset(cx + (cos(ang) * w * 0.30f).toFloat(), cy + (sin(ang) * w * 0.30f).toFloat()),
                            end = Offset(cx + (cos(ang) * w * 0.385f).toFloat(), cy + (sin(ang) * w * 0.385f).toFloat()),
                            strokeWidth = w * 0.044f,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFFE7ECF4), Color(0xFF9EA6B5))), w * 0.31f, Offset(cx, cy), style = Stroke(width = w * 0.066f))
                    for (i in 0 until 6) {
                        val ang = Math.toRadians(i * 60.0)
                        drawLine(
                            color = Color(0xFFECEFF6),
                            start = Offset(cx + (cos(ang) * w * 0.10f).toFloat(), cy + (sin(ang) * w * 0.10f).toFloat()),
                            end = Offset(cx + (cos(ang) * w * 0.27f).toFloat(), cy + (sin(ang) * w * 0.27f).toFloat()),
                            strokeWidth = w * 0.048f,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFFD7DDE8), Color(0xFF8D95A5))), w * 0.15f, Offset(cx, cy))
                    drawCircle(Color(0xFF1D2027), w * 0.075f, Offset(cx, cy))
                }

                SystemIosIconType.CLOCK -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF1F2127), Color(0xFF090A0D))))
                    drawCircle(Color.White, w * 0.425f, Offset(cx, cy))
                    for (i in 0 until 12) {
                        val ang = Math.toRadians(i * 30.0 - 90.0)
                        val isCardinal = i % 3 == 0
                        val rOut = w * 0.375f
                        val rIn = if (isCardinal) w * 0.295f else w * 0.322f
                        drawLine(
                            color = Color(0xFF111215),
                            start = Offset(cx + (cos(ang) * rIn).toFloat(), cy + (sin(ang) * rIn).toFloat()),
                            end = Offset(cx + (cos(ang) * rOut).toFloat(), cy + (sin(ang) * rOut).toFloat()),
                            strokeWidth = if (isCardinal) w * 0.034f else w * 0.018f,
                            cap = StrokeCap.Round
                        )
                    }
                    val hAng = Math.toRadians((curHour + curMin / 60.0) * 30.0 - 90.0)
                    val mAng = Math.toRadians(curMin * 6.0 - 90.0)
                    val sAng = Math.toRadians(curSec * 6.0 - 90.0)
                    drawLine(
                        Color(0xFF0E0F12), Offset(cx, cy),
                        Offset(cx + (cos(hAng) * w * 0.20f).toFloat(), cy + (sin(hAng) * w * 0.20f).toFloat()),
                        w * 0.044f, StrokeCap.Round
                    )
                    drawLine(
                        Color(0xFF0E0F12), Offset(cx, cy),
                        Offset(cx + (cos(mAng) * w * 0.305f).toFloat(), cy + (sin(mAng) * w * 0.305f).toFloat()),
                        w * 0.032f, StrokeCap.Round
                    )
                    drawLine(
                        Color(0xFFFF9500),
                        Offset(cx - (cos(sAng) * w * 0.07f).toFloat(), cy - (sin(sAng) * w * 0.07f).toFloat()),
                        Offset(cx + (cos(sAng) * w * 0.335f).toFloat(), cy + (sin(sAng) * w * 0.335f).toFloat()),
                        w * 0.018f, StrokeCap.Round
                    )
                    drawCircle(Color(0xFFFF9500), w * 0.030f, Offset(cx, cy))
                    drawCircle(Color.White, w * 0.013f, Offset(cx, cy))
                }

                SystemIosIconType.CALCULATOR -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF23252B), Color(0xFF0C0D10))))
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF3A3D46), Color(0xFF22242B))),
                        Offset(w * 0.14f, h * 0.13f),
                        Size(w * 0.72f, h * 0.20f),
                        CornerRadius(w * 0.055f, w * 0.055f)
                    )
                    val r = w * 0.146f
                    val lx = w * 0.32f; val rx = w * 0.68f
                    val ty = h * 0.51f; val by = h * 0.79f
                    drawCircle(Color(0xFF474A54), r, Offset(lx, ty))
                    drawCircle(Color(0xFF474A54), r, Offset(rx, ty))
                    drawCircle(Color(0xFF474A54), r, Offset(lx, by))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFB020), Color(0xFFFF8800))), r, Offset(rx, by))

                    val sw = w * 0.035f
                    val s = w * 0.070f
                    drawLine(Color.White, Offset(lx - s, ty), Offset(lx + s, ty), sw, StrokeCap.Round)
                    drawLine(Color.White, Offset(lx, ty - s), Offset(lx, ty + s), sw, StrokeCap.Round)
                    drawLine(Color.White, Offset(rx - s, ty), Offset(rx + s, ty), sw, StrokeCap.Round)
                    val ms = s * 0.78f
                    drawLine(Color.White, Offset(lx - ms, by - ms), Offset(lx + ms, by + ms), sw, StrokeCap.Round)
                    drawLine(Color.White, Offset(lx + ms, by - ms), Offset(lx - ms, by + ms), sw, StrokeCap.Round)
                    drawLine(Color.White, Offset(rx - s, by - s * 0.42f), Offset(rx + s, by - s * 0.42f), sw, StrokeCap.Round)
                    drawLine(Color.White, Offset(rx - s, by + s * 0.42f), Offset(rx + s, by + s * 0.42f), sw, StrokeCap.Round)
                }

                SystemIosIconType.CONTACTS -> {
                    drawRect(iphoneCeramicWhite)
                    val tabColors = listOf(Color(0xFFFF3B30), Color(0xFFFF9500), Color(0xFF28D74B), Color(0xFF007AFF))
                    tabColors.forEachIndexed { idx, col ->
                        drawRoundRect(
                            col,
                            Offset(w * 0.84f, h * (0.09f + idx * 0.215f)),
                            Size(w * 0.16f, h * 0.185f),
                            CornerRadius(w * 0.03f, w * 0.03f)
                        )
                    }
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFF9EA4B2), Color(0xFF757B89))), w * 0.145f, Offset(w * 0.43f, h * 0.37f))
                    drawArc(
                        brush = Brush.verticalGradient(listOf(Color(0xFF9CA2B0), Color(0xFF727886))),
                        startAngle = 180f, sweepAngle = 180f, useCenter = true,
                        topLeft = Offset(w * 0.19f, h * 0.53f), size = Size(w * 0.48f, h * 0.36f)
                    )
                }

                SystemIosIconType.CALENDAR -> {
                    drawRect(iphoneCeramicWhite)
                    drawRect(Brush.verticalGradient(listOf(Color(0xFFFF453A), Color(0xFFE62018))), Offset.Zero, Size(w, h * 0.31f))
                }

                SystemIosIconType.FILES -> {
                    drawRect(iphoneCeramicWhite)
                    val tab = Path().apply {
                        moveTo(w * 0.13f, h * 0.33f)
                        lineTo(w * 0.13f, h * 0.225f)
                        lineTo(w * 0.41f, h * 0.225f)
                        lineTo(w * 0.49f, h * 0.31f)
                        lineTo(w * 0.87f, h * 0.31f)
                        lineTo(w * 0.87f, h * 0.39f)
                        lineTo(w * 0.13f, h * 0.39f)
                        close()
                    }
                    drawPath(tab, Color(0xFF0F7FFF))
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF42C8FF), Color(0xFF007AFF), Color(0xFF0056E0))),
                        Offset(w * 0.13f, h * 0.32f),
                        Size(w * 0.74f, h * 0.47f),
                        CornerRadius(w * 0.095f, w * 0.095f)
                    )
                    drawLine(Color.White.copy(alpha = 0.55f), Offset(w * 0.18f, h * 0.375f), Offset(w * 0.82f, h * 0.375f), w * 0.018f, StrokeCap.Round)
                }

                SystemIosIconType.BROWSER -> {
                    drawRect(iphoneCeramicWhite)
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0xFF33CEFF), Color(0xFF007AFF), Color(0xFF004CD6))),
                        w * 0.415f, Offset(cx, cy)
                    )
                    for (i in 0 until 24) {
                        val ang = Math.toRadians(i * 15.0)
                        val rOut = w * 0.385f
                        val rIn = if (i % 2 == 0) w * 0.32f else w * 0.348f
                        drawLine(
                            color = Color.White.copy(alpha = if (i % 2 == 0) 0.96f else 0.62f),
                            start = Offset(cx + (cos(ang) * rIn).toFloat(), cy + (sin(ang) * rIn).toFloat()),
                            end = Offset(cx + (cos(ang) * rOut).toFloat(), cy + (sin(ang) * rOut).toFloat()),
                            strokeWidth = w * 0.016f,
                            cap = StrokeCap.Round
                        )
                    }
                    val redNeedle = Path().apply {
                        moveTo(cx + w * 0.215f, cy - h * 0.215f)
                        lineTo(cx + w * 0.054f, cy + h * 0.054f)
                        lineTo(cx - w * 0.054f, cy - h * 0.054f)
                        close()
                    }
                    val whiteNeedle = Path().apply {
                        moveTo(cx - w * 0.215f, cy + h * 0.215f)
                        lineTo(cx + w * 0.054f, cy + h * 0.054f)
                        lineTo(cx - w * 0.054f, cy - h * 0.054f)
                        close()
                    }
                    drawPath(redNeedle, Color(0xFFFF2D20))
                    drawPath(whiteNeedle, Color.White)
                    drawCircle(Color(0xFFF0F2F7), w * 0.032f, Offset(cx, cy))
                }

                SystemIosIconType.MAIL -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF0066F5), Color(0xFF289EFF), Color(0xFF56CEFF))))
                    drawRoundRect(Color.Black.copy(alpha = 0.14f), Offset(w * 0.14f, h * 0.30f), Size(w * 0.72f, h * 0.45f), CornerRadius(w * 0.07f, w * 0.07f))
                    drawRoundRect(Color.White, Offset(w * 0.14f, h * 0.27f), Size(w * 0.72f, h * 0.45f), CornerRadius(w * 0.07f, w * 0.07f))
                    val flap = Path().apply {
                        moveTo(w * 0.16f, h * 0.29f)
                        lineTo(cx, h * 0.545f)
                        lineTo(w * 0.84f, h * 0.29f)
                    }
                    drawPath(flap, Color(0xFF1482FF), style = Stroke(width = w * 0.040f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }

                SystemIosIconType.MAPS -> {
                    drawRect(Color(0xFFFAF8F2))
                    drawRect(Color(0xFF39DE66), Offset(0f, h * 0.56f), Size(w * 0.48f, h * 0.44f))
                    drawRect(Color(0xFF38C4FF), Offset(w * 0.62f, 0f), Size(w * 0.38f, h * 0.46f))
                    drawLine(Color.White, Offset(0f, h * 0.48f), Offset(w, h * 0.48f), w * 0.12f)
                    drawLine(Color(0xFFFFCC00), Offset(w * 0.48f, 0f), Offset(w * 0.48f, h), w * 0.10f)
                    drawCircle(Color.White, w * 0.205f, Offset(w * 0.48f, h * 0.48f))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFF2496FF), Color(0xFF0062E6))), w * 0.168f, Offset(w * 0.48f, h * 0.48f))
                    val arrow = Path().apply {
                        moveTo(w * 0.48f, h * 0.38f)
                        lineTo(w * 0.558f, h * 0.558f)
                        lineTo(w * 0.48f, h * 0.515f)
                        lineTo(w * 0.402f, h * 0.558f)
                        close()
                    }
                    drawPath(arrow, Color.White)
                }

                SystemIosIconType.WEATHER -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF0B5CE5), Color(0xFF289BFF), Color(0xFF66CEFF))))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFEA45), Color(0xFFFFB300), Color.Transparent), Offset(w * 0.36f, h * 0.37f), w * 0.30f), w * 0.30f, Offset(w * 0.36f, h * 0.37f))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFF04D), Color(0xFFFFAA00))), w * 0.18f, Offset(w * 0.36f, h * 0.37f))
                    drawCircle(Color.White, w * 0.155f, Offset(w * 0.43f, h * 0.56f))
                    drawCircle(Color.White, w * 0.198f, Offset(w * 0.59f, h * 0.53f))
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color.White, Color(0xFFEAF4FF))),
                        Offset(w * 0.26f, h * 0.52f),
                        Size(w * 0.52f, h * 0.22f),
                        CornerRadius(w * 0.11f, w * 0.11f)
                    )
                }

                SystemIosIconType.NOTES -> {
                    drawRect(iphoneCeramicWhite)
                    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFDF2B), Color(0xFFF5B200))), Offset.Zero, Size(w, h * 0.29f))
                    for (x in 1..7) {
                        drawCircle(Color(0xFFD2D6DF), w * 0.018f, Offset(w * (x * 0.125f), h * 0.33f))
                    }
                    for (i in 1..3) {
                        val y = h * (0.35f + i * 0.17f)
                        drawLine(Color(0xFFD8DCE5), Offset(w * 0.12f, y), Offset(w * 0.88f, y), w * 0.022f)
                    }
                }

                SystemIosIconType.RECORDER -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF1F2127), Color(0xFF0A0B0E))))
                    drawLine(Color.White.copy(alpha = 0.25f), Offset(w * 0.10f, cy), Offset(w * 0.90f, cy), w * 0.014f)
                    val heights = listOf(0.14f, 0.34f, 0.58f, 0.28f, 0.66f, 0.44f, 0.22f, 0.48f, 0.18f)
                    val startX = w * 0.16f
                    val gap = w * 0.085f
                    heights.forEachIndexed { idx, hf ->
                        val barH = h * hf
                        drawLine(
                            color = Color(0xFFFF2D20),
                            start = Offset(startX + idx * gap, cy - barH * 0.5f),
                            end = Offset(startX + idx * gap, cy + barH * 0.5f),
                            strokeWidth = w * 0.034f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                SystemIosIconType.STORE -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF24BEFF), Color(0xFF0077FF), Color(0xFF004FE0))))
                    drawLine(Color.White, Offset(cx, h * 0.21f), Offset(w * 0.24f, h * 0.75f), w * 0.078f, StrokeCap.Round)
                    drawLine(Color.White, Offset(cx, h * 0.21f), Offset(w * 0.76f, h * 0.75f), w * 0.078f, StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.19f, h * 0.59f), Offset(w * 0.81f, h * 0.59f), w * 0.078f, StrokeCap.Round)
                }

                SystemIosIconType.COMPASS -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF23252C), Color(0xFF0B0C0F))))
                    drawCircle(Color.White.copy(alpha = 0.90f), w * 0.39f, Offset(cx, cy), style = Stroke(width = w * 0.025f))
                    val n1 = Path().apply { moveTo(cx, h * 0.18f); lineTo(cx + w * 0.066f, cy); lineTo(cx - w * 0.066f, cy); close() }
                    val n2 = Path().apply { moveTo(cx, h * 0.82f); lineTo(cx + w * 0.066f, cy); lineTo(cx - w * 0.066f, cy); close() }
                    drawPath(n1, Color(0xFFFF2D20))
                    drawPath(n2, Color.White)
                    drawCircle(Color(0xFF1D1F25), w * 0.03f, Offset(cx, cy))
                }
            }
        }

        if (type == SystemIosIconType.CALENDAR) {
            Text(
                text = dayName,
                color = Color.White,
                fontSize = (size.value * 0.145f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer { translationY = size.value * 0.07f }
            )
            Text(
                text = dayNum,
                color = Color(0xFF111216),
                fontSize = (size.value * 0.45f).sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { translationY = -size.value * 0.04f }
            )
        }
    }
}

private fun DrawScope.drawPhoneHandset(cx: Float, cy: Float, span: Float, color: Color) {
    val r = span * 0.5f
    val path = Path().apply {
        moveTo(cx - r * 0.72f, cy - r * 0.68f)
        cubicTo(cx - r * 0.92f, cy - r * 0.45f, cx - r * 0.85f, cy + r * 0.05f, cx - r * 0.42f, cy + r * 0.48f)
        cubicTo(cx + r * 0.02f, cy + r * 0.90f, cx + r * 0.52f, cy + r * 0.95f, cx + r * 0.75f, cy + r * 0.72f)
        lineTo(cx + r * 0.88f, cy + r * 0.52f)
        cubicTo(cx + r * 0.94f, cy + r * 0.42f, cx + r * 0.88f, cy + r * 0.32f, cx + r * 0.76f, cy + r * 0.26f)
        lineTo(cx + r * 0.52f, cy + r * 0.16f)
        cubicTo(cx + r * 0.42f, cy + r * 0.12f, cx + r * 0.34f, cy + r * 0.16f, cx + r * 0.26f, cy + r * 0.24f)
        lineTo(cx + r * 0.18f, cy + r * 0.30f)
        cubicTo(cx - r * 0.02f, cy + r * 0.18f, cx - r * 0.18f, cy + r * 0.02f, cx - r * 0.30f, cy - r * 0.18f)
        lineTo(cx - r * 0.24f, cy - r * 0.26f)
        cubicTo(cx - r * 0.16f, cy - r * 0.34f, cx - r * 0.12f, cy - r * 0.42f, cx - r * 0.16f, cy - r * 0.52f)
        lineTo(cx - r * 0.26f, cy - r * 0.76f)
        cubicTo(cx - r * 0.32f, cy - r * 0.88f, cx - r * 0.42f, cy - r * 0.94f, cx - r * 0.52f, cy - r * 0.88f)
        close()
    }
    drawPath(path, color)
}
