package com.vanraj.voidlauncher
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

internal fun voidToggleTorch(context: Context, enable: Boolean): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        val camId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        cm.setTorchMode(camId, enable)
        enable
    }.getOrDefault(false)
}

@Composable
fun VoidLockScreen(
    config: VoidConfig,
    tilt: Offset,
    onUnlock: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var torchOn by remember { mutableStateOf(false) }
    var timeText by remember { mutableStateOf(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date())) }
    var dateText by remember { mutableStateOf(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())) }
    var batteryPct by remember { mutableIntStateOf(voidBatteryPct(context)) }

    BackHandler(enabled = true) { onUnlock() }

    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            timeText = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
            dateText = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
            batteryPct = voidBatteryPct(context)
            delay((60_000L - (System.currentTimeMillis() % 60_000L)).coerceAtLeast(1500L))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = down.position
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) break
                        val dx = ch.position.x - start.x
                        val dy = ch.position.y - start.y
                        if (dy < -72.dp.toPx() && abs(dy) > abs(dx) * 1.4f) {
                            ch.consume()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onUnlock()
                            break
                        }
                    }
                }
            }
    ) {
        when (config.wallpaperStyle) {
            VoidWallpaperStyle.PRISM -> VoidPrismBackground(tilt = tilt, speed = config.prismSpeed)
            VoidWallpaperStyle.SPATIAL -> VoidSpatialWallpaper(
                tilt = tilt,
                modifier = Modifier.fillMaxSize(),
                middleContent = {
                    VoidLockClockView(
                        timeText = timeText,
                        dateText = dateText,
                        style = config.clockStyle,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 84.dp)
                            .graphicsLayer {
                                translationX = tilt.x * 14f
                                translationY = tilt.y * 10f
                            }
                    )
                }
            )
            VoidWallpaperStyle.TRANSPARENT -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Battery pill + Settings shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(0.14f))
                        .border(0.8.dp, Color.White.copy(0.24f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.BatteryChargingFull, null, tint = Color(0xFF34D399), modifier = Modifier.size(14.dp))
                    Text("$batteryPct%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp).clip(CircleShape)
                        .background(Color.White.copy(0.14f))
                        .border(0.8.dp, Color.White.copy(0.24f), CircleShape)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Tune, "Lock Settings", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            // Center Void Big / Oppo Tall Clock
            if (config.wallpaperStyle != VoidWallpaperStyle.SPATIAL) {
                VoidLockClockView(
                    timeText = timeText,
                    dateText = dateText,
                    style = config.clockStyle,
                    modifier = Modifier.graphicsLayer {
                        translationX = tilt.x * 14f
                        translationY = tilt.y * 10f
                    }
                )
            } else {
                Box(modifier = Modifier.size(1.dp))
            }

            // Bottom Fingerprint Unlock + Torch & Camera
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (config.showFingerprint) {
                    VoidFingerprintPad(onUnlock = onUnlock)
                } else {
                    Text(
                        text = "Swipe up to unlock",
                        color = Color.White.copy(0.75f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp).clip(CircleShape)
                            .background(if (torchOn) Color.White else Color.Black.copy(0.45f))
                            .border(1.dp, Color.White.copy(0.32f), CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                torchOn = voidToggleTorch(context, !torchOn)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.FlashlightOn,
                            "Flashlight",
                            tint = if (torchOn) Color(0xFF111827) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp).clip(CircleShape)
                            .background(Color.Black.copy(0.45f))
                            .border(1.dp, Color.White.copy(0.32f), CircleShape)
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CameraAlt, "Camera", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VoidLockClockView(
    timeText: String,
    dateText: String,
    style: VoidClockStyle,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bigFont = remember { VoidAssets.loadClockFont(context, "bigFont.ttf") }
    val clock1Font = remember { VoidAssets.loadClockFont(context, "Clock1.ttf") }
    val clock2Font = remember { VoidAssets.loadClockFont(context, "Clock2.otf") }
    val parts = remember(timeText) { timeText.split(":") }
    val hh = parts.getOrNull(0).orEmpty()
    val mm = parts.getOrNull(1).orEmpty()
    val shadow = TextStyle(shadow = Shadow(Color.Black.copy(0.48f), Offset(0f, 4f), 14f))

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(0.12f))
                .border(0.8.dp, Color.White.copy(0.24f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            Text(dateText, color = Color.White.copy(0.92f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }

        when (style) {
            VoidClockStyle.VOID_BIG -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(hh, color = Color.White, fontSize = 108.sp, fontFamily = bigFont, fontWeight = FontWeight.ExtraBold, lineHeight = 96.sp, letterSpacing = (-2).sp, style = shadow)
                    Text(mm, color = Color(0xFFBAE6FD), fontSize = 108.sp, fontFamily = bigFont, fontWeight = FontWeight.Light, lineHeight = 96.sp, letterSpacing = (-2).sp, style = shadow)
                }
            }
            VoidClockStyle.OPPO_TALL -> {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontSize = 92.sp,
                    fontFamily = clock2Font,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    style = shadow,
                    modifier = Modifier.padding(vertical = 16.dp).graphicsLayer {
                        scaleX = 0.80f
                        scaleY = 1.40f
                    }
                )
            }
            VoidClockStyle.MINIMAL -> {
                Text(timeText, color = Color.White.copy(0.95f), fontSize = 74.sp, fontFamily = clock1Font, fontWeight = FontWeight.Thin, letterSpacing = 3.sp, style = shadow)
            }
            VoidClockStyle.CLASSIC -> {
                Text(timeText, color = Color.White, fontSize = 86.sp, fontFamily = clock1Font, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp, style = shadow)
            }
        }
    }
}

@Composable
private fun VoidFingerprintPad(onUnlock: () -> Unit) {
    val fpContext = LocalContext.current
    val fpBmp = remember { VoidAssets.loadFingerprint(fpContext) }
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    var burst by remember { mutableStateOf(false) }
    val curUnlock by rememberUpdatedState(onUnlock)

    val pulseTr = rememberInfiniteTransition(label = "fpPulse")
    val ringScale by pulseTr.animateFloat(0.88f, 1.14f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "fpRing")
    val ringAlpha by pulseTr.animateFloat(0.26f, 0.66f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "fpAlpha")
    val padScale by animateFloatAsState(if (burst) 1.24f else if (pressed) 1.12f else 1f, spring(0.56f, 460f), label = "fpScale")

    LaunchedEffect(burst) {
        if (burst) {
            delay(120L)
            curUnlock()
            burst = false
            pressed = false
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer { scaleX = padScale; scaleY = padScale }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        withTimeoutOrNull(220L) {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id }
                                if (ch == null || !ch.pressed) return@withTimeoutOrNull true
                            }
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        burst = true
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.36f
                val accent = Color(0xFF38BDF8)
                val glow = if (pressed || burst) 0.90f else ringAlpha
                drawCircle(
                    brush = Brush.radialGradient(listOf(accent.copy(glow * 0.55f), accent.copy(glow * 0.14f), Color.Transparent), c, r * 1.4f * ringScale),
                    radius = r * 1.4f * ringScale,
                    center = c
                )
                drawCircle(
                    color = accent.copy(if (pressed) 0.92f else 0.48f),
                    radius = r * (if (pressed) 1.14f else ringScale),
                    center = c,
                    style = Stroke(if (pressed) 3.2f else 1.8f)
                )
            }
            Box(
                modifier = Modifier
                    .size(70.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xCC121A2C), Color(0xB0070A12))))
                    .border(1.2.dp, Brush.linearGradient(listOf(Color.White.copy(0.55f), Color(0xFF38BDF8).copy(0.60f))), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (fpBmp != null) {
                    Image(
                        bitmap = fpBmp,
                        contentDescription = "Unlock",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(50.dp).clip(CircleShape)
                    )
                } else {
                    Icon(Icons.Rounded.Fingerprint, "Unlock", tint = Color.White, modifier = Modifier.size(38.dp))
                }
            }
        }
        Text(
            text = if (pressed) "Unlocking..." else "Touch fingerprint or swipe up",
            color = Color.White.copy(0.74f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
