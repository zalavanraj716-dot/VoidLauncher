package com.vanraj.ios26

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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun VoidFingerprintUnlockButton(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    accentColor: Color = Color(0xFF38BDF8)
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    var unlockedBurst by remember { mutableStateOf(false) }
    val curUnlock by rememberUpdatedState(onUnlock)

    val pulseTr = rememberInfiniteTransition(label = "voidFpPulse")
    val ringPulse by pulseTr.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "fpRingPulse"
    )
    val glowAlpha by pulseTr.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.68f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "fpGlowAlpha"
    )

    val pressScale by animateFloatAsState(
        targetValue = when {
            unlockedBurst -> 1.24f
            pressed -> 1.12f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f),
        label = "fpScale"
    )

    LaunchedEffect(unlockedBurst) {
        if (unlockedBurst) {
            delay(130L)
            curUnlock()
            unlockedBurst = false
            pressed = false
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size + 26.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val releasedEarly = withTimeoutOrNull(260L) {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id }
                                if (ch == null || !ch.pressed) return@withTimeoutOrNull true
                            }
                        }
                        if (releasedEarly == true) {
                            // Quick tap also unlocks smoothly
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            unlockedBurst = true
                        } else {
                            // Held on sensor -> glowing unlock burst
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            unlockedBurst = true
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseR = this.size.minDimension * 0.36f
                val activeGlow = if (pressed || unlockedBurst) 0.92f else glowAlpha

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = activeGlow * 0.55f),
                            accentColor.copy(alpha = activeGlow * 0.14f),
                            Color.Transparent
                        ),
                        center = c,
                        radius = baseR * 1.42f * ringPulse
                    ),
                    radius = baseR * 1.42f * ringPulse,
                    center = c
                )

                drawCircle(
                    color = accentColor.copy(alpha = if (pressed) 0.90f else 0.45f),
                    radius = baseR * (if (pressed) 1.15f else ringPulse * 0.98f),
                    center = c,
                    style = Stroke(width = if (pressed) 3.2f else 1.8f)
                )
            }

            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xCC121A2C),
                                Color(0xAA070A12)
                            )
                        )
                    )
                    .border(
                        width = if (pressed) 1.8.dp else 1.1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (pressed) 0.90f else 0.48f),
                                accentColor.copy(alpha = if (pressed) 0.92f else 0.35f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = "Unlock",
                    tint = if (pressed || unlockedBurst) Color.White else Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size((size.value * 0.56f).dp)
                )
            }
        }

        Text(
            text = if (pressed) "Unlocking..." else "Touch fingerprint to unlock",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 4f))
        )
    }
}

@Composable
fun VoidLockClockBanner(
    timeText: String,
    dateText: String,
    clockStyle: VoidClockStyle,
    modifier: Modifier = Modifier
) {
    val parts = remember(timeText) { timeText.split(":") }
    val hh = parts.getOrNull(0).orEmpty()
    val mm = parts.getOrNull(1).orEmpty()
    val shadowStyle = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.46f), Offset(0f, 4f), 14f))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Text(
                text = dateText,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        when (clockStyle) {
            VoidClockStyle.VOID_BIG -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = hh,
                        color = Color.White,
                        fontSize = 104.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 92.sp,
                        letterSpacing = (-3).sp,
                        style = shadowStyle
                    )
                    Text(
                        text = mm,
                        color = Color(0xFFE0F2FE),
                        fontSize = 104.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 92.sp,
                        letterSpacing = (-3).sp,
                        style = shadowStyle
                    )
                }
            }
            VoidClockStyle.OPPO_TALL -> {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontSize = 98.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    style = shadowStyle,
                    modifier = Modifier.graphicsLayer {
                        scaleX = 0.78f
                        scaleY = 1.38f
                    }
                )
            }
            VoidClockStyle.MINIMAL -> {
                Text(
                    text = timeText,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Thin,
                    letterSpacing = 2.sp,
                    style = shadowStyle
                )
            }
            VoidClockStyle.CLASSIC -> {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontSize = 86.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1).sp,
                    style = shadowStyle
                )
            }
        }
    }
}
