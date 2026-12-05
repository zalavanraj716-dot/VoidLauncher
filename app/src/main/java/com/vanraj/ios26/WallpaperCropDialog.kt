package com.vanraj.ios26

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun WallpaperCropDialog(
    sourceBitmap: Bitmap,
    initialTarget: WallpaperTarget,
    lockState: LockCustomState,
    onCancel: () -> Unit,
    onConfirm: (cropped: Bitmap, target: WallpaperTarget) -> Unit
) {
    val imgBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
    val semiFont = rememberIosTextFont(semiBold = true)

    var selectedTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var vpW by remember { mutableFloatStateOf(1f) }
    var vpH by remember { mutableFloatStateOf(1f) }

    fun clampOffsets(z: Float, x: Float, y: Float): Pair<Float, Float> {
        val bw = sourceBitmap.width.toFloat().coerceAtLeast(1f)
        val bh = sourceBitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = max(vpW / bw, vpH / bh)
        val totalScale = baseScale * z
        val maxX = ((bw * totalScale - vpW) / 2f).coerceAtLeast(0f)
        val maxY = ((bh * totalScale - vpH) / 2f).coerceAtLeast(0f)
        return x.coerceIn(-maxX, maxX) to y.coerceIn(-maxY, maxY)
    }

    fun renderExactCrop(): Bitmap {
        val bw = sourceBitmap.width.toFloat().coerceAtLeast(1f)
        val bh = sourceBitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = max(vpW / bw, vpH / bh)
        val totalScale = (baseScale * zoom).coerceAtLeast(0.01f)

        val srcLeft = (bw / 2f + (0f - (vpW / 2f + panX)) / totalScale).roundToInt().coerceIn(0, sourceBitmap.width - 1)
        val srcTop = (bh / 2f + (0f - (vpH / 2f + panY)) / totalScale).roundToInt().coerceIn(0, sourceBitmap.height - 1)
        val srcRight = (bw / 2f + (vpW - (vpW / 2f + panX)) / totalScale).roundToInt().coerceIn(srcLeft + 1, sourceBitmap.width)
        val srcBottom = (bh / 2f + (vpH - (vpH / 2f + panY)) / totalScale).roundToInt().coerceIn(srcTop + 1, sourceBitmap.height)

        val outW = 1080
        val outH = (outW * (vpH / vpW.coerceAtLeast(1f))).roundToInt().coerceIn(1080, 2460)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(sourceBitmap, Rect(srcLeft, srcTop, srcRight, srcBottom), Rect(0, 0, outW, outH), paint)
        return out
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged {
                    vpW = it.width.toFloat().coerceAtLeast(1f)
                    vpH = it.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(vpW, vpH) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.5f)
                        val (cx, cy) = clampOffsets(nextZoom, panX + pan.x, panY + pan.y)
                        zoom = nextZoom
                        panX = cx
                        panY = cy
                    }
                }
        ) {
            // Interactive Zoomable & Draggable Wallpaper Image
            Image(
                bitmap = imgBitmap,
                contentDescription = "Wallpaper Preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX
                        translationY = panY
                    }
            )

            // Live Reference Overlay (Shows Lock Clock or Home Dock so user frames subject accurately!)
            if (selectedTarget == WallpaperTarget.LOCK || selectedTarget == WallpaperTarget.BOTH) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = (28 + lockState.clockTopOffsetDp.coerceIn(-10, 320)).dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Sun Nov 29", color = Color.White.copy(alpha = 0.90f), fontSize = 18.sp, fontFamily = semiFont, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    GlassDigitalClockText(timeText = "11:57", lockState = lockState)
                }
            } else {
                // Home Screen Dock framing guide
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 104.dp)
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(30.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Home Screen Dock Preview", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Top Action Bar (Cancel / Reset / Set)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onCancel() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("Cancel", color = Color.White, fontSize = 13.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { zoom = 1f; panX = 0f; panY = 0f }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Reset", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0A84FF))
                        .clickable { onConfirm(renderExactCrop(), selectedTarget) }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text("Set", color = Color.White, fontSize = 13.sp, fontFamily = semiFont, fontWeight = FontWeight.Bold)
                }
            }

            // Bottom Hint + Target Selector Pills (Lock Screen / Home Screen / Both)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Pinch to Zoom / Cut  |  Drag to Move (${"%.1f".format(zoom)}x)",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CropTargetChip("Lock Screen", selectedTarget == WallpaperTarget.LOCK, Modifier.weight(1f)) {
                        selectedTarget = WallpaperTarget.LOCK
                    }
                    CropTargetChip("Home Screen", selectedTarget == WallpaperTarget.HOME, Modifier.weight(1f)) {
                        selectedTarget = WallpaperTarget.HOME
                    }
                    CropTargetChip("Both", selectedTarget == WallpaperTarget.BOTH, Modifier.weight(1f)) {
                        selectedTarget = WallpaperTarget.BOTH
                    }
                }
            }
        }
    }
}

@Composable
private fun CropTargetChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(0xFF0A84FF) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
