package com.vanraj.ios26

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class IosWidgetType(val title: String) {
    WEATHER("Weather"),
    BATTERY("Battery"),
    CLOCK("Clock"),
    SUGGESTIONS("Siri Suggestions")
}

private enum class WidgetPopupMode {
    MENU, ADD_WIDGET, CUSTOMIZE, EDIT_PAGES
}

private val widgetColorSwatches = listOf(
    0x00000000L, 0xFF1C1C1EL, 0xFFFFFFFFL, 0xFFFF3B30L, 0xFFFF9500L, 0xFFFFCC00L, 0xFF34C759L,
    0xFF00C7BEL, 0xFF30B0C7L, 0xFF0A84FFL, 0xFF5856D6L, 0xFFAF52DEL, 0xFFFF2D55L, 0xFFA2845EL
)

@Composable
fun IosTodayWidgetPage(
    timeStr: String,
    dateStr: String,
    batteryPct: Int,
    suggestions: List<HomeAppItem>,
    lockState: LockCustomState,
    onUpdateLockState: (LockCustomState) -> Unit,
    onOpenLockScreen: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenSearch: () -> Unit,
    onWidgetModalChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val clockFont = rememberIosClockFont()
    val clockNumFont = rememberIosNumberCornerFont()
    val iosMediumFont = rememberIosTextFont(semiBold = false)
    val iosSemiFont = rememberIosTextFont(semiBold = true)

    var showWeather by remember { mutableStateOf(true) }
    var showBattery by remember { mutableStateOf(true) }
    var showClock by remember { mutableStateOf(true) }
    var showSuggestions by remember { mutableStateOf(true) }
    var useAnalogClock by remember { mutableStateOf(false) }

    var openedWidget by remember { mutableStateOf<IosWidgetType?>(null) }
    var popupMode by remember { mutableStateOf(WidgetPopupMode.MENU) }
    var highlightedMenuIdx by remember { mutableIntStateOf(0) }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && WallpaperStore.savePickedWallpaper(context, uri)) {
            onUpdateLockState(lockState.copy(wallpaperVersion = lockState.wallpaperVersion + 1))
        }
    }

    LaunchedEffect(openedWidget) {
        onWidgetModalChanged(openedWidget != null)
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val hhmm = remember(nowMillis) { SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(nowMillis)) }
    val secStr = remember(nowMillis) { cal.get(Calendar.SECOND).toString() }
    val widgetTint = if (lockState.widgetTintArgb == 0L) Color.Transparent else Color(lockState.widgetTintArgb).copy(alpha = 0.28f)
    val iconSize = lockState.iconSizeDp.coerceIn(44f, 76f).dp
    val iconCorner = (lockState.iconSizeDp * 0.24f).dp

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (showWeather) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth().height(158.dp),
                cornerRadius = 28.dp, glassAlpha = lockState.glassAlpha, borderAlpha = lockState.borderAlpha, tintColor = widgetTint,
                onClick = { openedWidget = IosWidgetType.WEATHER; popupMode = WidgetPopupMode.MENU; highlightedMenuIdx = 0 }
            ) { IosWeatherHourlyContent(clockNumFont, iosSemiFont, iosMediumFont) }
        }

        if (showBattery || showClock) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (showBattery) {
                    LiquidGlassSurface(
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        cornerRadius = 28.dp, glassAlpha = lockState.glassAlpha, borderAlpha = lockState.borderAlpha, tintColor = widgetTint,
                        onClick = { openedWidget = IosWidgetType.BATTERY; popupMode = WidgetPopupMode.MENU; highlightedMenuIdx = 0 }
                    ) { IosBatteryWidgetContent(batteryPct, clockNumFont) }
                }
                if (showClock) {
                    LiquidGlassSurface(
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        cornerRadius = 28.dp, glassAlpha = lockState.glassAlpha, borderAlpha = lockState.borderAlpha, tintColor = widgetTint,
                        onClick = { openedWidget = IosWidgetType.CLOCK; popupMode = WidgetPopupMode.MENU; highlightedMenuIdx = 0 }
                    ) {
                        if (useAnalogClock) IosAnalogClockContent(cal, clockNumFont)
                        else IosBezelDigitalClockContent(hhmm, secStr, clockFont, iosSemiFont)
                    }
                }
            }
        }

        if (showSuggestions && suggestions.isNotEmpty()) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp, glassAlpha = lockState.glassAlpha, borderAlpha = lockState.borderAlpha, tintColor = widgetTint,
                onClick = { openedWidget = IosWidgetType.SUGGESTIONS; popupMode = WidgetPopupMode.MENU; highlightedMenuIdx = 0 }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    suggestions.take(8).chunked(4).forEach { rowApps ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            rowApps.forEach { app ->
                                Box(modifier = Modifier.clickable { launchAppFromWidget(context, app.pkg) }) {
                                    IosAppIconView(app = app, size = iconSize.coerceAtMost(58.dp), useIphoneIcons = lockState.useIphoneIcons)
                                }
                            }
                            repeat(4 - rowApps.size) { Spacer(Modifier.size(iconSize)) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    // Exact Image 1 (186230.jpg) Liquid Glass Popup when any Widget is tapped!
    if (openedWidget != null) {
        Dialog(onDismissRequest = { openedWidget = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val animScale = remember { Animatable(0.76f) }
            val animAlpha = remember { Animatable(0f) }
            LaunchedEffect(openedWidget) {
                animScale.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow * lockState.animationSpeed))
            }
            LaunchedEffect(openedWidget) {
                animAlpha.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium))
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f * animAlpha.value))
                    .clickable { openedWidget = null }
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                // Vivid Curved Liquid-Glass Floating Card (matching Image 1!)
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { scaleX = animScale.value; scaleY = animScale.value; alpha = animAlpha.value }
                        .pointerInput(Unit) {
                            var dragY = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dragY = 0f },
                                onDragEnd = { if (dragY > 130f) openedWidget = null; dragY = 0f },
                                onVerticalDrag = { _, amt -> if (amt > 0f) dragY += amt }
                            )
                        }
                        .clickable(enabled = false) {},
                    cornerRadius = 34.dp,
                    glassAlpha = (lockState.glassAlpha + 0.04f).coerceIn(0.14f, 0.36f),
                    borderAlpha = (lockState.borderAlpha + 0.25f).coerceAtMost(0.98f),
                    tintColor = widgetTint
                ) {
                    when (popupMode) {
                        WidgetPopupMode.MENU -> {
                            // Exact 4-row iOS 26 Liquid Glass Menu from Image 1
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LiquidPopupMenuItem(
                                    icon = Icons.Rounded.AddToPhotos,
                                    label = "Add Widget",
                                    highlighted = highlightedMenuIdx == 0,
                                    fontFamily = iosSemiFont
                                ) { highlightedMenuIdx = 0; popupMode = WidgetPopupMode.ADD_WIDGET }

                                LiquidPopupMenuItem(
                                    icon = Icons.Rounded.Brush,
                                    label = "Customize",
                                    highlighted = highlightedMenuIdx == 1,
                                    fontFamily = iosSemiFont
                                ) { highlightedMenuIdx = 1; popupMode = WidgetPopupMode.CUSTOMIZE }

                                LiquidPopupMenuItem(
                                    icon = Icons.Rounded.Wallpaper,
                                    label = "Edit Wallpaper",
                                    highlighted = highlightedMenuIdx == 2,
                                    fontFamily = iosSemiFont
                                ) { highlightedMenuIdx = 2; wallpaperPicker.launch("image/*"); openedWidget = null }

                                LiquidPopupMenuItem(
                                    icon = Icons.Rounded.Layers,
                                    label = "Edit Pages",
                                    highlighted = highlightedMenuIdx == 3,
                                    fontFamily = iosSemiFont
                                ) { highlightedMenuIdx = 3; popupMode = WidgetPopupMode.EDIT_PAGES }
                            }
                        }

                        WidgetPopupMode.ADD_WIDGET -> {
                            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Add / Remove Widgets", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WidgetPillChip("Weather", showWeather, Modifier.weight(1f)) { showWeather = !showWeather }
                                    WidgetPillChip("Battery", showBattery, Modifier.weight(1f)) { showBattery = !showBattery }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WidgetPillChip("Clock", showClock, Modifier.weight(1f)) { showClock = !showClock }
                                    WidgetPillChip("Suggestions", showSuggestions, Modifier.weight(1f)) { showSuggestions = !showSuggestions }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WidgetPillChip("Digital Bezel", !useAnalogClock) { useAnalogClock = false }
                                    WidgetPillChip("Analog Dial", useAnalogClock) { useAnalogClock = true }
                                }
                                Box(modifier = Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF0A84FF)).clickable { openedWidget = null }, contentAlignment = Alignment.Center) {
                                    Text("Done", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        WidgetPopupMode.CUSTOMIZE -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Customize ${openedWidget?.title ?: "Widget"}", color = Color.White, fontSize = 17.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    widgetColorSwatches.chunked(7).forEach { rowColors ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            rowColors.forEach { argb ->
                                                val selected = lockState.widgetTintArgb == argb
                                                Box(
                                                    modifier = Modifier.size(28.dp).clip(CircleShape)
                                                        .background(if (argb == 0L) Color.White.copy(alpha = 0.25f) else Color(argb))
                                                        .border(if (selected) 2.5.dp else 1.dp, if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.65f), CircleShape)
                                                        .clickable { onUpdateLockState(lockState.copy(widgetTintArgb = argb)) },
                                                    contentAlignment = Alignment.Center
                                                ) { if (argb == 0L) Text("⊘", color = Color(0xFFFF3B30), fontSize = 14.sp) }
                                            }
                                        }
                                    }
                                }
                                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Widget Heavy Blur: ${lockState.widgetBlurDp.toInt()}dp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.widgetBlurDp, { onUpdateLockState(lockState.copy(widgetBlurDp = it.coerceIn(0f, 80f))) }, valueRange = 0f..80f)
                                    Text("Background Blur: ${lockState.todayBgBlurDp.toInt()}dp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.todayBgBlurDp, { onUpdateLockState(lockState.copy(todayBgBlurDp = it.coerceIn(0f, 80f))) }, valueRange = 0f..80f)
                                    Text("Waterdrop Strength: ${(lockState.waterdropStrength * 100).toInt()}%", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.waterdropStrength, { onUpdateLockState(lockState.copy(waterdropStrength = it.coerceIn(0.4f, 2.2f))) }, valueRange = 0.4f..2.2f)
                                    Text("Droplet Lens Rim: ${(lockState.waterdropRefraction * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.waterdropRefraction, { onUpdateLockState(lockState.copy(waterdropRefraction = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)
                                }
                                Box(modifier = Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF0A84FF)).clickable { openedWidget = null }, contentAlignment = Alignment.Center) {
                                    Text("Done", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        WidgetPopupMode.EDIT_PAGES -> {
                            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Edit Pages & Icons", color = Color.White, fontSize = 17.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                                Text("App Icon Size: ${lockState.iconSizeDp.toInt()}dp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Slider(lockState.iconSizeDp, { onUpdateLockState(lockState.copy(iconSizeDp = it.coerceIn(44f, 76f))) }, valueRange = 44f..76f)
                                Text("App Library Icon Size: ${lockState.appLibraryIconSizeDp.toInt()}dp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Slider(lockState.appLibraryIconSizeDp, { onUpdateLockState(lockState.copy(appLibraryIconSizeDp = it.coerceIn(36f, 62f))) }, valueRange = 36f..62f)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WidgetPillChip(if (lockState.showAppLabels) "Labels: ON" else "Labels: OFF", lockState.showAppLabels, Modifier.weight(1f)) {
                                        onUpdateLockState(lockState.copy(showAppLabels = !lockState.showAppLabels))
                                    }
                                    WidgetPillChip("Lock Screen", false, Modifier.weight(1f)) { openedWidget = null; onOpenLockScreen() }
                                }
                                Box(modifier = Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF0A84FF)).clickable { openedWidget = null }, contentAlignment = Alignment.Center) {
                                    Text("Done", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidPopupMenuItem(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    onClick: () -> Unit
) {
    val bgBrush = if (highlighted) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.22f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bgBrush)
            .then(if (highlighted) Modifier.border(1.dp, Color.White.copy(alpha = 0.48f), RoundedCornerShape(22.dp)) else Modifier)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 19.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.22f), Offset(0f, 2f), 6f))
        )
    }
}

@Composable
private fun IosWeatherHourlyContent(numberFont: androidx.compose.ui.text.font.FontFamily, semiFont: androidx.compose.ui.text.font.FontFamily, medFont: androidx.compose.ui.text.font.FontFamily) {
    val hours = listOf("21" to "23°", "22" to "23°", "23" to "22°", "00" to "21°", "01" to "20°", "02" to "19°")
    Column(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151C28).copy(alpha = 0.62f), Color(0xFF1F2B3E).copy(alpha = 0.56f)))).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text("Mehsana", color = Color.White, fontSize = 15.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                Text("23°", color = Color.White, fontSize = 38.sp, fontFamily = numberFont, fontWeight = FontWeight.SemiBold, lineHeight = 40.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("🌙", fontSize = 18.sp)
                Text("Few Clouds", color = Color.White, fontSize = 13.sp, fontFamily = semiFont, fontWeight = FontWeight.SemiBold)
                Text("H:31° L:18°", color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, fontFamily = medFont)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            hours.forEach { (hr, temp) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(hr, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, fontFamily = medFont)
                    Text("🌙", fontSize = 13.sp)
                    Text(temp, color = Color.White, fontSize = 12.sp, fontFamily = semiFont, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun IosBatteryWidgetContent(batteryPct: Int, numberFont: androidx.compose.ui.text.font.FontFamily) {
    val ringColor = when { batteryPct <= 20 -> Color(0xFFFF453A); batteryPct <= 45 -> Color(0xFFFFD60A); else -> Color(0xFF34C759) }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.Start) {
        Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color = Color.White.copy(alpha = 0.22f), style = stroke)
                drawArc(color = ringColor, startAngle = -90f, sweepAngle = 360f * (batteryPct.coerceIn(0, 100) / 100f), useCenter = false, style = stroke)
            }
            Text("📱", fontSize = 18.sp)
        }
        Text("$batteryPct%", color = Color.White, fontSize = 38.sp, fontFamily = numberFont, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun IosBezelDigitalClockContent(hhmm: String, secStr: String, clockFont: androidx.compose.ui.text.font.FontFamily, semiFont: androidx.compose.ui.text.font.FontFamily) {
    val textShadow = Shadow(color = Color.Black.copy(alpha = 0.24f), offset = Offset(0f, 3f), blurRadius = 8f)
    Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f; val cy = size.height / 2f
            val rx = size.width * 0.44f; val ry = size.height * 0.44f
            for (i in 0 until 48) {
                val angle = Math.toRadians((i * 7.5).toDouble())
                val c = cos(angle).toFloat(); val s = sin(angle).toFloat()
                val edgeScale = (1f / maxOf(abs(c), abs(s)).coerceAtLeast(0.72f)).coerceAtMost(1.04f)
                val ox = cx + c * rx * edgeScale; val oy = cy + s * ry * edgeScale
                val ix = cx + c * (rx * 0.87f) * edgeScale; val iy = cy + s * (ry * 0.87f) * edgeScale
                val major = i % 4 == 0
                drawLine(Color.White.copy(alpha = if (major) 0.88f else 0.42f), Offset(ix, iy), Offset(ox, oy), if (major) 2.dp.toPx() else 1.2.dp.toPx(), StrokeCap.Round)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("KOLKATA", color = Color.White.copy(alpha = 0.90f), fontSize = 12.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, style = TextStyle(shadow = textShadow))
            Text(hhmm, color = Color.White, fontSize = 50.sp, fontFamily = clockFont, fontWeight = FontWeight.Bold, lineHeight = 52.sp, style = TextStyle(shadow = textShadow))
            Text(secStr, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontFamily = semiFont, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun IosAnalogClockContent(cal: Calendar, numberFont: androidx.compose.ui.text.font.FontFamily) {
    val hour = cal.get(Calendar.HOUR); val minute = cal.get(Calendar.MINUTE); val second = cal.get(Calendar.SECOND)
    Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f; val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color.Black.copy(alpha = 0.28f), radius = radius, center = center)
            for (i in 0 until 60) {
                val rad = Math.toRadians((i * 6 - 90).toDouble())
                val isHr = i % 5 == 0
                drawLine(Color.White.copy(alpha = if (isHr) 0.92f else 0.38f), Offset(center.x + (cos(rad) * radius * if (isHr) 0.80f else 0.88f).toFloat(), center.y + (sin(rad) * radius * if (isHr) 0.80f else 0.88f).toFloat()), Offset(center.x + (cos(rad) * radius * 0.94f).toFloat(), center.y + (sin(rad) * radius * 0.94f).toFloat()), if (isHr) 2.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
            }
            val hrA = Math.toRadians(((hour + minute / 60.0) * 30.0 - 90.0))
            drawLine(Color.White, center, Offset(center.x + (cos(hrA) * radius * 0.48f).toFloat(), center.y + (sin(hrA) * radius * 0.48f).toFloat()), 4.dp.toPx(), StrokeCap.Round)
            val minA = Math.toRadians(((minute + second / 60.0) * 6.0 - 90.0))
            drawLine(Color.White, center, Offset(center.x + (cos(minA) * radius * 0.72f).toFloat(), center.y + (sin(minA) * radius * 0.72f).toFloat()), 3.dp.toPx(), StrokeCap.Round)
            val secA = Math.toRadians((second * 6.0 - 90.0))
            drawLine(Color(0xFFFF9500), center, Offset(center.x + (cos(secA) * radius * 0.82f).toFloat(), center.y + (sin(secA) * radius * 0.82f).toFloat()), 1.6.dp.toPx(), StrokeCap.Round)
            drawCircle(Color(0xFFFF9500), 3.5.dp.toPx(), center)
        }
        Text("12", color = Color.White, fontSize = 11.sp, fontFamily = numberFont, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
        Text("6", color = Color.White, fontSize = 11.sp, fontFamily = numberFont, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
    }
}

@Composable
private fun WidgetPillChip(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(if (active) Color(0xFF0A84FF).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.16f)).border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

private fun launchAppFromWidget(context: Context, pkg: String) {
    runCatching { context.packageManager.getLaunchIntentForPackage(pkg)?.let { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(it) } }
}
