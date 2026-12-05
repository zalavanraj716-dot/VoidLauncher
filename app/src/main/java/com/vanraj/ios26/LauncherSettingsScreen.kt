package com.vanraj.ios26
import kotlin.math.roundToInt

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LauncherSettingsScreen(
    apps: List<HomeAppItem> = emptyList(),
    lockState: LockCustomState,
    depthSubjectBitmap: ImageBitmap? = null,
    onUpdateLockState: (LockCustomState) -> Unit,
    onRequestPickWallpaper: (WallpaperTarget) -> Unit = {},
    onOpenLockScreen: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val semiFont = rememberIosTextFont(semiBold = true)
    val medFont = rememberIosTextFont(semiBold = false)
    val clockFont = rememberIosClockFont()
    val backdrop = LocalBackdropBlur.current

    var previewMode by remember { mutableStateOf("lock") }
    var activeSection by remember { mutableStateOf("lock") }
    val hasWall = remember(lockState.wallpaperVersion) { WallpaperStore.hasSavedWallpaper(context) }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && WallpaperStore.savePickedWallpaper(context, uri)) {
            onUpdateLockState(lockState.copy(wallpaperVersion = lockState.wallpaperVersion + 1))
        }
    }

    val cutoutPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && WallpaperStore.saveCustomDepthCutout(context, uri)) {
            onUpdateLockState(lockState.copy(depthEffectEnabled = true, lockWallpaperVersion = lockState.lockWallpaperVersion + 1))
        }
    }

    val previewBgBlurDp = when (previewMode) {
        "lock" -> (lockState.lockBlurDp * 0.35f).coerceIn(0f, 22f)
        "widget" -> (lockState.todayBgBlurDp * 0.45f).coerceIn(0f, 32f)
        "cc" -> (lockState.ccWallpaperBlurDp * 0.45f).coerceIn(0f, 32f)
        else -> 0f
    }
    val previewCcTileBmp = if (lockState.ccTileBlurDp > 0.5f) backdrop.ccTileBlurred else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0F))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // PINNED TOP PREVIEW SECTION
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0B0F))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("iOS 26 Glass Launcher", color = Color.White, fontSize = 18.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (hasWall) "Live Preview Pinned" else "Pick Wallpaper for Blur & Depth",
                            color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp, fontFamily = medFont
                        )
                    }
                    Box(
                        modifier = Modifier.clip(CircleShape).background(Color(0xFF0A84FF)).clickable { onClose() }.padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text("Done", color = Color.White, fontSize = 13.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewTabChip("Lock Clock", previewMode == "lock") { previewMode = "lock" }
                    PreviewTabChip("Widget", previewMode == "widget") { previewMode = "widget" }
                    PreviewTabChip("App Icons", previewMode == "icons") { previewMode = "icons" }
                    PreviewTabChip("Quick Center", previewMode == "cc") { previewMode = "cc" }
                }

                // Mini Phone Lock Screen Preview OR Wide Preview for Widgets/Icons/CC
                if (previewMode == "lock") {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(232.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Realistic Mini Phone-Shaped Live Lock Screen Card (with real Depth Subject!)
                        Box(
                            modifier = Modifier
                                .width(130.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp))
                                .border(2.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(24.dp))
                        ) {
                            val miniLockWall = backdrop.lockWallpaper ?: backdrop.wallpaper
                            if (miniLockWall != null) {
                                Image(
                                    bitmap = miniLockWall, contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().blur(previewBgBlurDp.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize().blur(previewBgBlurDp.dp)
                                        .background(Brush.linearGradient(listOf(Color(0xFFFFA952), Color(0xFFE76F51), Color(0xFF1D3557))))
                                )
                            }
                            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = lockState.wallpaperDimAlpha.coerceIn(0f, 0.65f))))

                            // Mini Layer 1: Date + Live Watch (moves up/down behind subject!)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = (14f + lockState.clockTopOffsetDp.coerceIn(-10, 320) * 0.28f).dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Sun Nov 29", color = Color.White.copy(alpha = 0.92f), fontSize = 7.sp, fontWeight = FontWeight.SemiBold)
                                GlassDigitalClockText(timeText = "8:58", lockState = lockState, scaleMultiplier = 0.30f)
                            }

                            // Mini Layer 2: Real Stationary Subject Depth Cutout OVER Watch!
                            if (lockState.depthEffectEnabled && depthSubjectBitmap != null) {
                                Image(
                                    bitmap = depthSubjectBitmap,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Mini Layer 3: Bottom Torch & Camera icons
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.FlashlightOn, null, tint = Color.White, modifier = Modifier.size(10.dp))
                                }
                                Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(10.dp))
                                }
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        // Live Lock Spec Summary next to Mini Phone
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Mini Lock Preview", color = Color.White, fontSize = 14.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                            Text("Depth: " + if (lockState.depthEffectEnabled) "ON" else "OFF", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Thick: " + (lockState.clockThickness * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                            Text("Border: " + "%.1f".format(lockState.clockBorderWidth), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                            Text("Glow: " + (lockState.clockBorderGlow * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                            Text("W/H: " + "%.1f".format(lockState.clockScaleX) + "x / " + "%.1f".format(lockState.clockScaleY) + "x", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                            Box(
                                modifier = Modifier.clip(CircleShape).background(Color(0xFF0A84FF)).clickable { onClose(); onOpenLockScreen() }.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Full Lock Screen", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth().height(166.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (backdrop.wallpaper != null) {
                            Image(bitmap = backdrop.wallpaper, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(previewBgBlurDp.dp))
                        } else {
                            Box(modifier = Modifier.fillMaxSize().blur(previewBgBlurDp.dp).background(Brush.linearGradient(listOf(Color(0xFFFFA952), Color(0xFFE76F51), Color(0xFF2A9D8F), Color(0xFF1D3557)))))
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = lockState.wallpaperDimAlpha.coerceIn(0f, 0.65f))))
                        Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                            when (previewMode) {
                                "widget" -> {
                                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        LiquidGlassSurface(Modifier.weight(1f).fillMaxHeight(), 22.dp, lockState.glassAlpha, borderAlpha = lockState.borderAlpha) {
                                            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("KOLKATA", color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text("12:45", color = Color.White, fontSize = 34.sp, fontFamily = clockFont, fontWeight = FontWeight.Bold)
                                                Text("Card " + lockState.widgetBlurDp.toInt().toString() + "dp", color = Color.White.copy(alpha = 0.84f), fontSize = 10.sp)
                                            }
                                        }
                                        LiquidGlassSurface(Modifier.weight(1.1f).fillMaxHeight(), 22.dp, lockState.glassAlpha, borderAlpha = lockState.borderAlpha) {
                                            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                                Text("Mehsana 23", color = Color.White, fontSize = 14.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                                                Text("Drop " + (lockState.waterdropStrength * 100).toInt().toString() + "%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                Text("BG " + lockState.todayBgBlurDp.toInt().toString() + "dp", color = Color.White.copy(alpha = 0.82f), fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                                "icons" -> {
                                    val previewHomeSize = lockState.iconSizeDp.coerceIn(32f, 84f).dp
                                    val previewLibSize = (lockState.appLibraryIconSizeDp * 0.62f).coerceIn(22f, 40f).dp
                                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            apps.take(2).forEach { app ->
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    IosAppIconView(app = app, size = previewHomeSize, useIphoneIcons = lockState.useIphoneIcons)
                                                    if (lockState.showAppLabels) Text(app.name, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(previewHomeSize + 8.dp))
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            LiquidGlassSurface(Modifier.size(92.dp), 22.dp, lockState.glassAlpha, borderAlpha = lockState.borderAlpha) {
                                                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                                    val libIcons = apps.drop(2).take(4)
                                                    for (r in 0..1) {
                                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                            for (c in 0..1) {
                                                                val item = libIcons.getOrNull(r * 2 + c)
                                                                if (item != null) IosAppIconView(app = item, size = previewLibSize, useIphoneIcons = lockState.useIphoneIcons)
                                                                else Box(Modifier.size(previewLibSize).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.35f)))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            Text("Social", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                else -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        if (apps.isNotEmpty()) {
                                            Row(modifier = Modifier.align(Alignment.Center).fillMaxWidth().blur((lockState.ccIconBlurDp * 0.45f).coerceIn(0f, 28f).dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                                apps.take(4).forEach { app -> Image(bitmap = app.icon, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))) }
                                            }
                                        }
                                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(
                                                modifier = Modifier.weight(1f).fillMaxHeight().waterdropGlass(24.dp, lockState.glassAlpha, lockState.borderAlpha, lockState.waterdropIntensity, backdropBitmap = previewCcTileBmp),
                                                verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Box(Modifier.size(36.dp).waterdropGlass(18.dp, 0.16f, 0.45f, lockState.waterdropIntensity, Color(0xFF0A84FF).copy(alpha = 0.82f)), contentAlignment = Alignment.Center) { Text("W", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                                    Box(Modifier.size(36.dp).waterdropGlass(18.dp, 0.16f, 0.45f, lockState.waterdropIntensity, Color(0xFF30D158).copy(alpha = 0.82f)), contentAlignment = Alignment.Center) { Text("B", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                                }
                                                Text("CC " + lockState.ccTileBlurDp.toInt().toString() + "dp", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Row(modifier = Modifier.weight(0.75f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Box(Modifier.weight(1f).fillMaxHeight().waterdropGlass(22.dp, lockState.glassAlpha, lockState.borderAlpha, lockState.waterdropIntensity, backdropBitmap = previewCcTileBmp), contentAlignment = Alignment.BottomCenter) {
                                                    Box(Modifier.fillMaxWidth().fillMaxHeight(0.62f).background(Color.White.copy(alpha = 0.90f)))
                                                }
                                                Box(Modifier.weight(1f).fillMaxHeight().waterdropGlass(22.dp, lockState.glassAlpha, lockState.borderAlpha, lockState.waterdropIntensity, backdropBitmap = previewCcTileBmp), contentAlignment = Alignment.BottomCenter) {
                                                    Box(Modifier.fillMaxWidth().fillMaxHeight(0.48f).background(Color.White.copy(alpha = 0.90f)))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF0A84FF)).clickable { onRequestPickWallpaper(WallpaperTarget.LOCK) }.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Lock Wallpaper", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF34C759)).clickable { onRequestPickWallpaper(WallpaperTarget.HOME) }.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Home Wallpaper", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier.weight(0.8f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF232732)).clickable { cutoutPicker.launch("image/*") }.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("PNG Cutout", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                SettingsCardGroup {
                    SettingsRowItem("L", Color(0xFFFF453A), "Lock Screen Watch, Border & Depth", "Border width, glow, thickness, position and depth") {
                        previewMode = "lock"
                        activeSection = if (activeSection == "lock") "" else "lock"
                    }
                    if (activeSection == "lock") {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Digital Watch Glass Style", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                clockGlassStyleOptions.forEach { (id, label) ->
                                    PreviewTabChip(label, lockState.clockGlassStyle == id) {
                                        previewMode = "lock"
                                        onUpdateLockState(lockState.copy(clockGlassStyle = id, clockGlassMode = id != "solid"))
                                    }
                                }
                            }
                            Text("Watch Text Thickness (Patari - Jadi): " + (lockState.clockThickness * 100).toInt().toString() + "%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Slider(lockState.clockThickness, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockThickness = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                            Text("Watch Border Width (Kinari): " + "%.1f".format(lockState.clockBorderWidth), color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockBorderWidth, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockBorderWidth = it.coerceIn(0f, 4.5f))) }, valueRange = 0f..4.5f)

                            Text("Watch Border Glow (Kinari Glow): " + (lockState.clockBorderGlow * 100).toInt().toString() + "%", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockBorderGlow, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockBorderGlow = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                            Text("Watch Text Glass Blur: " + lockState.clockBehindBlurDp.toInt().toString() + "dp", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockBehindBlurDp, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockBehindBlurDp = it.coerceIn(0f, 60f))) }, valueRange = 0f..60f)

                            Text("Watch Glass Opacity: " + (lockState.clockOpacity * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.clockOpacity, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockOpacity = it.coerceIn(0.08f, 1f))) }, valueRange = 0.08f..1f)

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Real Lock Screen (Power Button)", color = Color(0xFF30D158), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Switch(lockState.enableRealLockScreen, { enabled ->
                                    onUpdateLockState(lockState.copy(enableRealLockScreen = enabled))
                                    if (enabled) IosLockScreenService.start(context) else IosLockScreenService.stop(context)
                                })
                            }
                            if (lockState.enableRealLockScreen && !Settings.canDrawOverlays(context)) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF9500))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }
                                        }.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Allow Display Over Apps (For Wake Lock)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                                                                                                                Text("Clock Waterdrop Liquid: " + (lockState.clockLiquidAmount * 100).toInt().toString() + "%", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockLiquidAmount, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockGlassMode = true, clockGlassStyle = if (lockState.clockGlassStyle == "solid") "liquid" else lockState.clockGlassStyle, clockLiquidAmount = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                            Text("Clock Waterdrop Frosted: " + (lockState.clockFrostedAmount * 100).toInt().toString() + "%", color = Color(0xFFE5F4FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockFrostedAmount, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockGlassMode = true, clockGlassStyle = if (lockState.clockGlassStyle == "solid") "liquid" else lockState.clockGlassStyle, clockFrostedAmount = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                                                        Text("Clock Edge Smoothness (Dhare Smooth): " + (lockState.clockEdgeSmooth * 100).toInt().toString() + "%", color = Color(0xFF9BE7FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockEdgeSmooth, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockEdgeSmooth = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                            Text("Clock Surface Shadow (Drop Depth): " + (lockState.clockDropDepth * 100).toInt().toString() + "%", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockDropDepth, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockDropDepth = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Show Lock Notifications Widget", color = Color(0xFF64D2FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Switch(lockState.showLockNotifWidget, { onUpdateLockState(lockState.copy(showLockNotifWidget = it)) })
                            }
                            Box(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF30D158))
                                    .clickable {
                                        onUpdateLockState(lockState.copy(showLockNotifWidget = true))
                                        LockNotificationStore.sendTestNotification(context)
                                        LockNotificationStore.requestRefresh(context)
                                    }.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Send Test Notification to Lock Screen", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Hide Notification Words (Privacy)", color = Color(0xFFFFD60A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Switch(lockState.hideLockNotifContent, { onUpdateLockState(lockState.copy(hideLockNotifContent = it)) })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Quick Center Over Any App (Top-Right)", color = Color(0xFF30D158), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Switch(lockState.globalCcOverlayEnabled, { enabled ->
                                    onUpdateLockState(lockState.copy(globalCcOverlayEnabled = enabled))
                                    if (enabled || lockState.enableRealLockScreen) IosLockScreenService.start(context)
                                    else IosLockScreenService.stop(context)
                                })
                            }
                            if (lockState.globalCcOverlayEnabled && !Settings.canDrawOverlays(context)) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF9500))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }
                                        }.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Allow Overlay Permission (For Global Quick Center)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Box(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A84FF))
                                    .clickable {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Enable Lock Screen Notifications (Suchana)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Extra In-App PIN (If Phone Lock Off)", color = Color(0xFF64D2FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Switch(lockState.passcodeEnabled, { onUpdateLockState(lockState.copy(passcodeEnabled = it)) })
                            }
                            if (lockState.passcodeEnabled) {
                                OutlinedTextField(
                                    value = lockState.passcodePin,
                                    onValueChange = { txt ->
                                        val clean = txt.filter { it.isDigit() }.take(6)
                                        onUpdateLockState(lockState.copy(passcodePin = clean))
                                    },
                                    label = { Text("6-Digit Passcode (Default 123456)", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFF0A84FF),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Depth Effect (Subject Stays Fixed)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Switch(lockState.depthEffectEnabled, { previewMode = "lock"; onUpdateLockState(lockState.copy(depthEffectEnabled = it)) })
                            }
                            if (lockState.depthEffectEnabled) {
                                Text("Auto Depth Sensitivity: " + (lockState.depthSensitivity * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                                Slider(lockState.depthSensitivity, { previewMode = "lock"; onUpdateLockState(lockState.copy(depthSensitivity = it.coerceIn(0.05f, 1f))) }, valueRange = 0.05f..1f)
                            }

                            Text("Move Watch Behind Subject (Up - Down): " + lockState.clockTopOffsetDp.toString() + "dp", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.clockTopOffsetDp.toFloat(), { previewMode = "lock"; onUpdateLockState(lockState.copy(clockTopOffsetDp = it.toInt().coerceIn(-10, 320))) }, valueRange = -10f..320f)

                            Text("Watch Size (Nani - Moti): " + lockState.clockSizeSp.toInt().toString() + "sp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.clockSizeSp, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockSizeSp = it.coerceIn(64f, 185f))) }, valueRange = 64f..185f)

                            Text("Watch Height (Chapati - Lambi): " + "%.2f".format(lockState.clockScaleY) + "x", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.clockScaleY, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockScaleY = it.coerceIn(0.50f, 2.50f))) }, valueRange = 0.50f..2.50f)

                            Text("Watch Width (Slim - Pahori): " + "%.2f".format(lockState.clockScaleX) + "x", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.clockScaleX, { previewMode = "lock"; onUpdateLockState(lockState.copy(clockScaleX = it.coerceIn(0.45f, 1.80f))) }, valueRange = 0.45f..1.80f)
                        }
                    }
                    SettingsDivider()
                    SettingsRowItem("C", Color(0xFF34C759), "Control Center", "Open waterdrop Quick Center") {
                        previewMode = "cc"; onClose(); onOpenControlCenter()
                    }
                }

                SettingsCardGroup {
                    SettingsRowItem("B", Color(0xFF0A84FF), "Blur Effect (All Separate Controls)", "Widgets BG, Widget Cards, CC Icons and Wallpaper") {
                        if (previewMode != "cc" && previewMode != "lock") previewMode = "widget"
                        activeSection = if (activeSection == "blur") "" else "blur"
                    }
                    if (activeSection == "blur") {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("1. Widget and Folder Inside Blur: " + lockState.widgetBlurDp.toInt().toString() + "dp", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.widgetBlurDp, { previewMode = "widget"; onUpdateLockState(lockState.copy(widgetBlurDp = it.coerceIn(0f, 80f))) }, valueRange = 0f..80f)
                            Text("2. Widgets Page Background Blur: " + lockState.todayBgBlurDp.toInt().toString() + "dp", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.todayBgBlurDp, { previewMode = "widget"; onUpdateLockState(lockState.copy(todayBgBlurDp = it.coerceIn(0f, 80f))) }, valueRange = 0f..80f)
                            Text("3. Quick Center Icons/Cards Inside Blur: " + lockState.ccTileBlurDp.toInt().toString() + "dp", color = Color(0xFF30D158), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.ccTileBlurDp, { previewMode = "cc"; onUpdateLockState(lockState.copy(ccTileBlurDp = it.coerceIn(0f, 80f))) }, valueRange = 0f..80f)
                            Text("4. Quick Center Behind Wallpaper Blur: " + lockState.ccWallpaperBlurDp.toInt().toString() + "dp", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.ccWallpaperBlurDp, { previewMode = "cc"; onUpdateLockState(lockState.copy(ccWallpaperBlurDp = it.coerceIn(0f, 80f))) }, valueRange = 0f..80f)
                            Text("5. Quick Center Behind Home Icons Blur: " + lockState.ccIconBlurDp.toInt().toString() + "dp", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.ccIconBlurDp, { previewMode = "cc"; onUpdateLockState(lockState.copy(ccIconBlurDp = it.coerceIn(0f, 60f))) }, valueRange = 0f..60f)
                            Text("6. Lock Screen Wallpaper Blur: " + lockState.lockBlurDp.toInt().toString() + "dp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.lockBlurDp, { previewMode = "lock"; onUpdateLockState(lockState.copy(lockBlurDp = it.coerceIn(0f, 60f))) }, valueRange = 0f..60f)
                            Text("Wallpaper Darkness: " + (lockState.wallpaperDimAlpha * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.wallpaperDimAlpha, { onUpdateLockState(lockState.copy(wallpaperDimAlpha = it.coerceIn(0f, 0.65f))) }, valueRange = 0f..0.65f)
                        }
                    }
                    SettingsDivider()

                    SettingsRowItem("W", Color(0xFF30B0C7), "Liquid Glass (Strong Waterdrop)", "Boost droplet sheen and rim up to 220%") {
                        if (previewMode != "cc") previewMode = "widget"
                        activeSection = if (activeSection == "liquid") "" else "liquid"
                    }
                    if (activeSection == "liquid") {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Waterdrop Strength: " + (lockState.waterdropStrength * 100).toInt().toString() + "%", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.waterdropStrength, { onUpdateLockState(lockState.copy(waterdropStrength = it.coerceIn(0.4f, 2.2f))) }, valueRange = 0.4f..2.2f)
                            Text("Waterdrop Intensity: " + (lockState.waterdropIntensity * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.waterdropIntensity, { onUpdateLockState(lockState.copy(waterdropIntensity = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)
                            Text("Droplet Lens Rim: " + (lockState.waterdropRefraction * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.waterdropRefraction, { onUpdateLockState(lockState.copy(waterdropRefraction = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)
                            Text("Glass Transparency: " + (lockState.glassAlpha * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.glassAlpha, { onUpdateLockState(lockState.copy(glassAlpha = it.coerceIn(0.06f, 0.50f))) }, valueRange = 0.06f..0.50f)
                            Text("Border Glow: " + (lockState.borderAlpha * 100).toInt().toString() + "%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.borderAlpha, { onUpdateLockState(lockState.copy(borderAlpha = it.coerceIn(0.15f, 0.95f))) }, valueRange = 0.15f..0.95f)
                        }
                    }
                    SettingsDivider()

                    SettingsRowItem("I", Color(0xFFFF2D55), "Layout and App Icons", "Home and App Library icon size plus labels") {
                        previewMode = "icons"
                        activeSection = if (activeSection == "layout") "" else "layout"
                    }
                    if (activeSection == "layout") {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Home Screen Icon Size: " + lockState.iconSizeDp.toInt().toString() + "dp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.iconSizeDp, { previewMode = "icons"; onUpdateLockState(lockState.copy(iconSizeDp = it.coerceIn(32f, 84f))) }, valueRange = 32f..84f)
                                                                                                                VoidCustomizationCard()

                                                                                                                Text("Wallpaper Brightness (iPhone Vivid): " + (lockState.wallpaperBrightness * 100).toInt().toString() + "%", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.wallpaperBrightness, { previewMode = "icons"; onUpdateLockState(lockState.copy(wallpaperBrightness = it.coerceIn(0.80f, 1.40f))) }, valueRange = 0.80f..1.40f)

                            Text("App Icons Brightness (iPhone Pop): " + (lockState.iconBrightness * 100).toInt().toString() + "%", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.iconBrightness, { previewMode = "icons"; onUpdateLockState(lockState.copy(iconBrightness = it.coerceIn(0.85f, 1.40f))) }, valueRange = 0.85f..1.40f)

                            Text("Home Screen App Grid: " + lockState.homeGridCols.toString() + " x " + lockState.homeGridRows.toString(), color = Color(0xFFFFD60A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3 to 4, 4 to 5, 4 to 6, 4 to 7, 5 to 6, 5 to 7, 5 to 8, 6 to 8).forEach { (c, r) ->
                                    val sel = lockState.homeGridCols == c && lockState.homeGridRows == r
                                    Box(
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                            .background(if (sel) Color(0xFF0A84FF) else Color.White.copy(0.16f))
                                            .clickable {
                                                previewMode = "icons"
                                                onUpdateLockState(lockState.copy(homeGridCols = c, homeGridRows = r))
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${c}x${r}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text("Grid Columns (Aada): " + lockState.homeGridCols.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.homeGridCols.toFloat(), { previewMode = "icons"; onUpdateLockState(lockState.copy(homeGridCols = it.roundToInt().coerceIn(3, 6))) }, valueRange = 3f..6f, steps = 2)
                            Text("Grid Rows (Ubha): " + lockState.homeGridRows.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.homeGridRows.toFloat(), { previewMode = "icons"; onUpdateLockState(lockState.copy(homeGridRows = it.roundToInt().coerceIn(4, 8))) }, valueRange = 4f..8f, steps = 3)

                            Text("Folder Inside Icon Size: " + lockState.folderIconSizeDp.toInt().toString() + "dp", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.folderIconSizeDp, { previewMode = "icons"; onUpdateLockState(lockState.copy(folderIconSizeDp = it.coerceIn(32f, 82f))) }, valueRange = 32f..82f)
                            Text("App Library Icon Size: " + lockState.appLibraryIconSizeDp.toInt().toString() + "dp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.appLibraryIconSizeDp, { previewMode = "icons"; onUpdateLockState(lockState.copy(appLibraryIconSizeDp = it.coerceIn(28f, 68f))) }, valueRange = 28f..68f)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("iPhone App Icons Style", color = Color(0xFF64D2FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Switch(lockState.useIphoneIcons, { previewMode = "icons"; onUpdateLockState(lockState.copy(useIphoneIcons = it)) })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Show App Labels", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Switch(lockState.showAppLabels, { previewMode = "icons"; onUpdateLockState(lockState.copy(showAppLabels = it)) })
                            }
                        }
                    }
                    SettingsDivider()

                    SettingsRowItem("A", Color(0xFFAF52DE), "Animation Speed", "Spring zoom smoothness") {
                        activeSection = if (activeSection == "anim") "" else "anim"
                    }
                    if (activeSection == "anim") {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text("Liquid Glass Distortion: " + lockState.liquidDistortionStrength.toInt().toString(), color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.liquidDistortionStrength, { previewMode = "cc"; onUpdateLockState(lockState.copy(liquidDistortionStrength = it.coerceIn(0f, 100f))) }, valueRange = 0f..100f)

                            Text("Liquid Noise Frequency: " + "%.3f".format(lockState.liquidNoiseFreq), color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.liquidNoiseFreq, { previewMode = "cc"; onUpdateLockState(lockState.copy(liquidNoiseFreq = it.coerceIn(0.002f, 0.022f))) }, valueRange = 0.002f..0.022f)

                            Text("Liquid Inner Rim Glow: " + (lockState.liquidInnerGlow * 100).toInt().toString() + "%", color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.liquidInnerGlow, { previewMode = "cc"; onUpdateLockState(lockState.copy(liquidInnerGlow = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)

                            Text("All Swipe Sensitivity (Pages/CC/Lock): " + "%.2f".format(lockState.swipeSensitivity) + "x", color = Color(0xFFFFD60A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Slider(lockState.swipeSensitivity, { onUpdateLockState(lockState.copy(swipeSensitivity = it.coerceIn(0.5f, 2.5f))) }, valueRange = 0.5f..2.5f)

                            Text("Animation Speed: " + "%.1f".format(lockState.animationSpeed) + "x", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Slider(lockState.animationSpeed, { onUpdateLockState(lockState.copy(animationSpeed = it.coerceIn(0.6f, 1.6f))) }, valueRange = 0.6f..1.6f)
                        }
                    }
                    SettingsDivider()

                    SettingsRowItem("H", Color(0xFFFF375F), "Make Default Launcher", "Set iOS26Launcher as Home app") {
                        runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun PreviewTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color(0xFF0A84FF) else Color(0xFF1D2028))
            .border(1.dp, if (selected) Color(0xFF64D2FF) else Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = Color.White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SettingsCardGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF1A1C22))) { content() }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(start = 58.dp))
}

@Composable
private fun SettingsRowItem(badge: String, badgeColor: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(badgeColor), contentAlignment = Alignment.Center) {
            Text(text = badge, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
        }
        Text(text = ">", color = Color.White.copy(alpha = 0.45f), fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
}
