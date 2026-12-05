package com.vanraj.ios26
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.navigationBarsPadding

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

val clockGlassStyleOptions = listOf(
    "waterdrop_frosted" to "iOS 26 Glass",
    "waterdrop" to "Clear Glass",
    "frosted" to "Frosted",
    "crystal" to "Crystal Rim",
    "prism" to "Prism",
    "solid" to "Solid"
)

private val lockClockSwatches = listOf(
    0x00FFFFFFL, 0xFFFFFFFFL, 0xFF7CE8FFL, 0xFF8CC8FFL,
    0xFFD4C2FFL, 0xFFF4B6FFL, 0xFFFFB5A7L, 0xFFFFE58FL, 0xFF9BF6B0L
)

@Composable
fun GlassDigitalClockText(
    timeText: String,
    lockState: LockCustomState,
    scaleMultiplier: Float = 1f,
    blurredBackdrop: ImageBitmap? = null
) {
    RenderVectorWaterdropClock(
        timeText = timeText,
        lockState = lockState,
        scaleMultiplier = scaleMultiplier,
        blurredBackdrop = blurredBackdrop
    )
}

@Composable
fun TallClockLockView(
    lockState: LockCustomState,
    lockWallpaperBitmap: ImageBitmap?,
    lockClockBlurredBitmap: ImageBitmap? = null,
    depthSubjectBitmap: ImageBitmap?,
    onUpdateLockState: (LockCustomState) -> Unit,
    onRequestPickWallpaper: (WallpaperTarget) -> Unit = {},
    onUnlockProgressChanged: (Float) -> Unit = {},
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onOpenCalc: () -> Unit,
    onOpenTimer: () -> Unit,
    onUnlock: () -> Unit
) {
    val _voidState = LocalVoidDesign.current
    val _voidTilt by rememberSpatialTiltOffset(
        enabled = _voidState.enabled && _voidState.wallpaperMode != VoidWallpaperMode.SYSTEM,
        strength = _voidState.spatialTiltStrength
    )
    val context = LocalContext.current
    val pxDensity = LocalDensity.current.density
    val currentState by rememberUpdatedState(lockState)
    val currentUpdate by rememberUpdatedState(onUpdateLockState)

    var customizing by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showDepthPopup by remember { mutableStateOf(false) }
    var showPasscode by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var batteryPct by remember { mutableIntStateOf(readBatteryLevel(context)) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val cutoutPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && WallpaperStore.saveCustomDepthCutout(context, uri)) {
            currentUpdate(currentState.copy(depthEffectEnabled = true, lockWallpaperVersion = currentState.lockWallpaperVersion + 1))
        }
    }

    val unlockThresholdPx = (108f / lockState.swipeSensitivity.coerceIn(0.5f, 2.5f)).coerceIn(42f, 155f) * pxDensity
    val smoothOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow * lockState.animationSpeed),
        label = "lockDragY"
    )
    val unlockProgress = (-smoothOffsetY / (unlockThresholdPx * 1.65f)).coerceIn(0f, 1f)
    LaunchedEffect(unlockProgress) { onUnlockProgressChanged(unlockProgress) }
    DisposableEffect(Unit) { onDispose { onUnlockProgressChanged(0f) } }

    val topElementsAlpha = (1f - unlockProgress * 1.15f).coerceIn(0f, 1f)
    val bottomIconsAlpha = (1f - unlockProgress * 1.35f).coerceIn(0f, 1f)

    fun performUnifiedUnlock(afterUnlocked: (() -> Unit)? = null) {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val systemLocked = km?.isKeyguardLocked == true
        if (systemLocked) {
            requestSystemUnlock(context) {
                onUnlock()
                afterUnlocked?.invoke()
            }
        } else if (currentState.passcodeEnabled && currentState.passcodePin.length == 6) {
            showPasscode = true
        } else {
            onUnlock()
            afterUnlocked?.invoke()
        }
    }

    LaunchedEffect(Unit) {
        LockNotificationStore.requestRefresh(context)
        while (true) {
            nowMillis = System.currentTimeMillis()
            batteryPct = readBatteryLevel(context)
            delay(5_000L)
        }
    }

    val dateObj = remember(nowMillis) { Date(nowMillis) }
    val topDate = remember(nowMillis) { SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(dateObj) }
    val subDate = remember(nowMillis) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(dateObj) }
    val hhmm = remember(nowMillis) { SimpleDateFormat("h:mm", Locale.getDefault()).format(dateObj) }
    val iosTextFont = rememberIosTextFont(semiBold = true)

    val clockTopDp = (if (customizing) 50 else 20) + lockState.clockTopOffsetDp.coerceIn(-10, 320)
    val visualClockHeightDp = (lockState.clockSizeSp.coerceIn(64f, 185f) * 0.94f * lockState.clockScaleY.coerceIn(0.50f, 2.50f)).dp
    val liveNotifications = LockNotificationStore.notifications

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(customizing, showPasscode) {
                if (customizing || showPasscode) return@pointerInput
                detectTapGestures(onLongPress = { customizing = true })
            }
            .pointerInput(customizing, showPasscode) {
                if (customizing || showPasscode) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (-dragOffsetY > unlockThresholdPx) performUnifiedUnlock()
                        dragOffsetY = 0f
                    },
                    onDragCancel = { dragOffsetY = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragOffsetY + dragAmount < 0f || dragOffsetY < 0f) {
                            change.consume()
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtMost(0f)
                        }
                    }
                )
            }
    ) {
        if (_voidState.enabled && _voidState.wallpaperMode == VoidWallpaperMode.PRISM) {
            VoidPrismWallpaperBackground(
                tiltOffset = _voidTilt,
                speed = _voidState.prismSpeed,
                intensity = _voidState.prismIntensity
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            val activeBg = if (showPasscode && lockClockBlurredBitmap != null) lockClockBlurredBitmap else lockWallpaperBitmap
            if (activeBg != null) {
                Image(bitmap = activeBg, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0E131D)))
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .graphicsLayer {
                        translationY = smoothOffsetY * 1.18f
                        alpha = if (showPasscode) 0f else topElementsAlpha
                    }
                    .padding(top = clockTopDp.dp, start = 14.dp, end = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = topDate, color = Color.White.copy(alpha = 0.96f), fontSize = 18.sp,
                    fontFamily = iosTextFont, fontWeight = FontWeight.SemiBold,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, 2f), 6f))
                )
                Spacer(Modifier.height(4.dp))
                GlassDigitalClockText(timeText = hhmm, lockState = lockState, blurredBackdrop = lockClockBlurredBitmap)
            }

            if (!showPasscode && lockState.depthEffectEnabled && depthSubjectBitmap != null) {
                Image(bitmap = depthSubjectBitmap, colorFilter = rememberVividBrightnessFilter(LocalWallpaperBrightness.current, 1.12f), contentDescription = "Depth Subject", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }

            if (lockState.wallpaperDimAlpha > 0.005f) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = lockState.wallpaperDimAlpha.coerceIn(0f, 0.65f))))
            }

            if (customizing) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = (clockTopDp + 24).dp, start = 20.dp, end = 20.dp)
                        .height(visualClockHeightDp.coerceIn(72.dp, 420.dp))
                        .border(1.4.dp, Color.White.copy(alpha = 0.80f), RoundedCornerShape(24.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val nextTop = (currentState.clockTopOffsetDp + (dragAmount.y / pxDensity).toInt()).coerceIn(-10, 320)
                                currentUpdate(currentState.copy(clockTopOffsetDp = nextTop))
                            }
                        }
                        .clickable { showFontSheet = !showFontSheet; showDepthPopup = false }
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 8.dp, y = 8.dp)
                            .size(46.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val nx = (currentState.clockScaleX + dragAmount.x / 230f).coerceIn(0.45f, 1.80f)
                                    val ny = (currentState.clockScaleY + dragAmount.y / 170f).coerceIn(0.50f, 2.50f)
                                    currentUpdate(currentState.copy(clockScaleX = nx, clockScaleY = ny))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(32.dp)) {
                            drawArc(Color.White, 0f, 90f, false, style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                }
            }

            if (!showPasscode) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (customizing) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            LiquidGlassSurface(cornerRadius = 18.dp, glassAlpha = 0.24f, borderAlpha = 0.65f, onClick = {
                                customizing = false; showFontSheet = false; showDepthPopup = false
                            }) {
                                Text("Cancel", color = Color.White, fontSize = 13.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
                            }
                            LiquidGlassSurface(cornerRadius = 18.dp, glassAlpha = 0.32f, borderAlpha = 0.78f, onClick = {
                                customizing = false; showFontSheet = false; showDepthPopup = false
                            }) {
                                Text("Done", color = Color.White, fontSize = 13.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp))
                            }
                        }
                    } else {
                        Spacer(Modifier.height(1.dp))
                    }

                    Spacer(Modifier.weight(1f))

                    if (customizing && showFontSheet) {
                        LiquidGlassSurface(modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp), cornerRadius = 30.dp, glassAlpha = 0.24f, borderAlpha = 0.72f) {
                            Column(
                                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Font, Blur & Border", color = Color.White, fontSize = 15.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold)
                                    Text("X", color = Color.White.copy(0.85f), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showFontSheet = false }.padding(4.dp))
                                }
                                Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CLOCK_FONT_NAMES.forEachIndexed { fIdx, fLabel ->
                                            val sel = lockState.clockFontIndex == fIdx
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (sel) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.14f))
                                                    .clickable { onUpdateLockState(lockState.copy(clockFontIndex = fIdx)) }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = fLabel,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text("Watch Text Glass Blur: ${lockState.clockBehindBlurDp.toInt()}dp", color = Color(0xFFFFD60A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.clockBehindBlurDp, { onUpdateLockState(lockState.copy(clockBehindBlurDp = it.coerceIn(0f, 60f))) }, valueRange = 0f..60f)
                            Text("Waterdrop Liquid: ${(lockState.clockLiquidAmount * 100).toInt()}%", color = Color(0xFF64D2FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = lockState.clockLiquidAmount,
                                onValueChange = {
                                    onUpdateLockState(
                                        lockState.copy(
                                            clockGlassMode = true,
                                            clockGlassStyle = if (lockState.clockGlassStyle == "solid") "liquid" else lockState.clockGlassStyle,
                                            clockLiquidAmount = it.coerceIn(0f, 1f)
                                        )
                                    )
                                },
                                valueRange = 0f..1f
                            )
                            Text("Waterdrop Frosted: ${(lockState.clockFrostedAmount * 100).toInt()}%", color = Color(0xFFE5F4FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = lockState.clockFrostedAmount,
                                onValueChange = {
                                    onUpdateLockState(
                                        lockState.copy(
                                            clockGlassMode = true,
                                            clockGlassStyle = if (lockState.clockGlassStyle == "solid") "liquid" else lockState.clockGlassStyle,
                                            clockFrostedAmount = it.coerceIn(0f, 1f)
                                        )
                                    )
                                },
                                valueRange = 0f..1f
                            )
                            Text("Surface Drop Shadow: ${(lockState.clockDropDepth * 100).toInt()}%", color = Color(0xFFFFD60A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = lockState.clockDropDepth,
                                onValueChange = { onUpdateLockState(lockState.copy(clockDropDepth = it.coerceIn(0f, 1f))) },
                                valueRange = 0f..1f
                            )
                            Text("Clock Edge Smooth: ${(lockState.clockEdgeSmooth * 100).toInt()}%", color = Color(0xFF9BE7FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = lockState.clockEdgeSmooth,
                                onValueChange = { onUpdateLockState(lockState.copy(clockEdgeSmooth = it.coerceIn(0f, 1f))) },
                                valueRange = 0f..1f
                            )

                                    Text("Text Thickness: ${(lockState.clockThickness * 100).toInt()}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.clockThickness, { onUpdateLockState(lockState.copy(clockThickness = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)
                                    Text("Thin Glass Border: ${"%.2f".format(lockState.clockBorderWidth)}", color = Color(0xFF64D2FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.clockBorderWidth, { onUpdateLockState(lockState.copy(clockBorderWidth = it.coerceIn(0f, 4.5f))) }, valueRange = 0f..4.5f)
                                    Text("Border Glow: ${(lockState.clockBorderGlow * 100).toInt()}%", color = Color(0xFF64D2FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.clockBorderGlow, { onUpdateLockState(lockState.copy(clockBorderGlow = it.coerceIn(0f, 1f))) }, valueRange = 0f..1f)
                                    Text("Glass Opacity: ${(lockState.clockOpacity * 100).toInt()}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Slider(lockState.clockOpacity, { onUpdateLockState(lockState.copy(clockOpacity = it.coerceIn(0.08f, 1f))) }, valueRange = 0.08f..1f)
                                }
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    lockClockSwatches.forEach { argb ->
                                        val sel = lockState.clockColorArgb == argb
                                        Box(
                                            modifier = Modifier.size(30.dp).clip(CircleShape)
                                                .background(if (argb == 0x00FFFFFFL) Brush.sweepGradient(listOf(Color(0xFF7CE8FF), Color(0xFFD4C2FF), Color(0xFFFFB5A7), Color(0xFF7CE8FF))) else Brush.linearGradient(listOf(Color(argb), Color(argb))))
                                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.White.copy(0.50f), CircleShape)
                                                .clickable { onUpdateLockState(lockState.copy(clockColorArgb = argb)) }
                                        )
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth().clip(CircleShape).background(Color.White.copy(0.14f)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier.weight(1f).clip(CircleShape).background(if (lockState.clockGlassMode) Color.White.copy(0.32f) else Color.Transparent)
                                            .clickable { onUpdateLockState(lockState.copy(clockGlassMode = true, clockGlassStyle = "waterdrop_frosted")) }.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text("Glass", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                    Box(
                                        modifier = Modifier.weight(1f).clip(CircleShape).background(if (!lockState.clockGlassMode) Color.White.copy(0.32f) else Color.Transparent)
                                            .clickable { onUpdateLockState(lockState.copy(clockGlassMode = false, clockGlassStyle = "solid")) }.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text("Solid", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    } else {
                        if (customizing && showDepthPopup) {
                            LiquidGlassSurface(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), cornerRadius = 24.dp, glassAlpha = 0.28f, borderAlpha = 0.78f) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                            .background(if (lockState.depthEffectEnabled) Color.White.copy(0.24f) else Color.Transparent)
                                            .clickable { onUpdateLockState(lockState.copy(depthEffectEnabled = true)); showDepthPopup = false }.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Depth Effect On", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        if (lockState.depthEffectEnabled) Text("OK", color = Color(0xFF64D2FF), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                            .background(if (!lockState.depthEffectEnabled) Color.White.copy(0.24f) else Color.Transparent)
                                            .clickable { onUpdateLockState(lockState.copy(depthEffectEnabled = false)); showDepthPopup = false }.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Depth Effect Off", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        if (!lockState.depthEffectEnabled) Text("OK", color = Color(0xFF64D2FF), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text("Depth Sensitivity: ${(lockState.depthSensitivity * 100).toInt()}%", color = Color.White.copy(0.85f), fontSize = 11.sp)
                                    Slider(lockState.depthSensitivity, { onUpdateLockState(lockState.copy(depthSensitivity = it.coerceIn(0.05f, 1f))) }, valueRange = 0.05f..1f)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.weight(1f).clip(CircleShape).background(Color(0xFF0A84FF)).clickable { onRequestPickWallpaper(WallpaperTarget.LOCK) }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                            Text("Lock Wallpaper", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Box(modifier = Modifier.weight(1f).clip(CircleShape).background(Color.White.copy(0.22f)).clickable { cutoutPicker.launch("image/*") }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                            Text("PNG Cutout", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (customizing) {
                            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LiquidGlassSurface(Modifier.size(40.dp), 12.dp, 0.24f, borderAlpha = 0.65f, onClick = { onRequestPickWallpaper(WallpaperTarget.LOCK) }) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Image, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                                    }
                                    LiquidGlassSurface(Modifier.size(40.dp), 20.dp, 0.24f, borderAlpha = 0.65f, onClick = { showDepthPopup = !showDepthPopup }) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Layers, null, tint = if (lockState.depthEffectEnabled) Color(0xFF64D2FF) else Color.White, modifier = Modifier.size(20.dp)) }
                                    }
                                }
                                LiquidGlassSurface(cornerRadius = 18.dp, glassAlpha = 0.26f, borderAlpha = 0.68f, onClick = { showFontSheet = true; showDepthPopup = false }) {
                                    Text("Aa  Font & Blur", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                                }
                            }
                        }

                        val hasNotifPerm = remember(nowMillis) { LockNotificationStore.isAccessGranted(context) }

                        // ADDABLE / REMOVABLE LOCK SCREEN NOTIFICATIONS WIDGET
                        if (customizing) {
                            if (!lockState.showLockNotifWidget) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .border(1.2.dp, Color.White.copy(0.65f), RoundedCornerShape(22.dp))
                                        .background(Color.White.copy(0.10f))
                                        .clickable { onUpdateLockState(lockState.copy(showLockNotifWidget = true)) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+  ADD NOTIFICATIONS WIDGET", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                }
                                Spacer(Modifier.height(10.dp))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .waterdropGlass(
                                            cornerRadius = 22.dp,
                                            fillAlpha = (lockState.glassAlpha + 0.05f).coerceIn(0.15f, 0.42f),
                                            borderAlpha = (lockState.borderAlpha + 0.12f).coerceAtMost(0.92f),
                                            waterdropIntensity = lockState.waterdropIntensity,
                                            refraction = lockState.waterdropRefraction,
                                            backdropBitmap = lockClockBlurredBitmap
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF0A84FF)), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Notifications, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                            Column {
                                                Text("Notifications Widget", color = Color.White, fontSize = 13.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold)
                                                Text(
                                                    if (hasNotifPerm) "${liveNotifications.size} active • Tap Remove to hide" else "Tap Allow Access after Done",
                                                    color = Color.White.copy(alpha = 0.80f),
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF453A))
                                                .clickable { onUpdateLockState(lockState.copy(showLockNotifWidget = false)) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("- Remove", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        } else if (lockState.showLockNotifWidget) {
                            if (!hasNotifPerm) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidTouchRubberBand(1.15f)
                                        .graphicsLayer { translationY = smoothOffsetY * 1.12f; alpha = topElementsAlpha }
                                        .waterdropGlass(
                                            cornerRadius = 22.dp,
                                            fillAlpha = (lockState.glassAlpha + 0.04f).coerceIn(0.14f, 0.42f),
                                            borderAlpha = (lockState.borderAlpha + 0.10f).coerceAtMost(0.90f),
                                            waterdropIntensity = lockState.waterdropIntensity,
                                            refraction = lockState.waterdropRefraction,
                                            backdropBitmap = lockClockBlurredBitmap
                                        )
                                        .clickable {
                                            performUnifiedUnlock {
                                                runCatching {
                                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                }
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFFFF9500)), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Notifications, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Notifications Widget", color = Color.White, fontSize = 13.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold)
                                            Text("Tap here to Allow Notification Access", color = Color(0xFFFFD60A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            } else if (liveNotifications.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState())
                                        .graphicsLayer { translationY = smoothOffsetY * 1.12f; alpha = topElementsAlpha },
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    liveNotifications.forEach { notif ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidTouchRubberBand(1.20f)
                                                .waterdropGlass(
                                                    cornerRadius = 22.dp,
                                                    fillAlpha = (lockState.glassAlpha + 0.04f).coerceIn(0.14f, 0.42f),
                                                    borderAlpha = (lockState.borderAlpha + 0.10f).coerceAtMost(0.90f),
                                                    waterdropIntensity = lockState.waterdropIntensity,
                                                    refraction = lockState.waterdropRefraction,
                                                    backdropBitmap = lockClockBlurredBitmap
                                                )
                                                .clickable {
                                                    performUnifiedUnlock {
                                                        runCatching {
                                                            if (notif.contentIntent != null) notif.contentIntent.send()
                                                            else if (notif.pkg != context.packageName) {
                                                                context.packageManager.getLaunchIntentForPackage(notif.pkg)?.let {
                                                                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                    context.startActivity(it)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                if (notif.icon != null) {
                                                    Image(bitmap = notif.icon, contentDescription = notif.appName, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)))
                                                } else {
                                                    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF0A84FF)), contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Rounded.Notifications, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                val showTitle = if (lockState.hideLockNotifContent) notif.appName else notif.title
                                                val showBody = if (lockState.hideLockNotifContent) "New notification • Unlock to view" else notif.text
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                        Text(text = showTitle, color = Color.White, fontSize = 13.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(notif.timeText, color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
                                                    }
                                                    if (showBody.isNotEmpty()) {
                                                        Text(text = showBody, color = Color.White.copy(alpha = 0.86f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable { LockNotificationStore.dismiss(notif.key) },
                                                    contentAlignment = Alignment.Center
                                                ) { Text("X", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = smoothOffsetY * 1.18f; alpha = topElementsAlpha },
                            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (customizing && !lockState.showWidgets) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(22.dp))
                                        .border(1.2.dp, Color.White.copy(0.65f), RoundedCornerShape(22.dp)).background(Color.White.copy(0.10f))
                                        .clickable { onUpdateLockState(lockState.copy(showWidgets = true)) },
                                    contentAlignment = Alignment.Center
                                ) { Text("+  ADD WIDGETS", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                            } else if (lockState.showWidgets) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LiquidGlassSurface(Modifier.weight(1f).height(86.dp), 24.dp, lockState.glassAlpha, borderAlpha = lockState.borderAlpha, onClick = if (customizing) { { onUpdateLockState(lockState.copy(showWidgets = false)) } } else null) {
                                        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center) {
                                            Text("Mehsana 23", color = Color.White, fontSize = 14.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold)
                                            Text("Clear Sky H:31 L:18", color = Color.White.copy(0.84f), fontSize = 11.sp)
                                        }
                                    }
                                    LiquidGlassSurface(Modifier.weight(1f).height(86.dp), 24.dp, lockState.glassAlpha, borderAlpha = lockState.borderAlpha, onClick = if (customizing) { { onUpdateLockState(lockState.copy(showWidgets = false)) } } else null) {
                                        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center) {
                                            Text(subDate, color = Color.White, fontSize = 14.sp, fontFamily = iosTextFont, fontWeight = FontWeight.Bold)
                                            Text("Battery $batteryPct%", color = Color.White.copy(0.84f), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                                .graphicsLayer { translationY = -smoothOffsetY * 0.96f; alpha = bottomIconsAlpha },
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                        ) {
                            LockActionCircle(iconForAction(lockState.leftAction), lockState.leftAction == "torch" && torchOn, lockState.glassAlpha, lockState.borderAlpha) {
                                if (customizing) onUpdateLockState(lockState.copy(leftAction = if (lockState.leftAction == "torch") "calc" else "torch"))
                                else triggerLockAction(lockState.leftAction, context, onToggleTorch, onOpenCalc, onOpenTimer)
                            }
                            LockActionCircle(iconForAction(lockState.rightAction), false, lockState.glassAlpha, lockState.borderAlpha) {
                                if (customizing) onUpdateLockState(lockState.copy(rightAction = if (lockState.rightAction == "camera") "timer" else "camera"))
                                else triggerLockAction(lockState.rightAction, context, onToggleTorch, onOpenCalc, onOpenTimer)
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showPasscode, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
            WaterdropPasscodeScreen(
                lockState = lockState,
                onSuccess = { showPasscode = false; onUnlock() },
                onCancel = { showPasscode = false }
            )
        }
    
        if (_voidState.enabled && _voidState.showFingerprintIcon) {
            VoidFingerprintUnlockButton(
                onUnlock = { onUnlock() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 30.dp)
            )
        }
}
}

@Composable
private fun WaterdropPasscodeScreen(
    lockState: LockCustomState,
    onSuccess: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val iosSemiFont = rememberIosTextFont(semiBold = true)
    val iosNumFont = rememberIosNumberCornerFont()

    var entered by remember { mutableStateOf("") }
    val shakeX = remember { Animatable(0f) }

    fun onDigit(d: String) {
        if (entered.length >= 6) return
        val next = entered + d
        entered = next
        if (next.length == 6) {
            if (next == lockState.passcodePin) {
                scope.launch { delay(100L); entered = ""; onSuccess() }
            } else {
                scope.launch {
                    listOf(-26f, 26f, -18f, 18f, -10f, 10f, 0f).forEach { target -> shakeX.animateTo(target, tween(42)) }
                    entered = ""
                }
            }
        }
    }

    val rows = listOf(
        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ")
    )

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.24f)).statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(top = 34.dp)) {
            Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text("Enter Passcode", color = Color.White, fontSize = 20.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.graphicsLayer { translationX = shakeX.value }) {
                repeat(6) { idx ->
                    val filled = idx < entered.length
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(if (filled) Color.White else Color.Transparent).border(1.5.dp, Color.White.copy(alpha = 0.90f), CircleShape))
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { (num, sub) -> WaterdropPasscodeKey(num, sub, lockState, iosNumFont) { onDigit(num) } }
                }
            }
            WaterdropPasscodeKey("0", "", lockState, iosNumFont) { onDigit("0") }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Emergency", color = Color.White, fontSize = 16.sp, fontFamily = iosSemiFont, modifier = Modifier.clickable { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }.padding(8.dp))
            Text(text = if (entered.isNotEmpty()) "Delete" else "Cancel", color = Color.White, fontSize = 16.sp, fontFamily = iosSemiFont, modifier = Modifier.clickable { if (entered.isNotEmpty()) entered = entered.dropLast(1) else onCancel() }.padding(8.dp))
        }
    }
}

@Composable
private fun WaterdropPasscodeKey(
    digit: String,
    letters: String,
    lockState: LockCustomState,
    numFont: androidx.compose.ui.text.font.FontFamily,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.90f else 1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "keyBounce")
    val tint = if (pressed) Color.White.copy(alpha = 0.34f) else Color.Transparent

    Box(
        modifier = Modifier
            .size(78.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .waterdropGlass(
                cornerRadius = 39.dp,
                fillAlpha = (lockState.glassAlpha + 0.04f).coerceIn(0.14f, 0.42f),
                borderAlpha = (lockState.borderAlpha + 0.16f).coerceAtMost(0.96f),
                waterdropIntensity = lockState.waterdropIntensity,
                tintColor = tint,
                refraction = lockState.waterdropRefraction
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(text = digit, color = Color.White, fontSize = 32.sp, fontFamily = numFont, fontWeight = FontWeight.Normal, lineHeight = 34.sp)
            if (letters.isNotEmpty()) {
                Text(text = letters, color = Color.White.copy(alpha = 0.88f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            }
        }
    }
}

private fun iconForAction(action: String): ImageVector = when (action) {
    "torch" -> Icons.Rounded.FlashlightOn
    "calc" -> Icons.Rounded.Calculate
    "timer" -> Icons.Rounded.Timer
    else -> Icons.Rounded.CameraAlt
}

private fun triggerLockAction(action: String, context: Context, onToggleTorch: () -> Unit, onOpenCalc: () -> Unit, onOpenTimer: () -> Unit) {
    when (action) {
        "torch" -> onToggleTorch()
        "calc" -> onOpenCalc()
        "timer" -> onOpenTimer()
        else -> runCatching { context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

@Composable
private fun LockActionCircle(icon: ImageVector, active: Boolean, glassAlpha: Float, borderAlpha: Float, onClick: () -> Unit) {
    LiquidGlassSurface(Modifier.liquidTouchRubberBand(1.30f).size(54.dp), 27.dp, glassAlpha, borderAlpha = borderAlpha, activeWhite = active, onClick = onClick) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (active) Color(0xFF0F172A) else Color.White, modifier = Modifier.size(24.dp))
        }
    }
}
