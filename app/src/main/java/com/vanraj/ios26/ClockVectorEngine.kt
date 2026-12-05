package com.vanraj.ios26

import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrixColorFilter
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt

val CLOCK_FONT_NAMES = listOf(
    "iOS 26",
    "iOS Soft",
    "SF Pro",
    "Serif",
    "Tall Pro",
    "Mono",
    "Italic",
    "Bold",
    "Thin",
    "Retro"
)

private fun buildVividAndroidColorFilter(brightness: Float, saturation: Float = 1.12f): ColorMatrixColorFilter? {
    val b = brightness.coerceIn(0.75f, 1.45f)
    val s = saturation.coerceIn(0.80f, 1.40f)
    if (kotlin.math.abs(b - 1f) < 0.01f && kotlin.math.abs(s - 1f) < 0.01f) return null
    val cm = android.graphics.ColorMatrix().apply { setSaturation(s) }
    val lift = ((b - 1f) * 28f).coerceIn(-40f, 48f)
    val scale = (1f + (b - 1f) * 0.50f).coerceIn(0.75f, 1.35f)
    val v = cm.array
    v[0] *= scale; v[1] *= scale; v[2] *= scale; v[4] += lift
    v[5] *= scale; v[6] *= scale; v[7] *= scale; v[9] += lift
    v[10] *= scale; v[11] *= scale; v[12] *= scale; v[14] += lift
    return ColorMatrixColorFilter(cm)
}

/**
 * True parametric iOS 26 stretchy vector digits (0-9, :):
 * Vertical height elongates cleanly while stroke thickness stays 100% uniform (NO rubber stretch, ZERO pixelation!).
 */
private fun buildParametricTallClockPath(
    timeText: String,
    baseHeightPx: Float,
    sx: Float,
    sy: Float,
    thick: Float,
    softCaps: Boolean
): Path {
    val glyphH = (baseHeightPx * sy).coerceAtLeast(24f)
    val baseW = (baseHeightPx * 0.50f * sx).coerceAtLeast(16f)
    val strokeW = (baseHeightPx * (0.045f + thick * 0.215f)).coerceIn(3f, baseW * 0.56f)
    val gap = strokeW + baseW * 0.18f

    val strokePath = Path()
    val dotPath = Path()
    var cursorX = 0f

    for (ch in timeText) {
        when (ch) {
            ':' -> {
                val colW = strokeW * 1.45f
                val cx = cursorX + colW * 0.5f
                val r = strokeW * 0.54f
                if (softCaps) {
                    dotPath.addRoundRect(RectF(cx - r, glyphH * 0.30f - r, cx + r, glyphH * 0.30f + r * 1.15f), r, r, Path.Direction.CW)
                    dotPath.addRoundRect(RectF(cx - r, glyphH * 0.68f - r, cx + r, glyphH * 0.68f + r * 1.15f), r, r, Path.Direction.CW)
                } else {
                    dotPath.addCircle(cx, glyphH * 0.32f, r, Path.Direction.CW)
                    dotPath.addCircle(cx, glyphH * 0.68f, r, Path.Direction.CW)
                }
                cursorX += colW + strokeW * 0.65f + baseW * 0.14f
            }
            in '0'..'9' -> {
                val w = if (ch == '1') baseW * 0.62f else baseW
                addParametricDigitStroke(strokePath, ch, cursorX, 0f, w, glyphH, softCaps)
                cursorX += w + gap
            }
            else -> cursorX += baseW * 0.4f
        }
    }

    val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        strokeCap = if (softCaps) Paint.Cap.ROUND else Paint.Cap.BUTT
        strokeJoin = Paint.Join.ROUND
    }
    val filled = Path()
    outlinePaint.getFillPath(strokePath, filled)
    filled.addPath(dotPath)
    filled.fillType = Path.FillType.WINDING
    return filled
}

private fun addParametricDigitStroke(
    p: Path,
    digit: Char,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    soft: Boolean
) {
    val rx = w * 0.48f
    val ry = min(w * 0.48f, h * 0.23f)
    val midY = y + h * 0.48f
    val rBot = min(w * 0.50f, h * 0.25f)

    when (digit) {
        '0' -> {
            p.addRoundRect(RectF(x, y, x + w, y + h), rx, ry, Path.Direction.CW)
        }
        '1' -> {
            val stemX = x + w * 0.62f
            p.moveTo(x + w * 0.16f, y + min(w * 0.44f, h * 0.19f))
            p.lineTo(stemX, y)
            p.lineTo(stemX, y + h)
            if (soft) {
                p.moveTo(x + w * 0.24f, y + h)
                p.lineTo(x + w * 0.96f, y + h)
            }
        }
        '2' -> {
            p.moveTo(x + w * 0.04f, y + ry * 0.96f)
            p.arcTo(RectF(x, y, x + w, y + ry * 2f), 182f, 178f, false)
            p.cubicTo(x + w, y + h * 0.44f, x + w * 0.08f, y + h * 0.68f, x, y + h)
            p.lineTo(x + w, y + h)
        }
        '3' -> {
            val topR = min(w * 0.46f, h * 0.22f)
            p.moveTo(x + w * 0.08f, y + topR * 0.78f)
            p.arcTo(RectF(x + w * 0.05f, y, x + w * 0.95f, y + topR * 2f), 192f, 168f, false)
            p.cubicTo(x + w * 0.95f, midY - topR * 0.15f, x + w * 0.72f, midY, x + w * 0.38f, midY)
            p.cubicTo(x + w * 0.78f, midY, x + w, midY + rBot * 0.22f, x + w, y + h - rBot)
            p.arcTo(RectF(x, y + h - rBot * 2f, x + w, y + h), 0f, 168f, false)
        }
        '4' -> {
            val barY = y + h * 0.67f
            val stemX = x + w * 0.72f
            p.moveTo(stemX, y + h)
            p.lineTo(stemX, y)
            p.lineTo(x, barY)
            p.lineTo(x + w, barY)
        }
        '5' -> {
            val waistY = y + h * 0.43f
            p.moveTo(x + w * 0.94f, y)
            p.lineTo(x + w * 0.10f, y)
            p.lineTo(x + w * 0.05f, waistY)
            p.cubicTo(x + w * 0.22f, waistY - rBot * 0.35f, x + w, waistY - rBot * 0.18f, x + w, y + h - rBot)
            p.arcTo(RectF(x, y + h - rBot * 2f, x + w, y + h), 0f, 166f, false)
        }
        '6' -> {
            val bowlTop = y + h * 0.44f
            val bowlRy = min(w * 0.48f, (y + h - bowlTop) * 0.49f)
            p.addRoundRect(RectF(x, bowlTop, x + w, y + h), rx, bowlRy, Path.Direction.CW)
            p.moveTo(x, bowlTop + bowlRy)
            p.lineTo(x, y + ry)
            p.arcTo(RectF(x, y, x + w, y + ry * 2f), 180f, 148f, false)
        }
        '7' -> {
            p.moveTo(x, y)
            p.lineTo(x + w, y)
            p.cubicTo(x + w * 0.96f, y + h * 0.18f, x + w * 0.40f, y + h * 0.56f, x + w * 0.28f, y + h)
        }
        '8' -> {
            val topRy = min(w * 0.45f, h * 0.23f)
            val botRy = min(w * 0.48f, h * 0.25f)
            p.addRoundRect(RectF(x + w * 0.06f, y, x + w * 0.94f, midY), w * 0.44f, topRy, Path.Direction.CW)
            p.addRoundRect(RectF(x, midY, x + w, y + h), rx, botRy, Path.Direction.CW)
        }
        '9' -> {
            val bowlBot = y + h * 0.56f
            val bowlRy = min(w * 0.48f, (bowlBot - y) * 0.49f)
            p.addRoundRect(RectF(x, y, x + w, bowlBot), rx, bowlRy, Path.Direction.CW)
            p.moveTo(x + w, bowlBot - bowlRy)
            p.lineTo(x + w, y + h - ry)
            p.arcTo(RectF(x, y + h - ry * 2f, x + w, y + h), 0f, 148f, false)
        }
    }
}

/**
 * High-resolution true vector Path for typography clock fonts (Fonts 2..9).
 * Uses full target height textSize + variable font 'wdth'/'wght' axes so digits elongate crisply without pixelation.
 */
private fun buildTypographyClockPath(
    timeText: String,
    fontIndex: Int,
    baseHeightPx: Float,
    sx: Float,
    sy: Float,
    thick: Float
): Path {
    val weight = when (fontIndex) {
        7 -> (750 + (thick * 200f).toInt()).coerceIn(700, 950)
        8 -> (150 + (thick * 260f).toInt()).coerceIn(120, 420)
        else -> (220 + (thick * 680f).toInt()).coerceIn(200, 900)
    }
    val isItalic = (fontIndex == 6)
    val baseFamily = when (fontIndex) {
        3, 6 -> Typeface.SERIF
        5 -> Typeface.MONOSPACE
        else -> Typeface.SANS_SERIF
    }
    val tf = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Typeface.create(baseFamily, weight, isItalic)
    } else {
        Typeface.create(baseFamily, if (weight >= 600) Typeface.BOLD else if (isItalic) Typeface.ITALIC else Typeface.NORMAL)
    }

    val fontHeightScale = when (fontIndex) {
        4 -> 1.18f // Tall Pro
        9 -> 0.96f // Retro
        else -> 1.0f
    }
    val targetTextSize = (baseHeightPx * sy * fontHeightScale).coerceAtLeast(36f)
    val condensedRatio = (sx / sy.coerceAtLeast(0.55f)).let { r ->
        when (fontIndex) {
            4 -> r * 0.72f
            5 -> r * 0.88f
            9 -> r * 1.08f
            else -> r
        }
    }.coerceIn(0.38f, 1.55f)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = tf
        textSize = targetTextSize
        textScaleX = condensedRatio
        letterSpacing = if (fontIndex == 4) -0.05f else if (fontIndex == 5) -0.02f else -0.03f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val wdthAxis = (100f * condensedRatio).roundToInt().coerceIn(50, 125)
            runCatching { fontVariationSettings = "'wght' $weight, 'wdth'$wdthAxis" }
        }
    }

    val out = Path()
    paint.getTextPath(timeText, 0, timeText.length, 0f, 0f, out)
    out.fillType = Path.FillType.WINDING
    return out
}

private data class PreparedClockGeometry(
    val path: Path,
    val contentWidthPx: Float,
    val contentHeightPx: Float
)

private fun prepareCenteredClockGeometry(
    timeText: String,
    fontIndex: Int,
    baseHeightPx: Float,
    sx: Float,
    sy: Float,
    thick: Float,
    maxAvailWidthPx: Float,
    canvasWidthPx: Float,
    padPx: Float
): PreparedClockGeometry {
    val raw = when (fontIndex.coerceIn(0, CLOCK_FONT_NAMES.lastIndex)) {
        0 -> buildParametricTallClockPath(timeText, baseHeightPx, sx, sy, thick, softCaps = false)
        1 -> buildParametricTallClockPath(timeText, baseHeightPx, sx, sy, thick, softCaps = true)
        else -> buildTypographyClockPath(timeText, fontIndex, baseHeightPx, sx, sy, thick)
    }

    val bounds = RectF()
    raw.computeBounds(bounds, true)
    val bw = bounds.width().coerceAtLeast(1f)
    val bh = bounds.height().coerceAtLeast(1f)

    val fitX = if (bw > maxAvailWidthPx) maxAvailWidthPx / bw else 1f
    val finalW = bw * fitX

    val m = Matrix()
    m.postTranslate(-bounds.left, -bounds.top)
    if (fitX < 0.999f) m.postScale(fitX, 1f)
    m.postTranslate((canvasWidthPx - finalW) * 0.5f, padPx)
    raw.transform(m)

    return PreparedClockGeometry(raw, finalW, bh)
}

@Composable
fun RenderVectorWaterdropClock(
    timeText: String,
    lockState: LockCustomState,
    scaleMultiplier: Float = 1f,
    blurredBackdrop: ImageBitmap? = null
) {
    val backdrop = LocalBackdropBlur.current
    val sharpWall = backdrop.lockWallpaper ?: backdrop.wallpaper
    val effectiveBlurred = blurredBackdrop ?: backdrop.lockBlurred
    val wallBrightness = LocalWallpaperBrightness.current
    val androidWallFilter = remember(wallBrightness) { buildVividAndroidColorFilter(wallBrightness, 1.12f) }
    val density = LocalDensity.current.density

    var clockRootPos by remember { mutableStateOf(Offset.Zero) }

    val fontIdx = lockState.clockFontIndex.coerceIn(0, CLOCK_FONT_NAMES.lastIndex)
    val thick = lockState.clockThickness.coerceIn(0f, 1f)
    val baseSizeDp = lockState.clockSizeSp.coerceIn(64f, 185f) * scaleMultiplier
    val baseHeightPx = baseSizeDp * density * 0.84f
    val sx = lockState.clockScaleX.coerceIn(0.45f, 1.80f)
    val sy = lockState.clockScaleY.coerceIn(0.50f, 2.50f)

    val tint = if (lockState.clockColorArgb == 0x00FFFFFFL) Color.White else Color(lockState.clockColorArgb)
    val op = lockState.clockOpacity.coerceIn(0.08f, 1f)
    val isSolid = !lockState.clockGlassMode || lockState.clockGlassStyle == "solid"
    val liquidAmt = lockState.clockLiquidAmount.coerceIn(0f, 1f)
    val frostAmt = lockState.clockFrostedAmount.coerceIn(0f, 1f)
    val dropDepth = lockState.clockDropDepth.coerceIn(0f, 1f)
    val edgeSmooth = lockState.clockEdgeSmooth.coerceIn(0f, 1f)
    val borderStrokePx = (lockState.clockBorderWidth.coerceIn(0f, 4.5f) * 1.15f * density * scaleMultiplier)
    val glow = lockState.clockBorderGlow.coerceIn(0f, 1f)

    val waterdropEffect = if (!isSolid) {
        rememberClockWaterdropRenderEffect(liquidAmt, frostAmt, edgeSmooth, scaleMultiplier)
    } else null

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val canvasWidthPx = (maxWidth.value * density).coerceAtLeast(160f)
        val padPx = (18f * scaleMultiplier * density).coerceAtLeast(8f)
        val maxAvailWidthPx = (canvasWidthPx - padPx * 2f).coerceAtLeast(100f)

        val geom = remember(
            timeText,
            fontIdx,
            (baseHeightPx * 2f).roundToInt(),
            (sx * 100f).roundToInt(),
            (sy * 100f).roundToInt(),
            (thick * 100f).roundToInt(),
            canvasWidthPx.roundToInt()
        ) {
            prepareCenteredClockGeometry(
                timeText = timeText,
                fontIndex = fontIdx,
                baseHeightPx = baseHeightPx,
                sx = sx,
                sy = sy,
                thick = thick,
                maxAvailWidthPx = maxAvailWidthPx,
                canvasWidthPx = canvasWidthPx,
                padPx = padPx
            )
        }

        val totalHeightDp = ((geom.contentHeightPx + padPx * 2.15f) / density).dp
        val cornerRadiusPx = (edgeSmooth * baseHeightPx * 0.055f).coerceIn(0f, 16f * density)
        val cornerEffect = remember((cornerRadiusPx * 4f).roundToInt()) {
            if (cornerRadiusPx >= 0.6f) CornerPathEffect(cornerRadiusPx) else null
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeightDp)
                .onGloballyPositioned { clockRootPos = it.positionInRoot() }
        ) {
            // LAYER 1: Grounding Contact Shadow & Refracted Caustic Light Pool resting directly on wallpaper
            if (!isSolid && dropDepth > 0.02f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        val shAlpha = (0.36f * dropDepth * op).coerceIn(0f, 0.56f)
                        val shBlur = ((12f * dropDepth + 3.5f) * density * scaleMultiplier).coerceAtLeast(1f)
                        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = android.graphics.Color.argb((shAlpha * 255).toInt(), 0, 0, 0)
                            maskFilter = BlurMaskFilter(shBlur, BlurMaskFilter.Blur.NORMAL)
                            this.pathEffect = cornerEffect
                        }
                        nc.save()
                        nc.translate(1.8f * density * scaleMultiplier, (5.5f * dropDepth + 1.8f) * density * scaleMultiplier)
                        nc.drawPath(geom.path, shadowPaint)
                        nc.restore()

                        val caAlpha = (0.32f * liquidAmt * dropDepth * (1f - frostAmt * 0.55f) * op).coerceIn(0f, 0.45f)
                        if (caAlpha > 0.03f) {
                            val caPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = android.graphics.Color.argb((caAlpha * 255).toInt(), 255, 255, 255)
                                maskFilter = BlurMaskFilter((13f * density * scaleMultiplier).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                                this.pathEffect = cornerEffect
                            }
                            nc.save()
                            nc.translate(3.0f * density * scaleMultiplier, (8.2f * dropDepth + 2.2f) * density * scaleMultiplier)
                            nc.drawPath(geom.path, caPaint)
                            nc.restore()
                        }
                    }
                }
            }

            // LAYER 2: Crisp 1:1 Native Vector Waterdrop + Adjustable Frosted Wallpaper Interior
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (waterdropEffect != null) {
                            renderEffect = waterdropEffect
                        }
                    }
            ) {
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    val tintArgb = tint.toArgb()
                    val tR = android.graphics.Color.red(tintArgb)
                    val tG = android.graphics.Color.green(tintArgb)
                    val tB = android.graphics.Color.blue(tintArgb)

                    if (isSolid) {
                        val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = android.graphics.Color.argb((op * 255).toInt().coerceIn(10, 255), tR, tG, tB)
                            this.pathEffect = cornerEffect
                        }
                        nc.drawPath(geom.path, solidPaint)
                    } else {
                        val hasBackdrop = (sharpWall != null || effectiveBlurred != null) && scaleMultiplier >= 0.85f
                        val layerId = nc.saveLayer(0f, 0f, size.width, size.height, null)

                        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = android.graphics.Color.WHITE
                            this.pathEffect = cornerEffect
                        }
                        nc.drawPath(geom.path, maskPaint)

                        if (hasBackdrop) {
                            val rootW = backdrop.rootWidthPx.coerceAtLeast(1f)
                            val rootH = backdrop.rootHeightPx.coerceAtLeast(1f)

                            fun drawAlignedBmp(img: ImageBitmap, alphaF: Float, mode: PorterDuff.Mode) {
                                val abmp = img.asAndroidBitmap()
                                val bw = abmp.width.toFloat().coerceAtLeast(1f)
                                val bh = abmp.height.toFloat().coerceAtLeast(1f)
                                val cropScale = maxOf(rootW / bw, rootH / bh)
                                val drawW = bw * cropScale
                                val drawH = bh * cropScale
                                val localLeft = (rootW - drawW) * 0.5f - clockRootPos.x
                                val localTop = (rootH - drawH) * 0.5f - clockRootPos.y
                                val dst = RectF(localLeft, localTop, localLeft + drawW, localTop + drawH)
                                val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                    alpha = (alphaF.coerceIn(0f, 1f) * 255f).toInt()
                                    colorFilter = androidWallFilter
                                    xfermode = PorterDuffXfermode(mode)
                                }
                                nc.drawBitmap(abmp, null, dst, bp)
                            }

                            val baseImg = sharpWall ?: effectiveBlurred!!
                            drawAlignedBmp(baseImg, 1f, PorterDuff.Mode.SRC_IN)
                            if (effectiveBlurred != null && sharpWall != null && frostAmt > 0.01f) {
                                drawAlignedBmp(effectiveBlurred, frostAmt, PorterDuff.Mode.SRC_ATOP)
                            }

                            val tintOverlayA = ((0.06f + frostAmt * 0.30f) * op).coerceIn(0f, 0.78f)
                            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                                shader = LinearGradient(
                                    0f, padPx, 0f, padPx + geom.contentHeightPx,
                                    intArrayOf(
                                        android.graphics.Color.argb((tintOverlayA * 255).toInt(), 255, 255, 255),
                                        android.graphics.Color.argb((tintOverlayA * 0.55f * 255).toInt(), tR, tG, tB),
                                        android.graphics.Color.argb((tintOverlayA * 0.92f * 255).toInt(), 255, 255, 255)
                                    ),
                                    floatArrayOf(0f, 0.5f, 1f),
                                    Shader.TileMode.CLAMP
                                )
                            }
                            nc.drawRect(0f, 0f, size.width, size.height, tintPaint)
                        } else {
                            // Mini preview glass fill
                            val topA = ((0.36f + 0.38f * frostAmt) * op).coerceIn(0.10f, 0.90f)
                            val midA = ((0.14f + 0.28f * frostAmt) * op).coerceIn(0.06f, 0.75f)
                            val previewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                                shader = LinearGradient(
                                    0f, padPx, 0f, padPx + geom.contentHeightPx,
                                    intArrayOf(
                                        android.graphics.Color.argb((topA * 255).toInt(), 255, 255, 255),
                                        android.graphics.Color.argb((midA * 255).toInt(), tR, tG, tB),
                                        android.graphics.Color.argb((topA * 255).toInt(), 255, 255, 255)
                                    ),
                                    floatArrayOf(0f, 0.52f, 1f),
                                    Shader.TileMode.CLAMP
                                )
                            }
                            nc.drawRect(0f, 0f, size.width, size.height, previewPaint)
                        }

                        nc.restoreToCount(layerId)
                    }
                }
            }

            // LAYER 3: Smooth Anti-Aliased Wet Meniscus Specular Rim
            val effRimPx = if (!isSolid) {
                maxOf(borderStrokePx, (0.75f + 1.30f * liquidAmt) * density * scaleMultiplier)
            } else borderStrokePx

            if (effRimPx > 0.25f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        val rimAlpha = (0.34f + 0.56f * maxOf(glow, liquidAmt)).coerceIn(0f, 0.96f)
                        val tintArgb = tint.toArgb()
                        val tR = android.graphics.Color.red(tintArgb)
                        val tG = android.graphics.Color.green(tintArgb)
                        val tB = android.graphics.Color.blue(tintArgb)
                        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = effRimPx
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            this.pathEffect = cornerEffect
                            if (edgeSmooth > 0.15f) {
                                maskFilter = BlurMaskFilter((edgeSmooth * 1.4f * density * scaleMultiplier).coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL)
                            }
                            shader = LinearGradient(
                                0f, padPx, size.width, padPx + geom.contentHeightPx,
                                intArrayOf(
                                    android.graphics.Color.argb((rimAlpha * 255).toInt(), 255, 255, 255),
                                    android.graphics.Color.argb((rimAlpha * 0.28f * 255).toInt(), tR, tG, tB),
                                    android.graphics.Color.argb((rimAlpha * 0.90f * 255).toInt(), 255, 255, 255)
                                ),
                                floatArrayOf(0f, 0.5f, 1f),
                                Shader.TileMode.CLAMP
                            )
                        }
                        nc.drawPath(geom.path, rimPaint)
                    }
                }
            }
        }
    }
}
