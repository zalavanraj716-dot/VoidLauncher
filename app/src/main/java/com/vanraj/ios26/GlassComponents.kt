package com.vanraj.ios26
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.blur
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.composed
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

val LocalWaterdropIntensity = compositionLocalOf { 0.88f }
val LocalWaterdropRefraction = compositionLocalOf { 0.85f }
val LocalWaterdropStrength = compositionLocalOf { 1.35f }
val LocalWidgetBlurDp = compositionLocalOf { 36f }

@Immutable
data class LockCustomState(
    val clockSizeSp: Float = 122f,
    val clockScaleX: Float = 1.0f,
    val clockScaleY: Float = 1.48f,
    val clockTopOffsetDp: Int = 28,
    val clockThickness: Float = 0.42f,
    val clockGlassStyle: String = "waterdrop_frosted",
    val clockFontIndex: Int = 0,
    val clockColorArgb: Long = 0xFFFFFFFFL,
    val clockOpacity: Float = 0.42f,
    val clockGlassMode: Boolean = true,
    val clockBorderWidth: Float = 1.35f,
    val clockBorderGlow: Float = 0.48f,
    val depthEffectEnabled: Boolean = true,
    val depthSensitivity: Float = 0.55f,
    val depthHeightFraction: Float = 0.42f,
    val depthEdgeSoftness: Float = 0.35f,
    val glassAlpha: Float = 0.20f,
    val blurRadius: Float = 28f,
    val borderAlpha: Float = 0.58f,
    val leftAction: String = "torch",
    val rightAction: String = "camera",
    val showWidgets: Boolean = true,
    val wallpaperDimAlpha: Float = 0f,
    val backdropBlurDp: Float = 28f,
    val todayBgBlurDp: Float = 24f,
    val ccWallpaperBlurDp: Float = 32f,
    val ccIconBlurDp: Float = 24f,
    val ccTileBlurDp: Float = 36f,
    val widgetBlurDp: Float = 38f,
    val lockBlurDp: Float = 0f,
    val waterdropIntensity: Float = 0.88f,
    val waterdropRefraction: Float = 0.85f,
    val waterdropStrength: Float = 1.35f,
    val iconSizeDp: Float = 58f,
    val appLibraryIconSizeDp: Float = 50f,
    val showAppLabels: Boolean = true,
    val animationSpeed: Float = 1.0f,
    val widgetTintArgb: Long = 0L,
    val wallpaperVersion: Int = 0,
    val lockWallpaperVersion: Int = 0,
    val homeWallpaperVersion: Int = 0,
    val useIphoneIcons: Boolean = true,
    val enableRealLockScreen: Boolean = true,
    val passcodeEnabled: Boolean = false,
    val passcodePin: String = "123456",
    val clockBehindBlurDp: Float = 18f,
    val appOrderCsv: String = "",
    val folderIconSizeDp: Float = 56f,
    val foldersData: String = "",
    val liquidDistortionStrength: Float = 34f,
    val liquidNoiseFreq: Float = 0.008f,
    val liquidInnerGlow: Float = 0.65f,
    val swipeSensitivity: Float = 1.45f,
    val hideLockNotifContent: Boolean = true,
    val globalCcOverlayEnabled: Boolean = true,
    val showLockNotifWidget: Boolean = true,
    val homeGridCols: Int = 4,
    val homeGridRows: Int = 5,
    val wallpaperBrightness: Float = 1.14f,
    val iconBrightness: Float = 1.14f,
    val clockLiquidAmount: Float = 0.78f,
    val clockFrostedAmount: Float = 0.30f,
    val clockDropDepth: Float = 0.78f,
    val clockEdgeSmooth: Float = 0.55f
)

object LauncherPrefs {
    private const val PREF_NAME = "ios26_launcher_prefs"

    fun load(context: Context): LockCustomState {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return LockCustomState(
            clockSizeSp = p.getFloat("clockSizeSp", 122f),
            clockScaleX = p.getFloat("clockScaleX", 1.0f),
            clockScaleY = p.getFloat("clockScaleY", 1.48f),
            clockTopOffsetDp = p.getInt("clockTopOffsetDp", 28),
            clockThickness = p.getFloat("clockThickness", 0.42f),
            clockGlassStyle = p.getString("clockGlassStyle", "waterdrop_frosted") ?: "waterdrop_frosted",
            clockFontIndex = p.getInt("clockFontIndex", 0),
            clockColorArgb = p.getLong("clockColorArgb", 0xFFFFFFFFL),
            clockOpacity = p.getFloat("clockOpacity", 0.42f),
            clockGlassMode = p.getBoolean("clockGlassMode", true),
            clockBorderWidth = p.getFloat("clockBorderWidth", 1.35f),
            clockBorderGlow = p.getFloat("clockBorderGlow", 0.48f),
            depthEffectEnabled = p.getBoolean("depthEffectEnabled", true),
            depthSensitivity = p.getFloat("depthSensitivity", 0.55f),
            depthHeightFraction = p.getFloat("depthHeightFraction", 0.42f),
            depthEdgeSoftness = p.getFloat("depthEdgeSoftness", 0.35f),
            glassAlpha = p.getFloat("glassAlpha", 0.20f),
            blurRadius = p.getFloat("blurRadius", 28f),
            borderAlpha = p.getFloat("borderAlpha", 0.58f),
            leftAction = p.getString("leftAction", "torch") ?: "torch",
            rightAction = p.getString("rightAction", "camera") ?: "camera",
            showWidgets = p.getBoolean("showWidgets", true),
            wallpaperDimAlpha = if (p.getBoolean("iosBrightResetV1", false)) p.getFloat("wallpaperDimAlpha", 0f) else 0f,
            backdropBlurDp = p.getFloat("backdropBlurDp", 28f),
            todayBgBlurDp = p.getFloat("todayBgBlurDp", 24f),
            ccWallpaperBlurDp = p.getFloat("ccWallpaperBlurDp", 32f),
            ccIconBlurDp = p.getFloat("ccIconBlurDp", 24f),
            ccTileBlurDp = p.getFloat("ccTileBlurDp", 36f),
            widgetBlurDp = p.getFloat("widgetBlurDp", 38f),
            lockBlurDp = p.getFloat("lockBlurDp", 0f),
            waterdropIntensity = p.getFloat("waterdropIntensity", 0.88f),
            waterdropRefraction = p.getFloat("waterdropRefraction", 0.85f),
            waterdropStrength = p.getFloat("waterdropStrength", 1.35f),
            iconSizeDp = p.getFloat("iconSizeDp", 58f),
            appLibraryIconSizeDp = p.getFloat("appLibraryIconSizeDp", 50f),
            showAppLabels = p.getBoolean("showAppLabels", true),
            animationSpeed = p.getFloat("animationSpeed", 1.0f),
            widgetTintArgb = p.getLong("widgetTintArgb", 0L),
            wallpaperVersion = p.getInt("wallpaperVersion", 0),
            lockWallpaperVersion = p.getInt("lockWallpaperVersion", 0),
            homeWallpaperVersion = p.getInt("homeWallpaperVersion", 0),
            useIphoneIcons = p.getBoolean("useIphoneIcons", true),
            enableRealLockScreen = p.getBoolean("enableRealLockScreen", true),
            passcodeEnabled = p.getBoolean("passcodeEnabled", false),
            passcodePin = (p.getString("passcodePin", "123456") ?: "123456").filter { it.isDigit() }.let { if (it.length == 6) it else "123456" },
            clockBehindBlurDp = p.getFloat("clockBehindBlurDp", 18f),
            appOrderCsv = p.getString("appOrderCsv", "") ?: "",
            folderIconSizeDp = p.getFloat("folderIconSizeDp", 56f),
            foldersData = p.getString("foldersData", "") ?: "",
            liquidDistortionStrength = p.getFloat("liquidDistortionStrength", 34f),
            liquidNoiseFreq = p.getFloat("liquidNoiseFreq", 0.008f),
            liquidInnerGlow = p.getFloat("liquidInnerGlow", 0.65f),
            swipeSensitivity = p.getFloat("swipeSensitivity", 1.45f),
            hideLockNotifContent = p.getBoolean("hideLockNotifContent", true),
            globalCcOverlayEnabled = p.getBoolean("globalCcOverlayEnabled", true),
            showLockNotifWidget = p.getBoolean("showLockNotifWidget", true),
            homeGridCols = p.getInt("homeGridCols", 4).coerceIn(3, 6),
            homeGridRows = p.getInt("homeGridRows", 5).coerceIn(4, 8),
            wallpaperBrightness = p.getFloat("wallpaperBrightness", 1.14f).coerceIn(0.80f, 1.40f),
            iconBrightness = p.getFloat("iconBrightness", 1.14f).coerceIn(0.85f, 1.40f),
            clockLiquidAmount = p.getFloat("clockLiquidAmount", 0.78f).coerceIn(0f, 1f),
            clockFrostedAmount = p.getFloat("clockFrostedAmount", 0.30f).coerceIn(0f, 1f),
            clockDropDepth = p.getFloat("clockDropDepth", 0.78f).coerceIn(0f, 1f),
            clockEdgeSmooth = p.getFloat("clockEdgeSmooth", 0.55f).coerceIn(0f, 1f)
        )
    }

    fun save(context: Context, s: LockCustomState) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putFloat("clockSizeSp", s.clockSizeSp)
            .putFloat("clockScaleX", s.clockScaleX)
            .putFloat("clockScaleY", s.clockScaleY)
            .putInt("clockTopOffsetDp", s.clockTopOffsetDp)
            .putFloat("clockThickness", s.clockThickness)
            .putString("clockGlassStyle", s.clockGlassStyle)
            .putInt("clockFontIndex", s.clockFontIndex)
            .putLong("clockColorArgb", s.clockColorArgb)
            .putFloat("clockOpacity", s.clockOpacity)
            .putBoolean("clockGlassMode", s.clockGlassMode)
            .putFloat("clockBorderWidth", s.clockBorderWidth)
            .putFloat("clockBorderGlow", s.clockBorderGlow)
            .putBoolean("depthEffectEnabled", s.depthEffectEnabled)
            .putFloat("depthSensitivity", s.depthSensitivity)
            .putFloat("depthHeightFraction", s.depthHeightFraction)
            .putFloat("depthEdgeSoftness", s.depthEdgeSoftness)
            .putFloat("glassAlpha", s.glassAlpha)
            .putFloat("blurRadius", s.blurRadius)
            .putFloat("borderAlpha", s.borderAlpha)
            .putString("leftAction", s.leftAction)
            .putString("rightAction", s.rightAction)
            .putBoolean("showWidgets", s.showWidgets)
            .putFloat("wallpaperDimAlpha", s.wallpaperDimAlpha)
            .putFloat("backdropBlurDp", s.backdropBlurDp)
            .putFloat("todayBgBlurDp", s.todayBgBlurDp)
            .putFloat("ccWallpaperBlurDp", s.ccWallpaperBlurDp)
            .putFloat("ccIconBlurDp", s.ccIconBlurDp)
            .putFloat("ccTileBlurDp", s.ccTileBlurDp)
            .putFloat("widgetBlurDp", s.widgetBlurDp)
            .putFloat("lockBlurDp", s.lockBlurDp)
            .putFloat("waterdropIntensity", s.waterdropIntensity)
            .putFloat("waterdropRefraction", s.waterdropRefraction)
            .putFloat("waterdropStrength", s.waterdropStrength)
            .putFloat("iconSizeDp", s.iconSizeDp)
            .putFloat("appLibraryIconSizeDp", s.appLibraryIconSizeDp)
            .putBoolean("showAppLabels", s.showAppLabels)
            .putFloat("animationSpeed", s.animationSpeed)
            .putLong("widgetTintArgb", s.widgetTintArgb)
            .putInt("wallpaperVersion", s.wallpaperVersion)
            .putInt("lockWallpaperVersion", s.lockWallpaperVersion)
            .putInt("homeWallpaperVersion", s.homeWallpaperVersion)
            .putBoolean("useIphoneIcons", s.useIphoneIcons)
            .putBoolean("enableRealLockScreen", s.enableRealLockScreen)
            .putBoolean("passcodeEnabled", s.passcodeEnabled)
            .putString("passcodePin", s.passcodePin)
            .putFloat("clockBehindBlurDp", s.clockBehindBlurDp)
            .putString("appOrderCsv", s.appOrderCsv)
            .putFloat("folderIconSizeDp", s.folderIconSizeDp)
            .putString("foldersData", s.foldersData)
            .putFloat("liquidDistortionStrength", s.liquidDistortionStrength)
            .putFloat("liquidNoiseFreq", s.liquidNoiseFreq)
            .putFloat("liquidInnerGlow", s.liquidInnerGlow)
            .putFloat("swipeSensitivity", s.swipeSensitivity)
            .putBoolean("hideLockNotifContent", s.hideLockNotifContent)
            .putBoolean("globalCcOverlayEnabled", s.globalCcOverlayEnabled)
            .putBoolean("showLockNotifWidget", s.showLockNotifWidget)
            .putInt("homeGridCols", s.homeGridCols.coerceIn(3, 6))
            .putInt("homeGridRows", s.homeGridRows.coerceIn(4, 8))
            .putFloat("wallpaperBrightness", s.wallpaperBrightness.coerceIn(0.80f, 1.40f))
            .putFloat("iconBrightness", s.iconBrightness.coerceIn(0.85f, 1.40f))
            .putFloat("clockLiquidAmount", s.clockLiquidAmount.coerceIn(0f, 1f))
            .putFloat("clockFrostedAmount", s.clockFrostedAmount.coerceIn(0f, 1f))
            .putFloat("clockDropDepth", s.clockDropDepth.coerceIn(0f, 1f))
            .putFloat("clockEdgeSmooth", s.clockEdgeSmooth.coerceIn(0f, 1f))
            .putBoolean("iosBrightResetV1", true)
            .apply()
    }
}

fun rubberBandOffset(drag: Float, limit: Float = 110f): Float {
    if (drag == 0f || limit <= 0f) return 0f
    return sign(drag) * limit * (1f - exp(-abs(drag) / limit))
}

private fun DrawScope.drawCroppedBackdrop(
    bmp: ImageBitmap,
    posX: Float,
    posY: Float,
    rootW: Float,
    rootH: Float,
    dstOffset: IntOffset,
    dstW: Int,
    dstH: Int,
    expandFraction: Float = 0f,
    shiftPxX: Float = 0f,
    shiftPxY: Float = 0f
) {
    val bmpW = bmp.width.toFloat()
    val bmpH = bmp.height.toFloat()
    if (bmpW <= 1f || bmpH <= 1f || dstW < 1 || dstH < 1 || rootW <= 1f || rootH <= 1f) return
    val scale = maxOf(rootW / bmpW, rootH / bmpH)
    val offX = (rootW - bmpW * scale) / 2f
    val offY = (rootH - bmpH * scale) / 2f
    val exX = dstW * expandFraction
    val exY = dstH * expandFraction
    val left = posX + dstOffset.x - exX + shiftPxX
    val top = posY + dstOffset.y - exY + shiftPxY
    val right = posX + dstOffset.x + dstW + exX + shiftPxX
    val bottom = posY + dstOffset.y + dstH + exY + shiftPxY
    val sx = ((left - offX) / scale).toInt().coerceIn(0, bmp.width - 1)
    val sy = ((top - offY) / scale).toInt().coerceIn(0, bmp.height - 1)
    val ex = ((right - offX) / scale).toInt().coerceIn(sx + 1, bmp.width)
    val ey = ((bottom - offY) / scale).toInt().coerceIn(sy + 1, bmp.height)
    drawImage(
        image = bmp,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize((ex - sx).coerceAtLeast(1), (ey - sy).coerceAtLeast(1)),
        dstOffset = dstOffset,
        dstSize = IntSize(dstW, dstH)
    )
}

@Composable
fun Modifier.realWaterdropBackdrop(
    blurredBitmap: ImageBitmap?,
    sharpBitmap: ImageBitmap?,
    rootWidthPx: Float,
    rootHeightPx: Float,
    cornerRadius: Dp,
    refraction: Float,
    strength: Float
): Modifier {
    val hasAny = blurredBitmap != null || sharpBitmap != null
    if (!hasAny || rootWidthPx <= 1f || rootHeightPx <= 1f) return this.clip(RoundedCornerShape(cornerRadius))
    var posX by remember { mutableFloatStateOf(0f) }
    var posY by remember { mutableFloatStateOf(0f) }
    return this
        .clip(RoundedCornerShape(cornerRadius))
        .onGloballyPositioned { coords ->
            val p = coords.positionInRoot()
            posX = p.x; posY = p.y
        }
        .drawBehind {
            val wInt = size.width.toInt().coerceAtLeast(1)
            val hInt = size.height.toInt().coerceAtLeast(1)
            val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
            val rf = refraction.coerceIn(0f, 1f)
            val st = strength.coerceIn(0.4f, 2.2f)
            val lensBmp = sharpBitmap ?: blurredBitmap!!
            val centerBmp = blurredBitmap ?: sharpBitmap!!

            // 1. Curved Waterdrop Outer Rim Refraction (bends & pulls wallpaper inward around edges!)
            val bevelPx = (9.5f * rf * st.coerceAtMost(1.6f)).dp.toPx().coerceAtMost(size.minDimension * 0.22f)
            if (bevelPx > 1.5f) {
                drawCroppedBackdrop(
                    bmp = lensBmp,
                    posX = posX, posY = posY, rootW = rootWidthPx, rootH = rootHeightPx,
                    dstOffset = IntOffset.Zero, dstW = wInt, dstH = hInt,
                    expandFraction = (0.14f * rf * st).coerceIn(0.03f, 0.28f),
                    shiftPxX = -bevelPx * 0.45f,
                    shiftPxY = -bevelPx * 0.55f
                )
                // Inner transition refraction band
                val midPx = bevelPx * 0.52f
                val midPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = midPx, top = midPx,
                            right = (size.width - midPx).coerceAtLeast(midPx + 1f),
                            bottom = (size.height - midPx).coerceAtLeast(midPx + 1f),
                            cornerRadius = CornerRadius((radiusPx - midPx).coerceAtLeast(0f))
                        )
                    )
                }
                clipPath(midPath) {
                    drawCroppedBackdrop(
                        bmp = centerBmp,
                        posX = posX, posY = posY, rootW = rootWidthPx, rootH = rootHeightPx,
                        dstOffset = IntOffset.Zero, dstW = wInt, dstH = hInt,
                        expandFraction = (0.05f * rf).coerceIn(0f, 0.10f)
                    )
                }
                // Frosted blurred center interior
                val innerPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = bevelPx, top = bevelPx,
                            right = (size.width - bevelPx).coerceAtLeast(bevelPx + 1f),
                            bottom = (size.height - bevelPx).coerceAtLeast(bevelPx + 1f),
                            cornerRadius = CornerRadius((radiusPx - bevelPx).coerceAtLeast(0f))
                        )
                    )
                }
                clipPath(innerPath) {
                    drawCroppedBackdrop(
                        bmp = centerBmp,
                        posX = posX, posY = posY, rootW = rootWidthPx, rootH = rootHeightPx,
                        dstOffset = IntOffset.Zero, dstW = wInt, dstH = hInt,
                        expandFraction = 0f
                    )
                }
            } else {
                drawCroppedBackdrop(
                    bmp = centerBmp,
                    posX = posX, posY = posY, rootW = rootWidthPx, rootH = rootHeightPx,
                    dstOffset = IntOffset.Zero, dstW = wInt, dstH = hInt
                )
            }
        }
}




@Composable
fun rememberIosClockFont(): FontFamily {
    val context = LocalContext.current
    return remember(context) {
        runCatching { FontFamily(Typeface.createFromAsset(context.assets, "fonts/Number.otf")) }
            .getOrDefault(FontFamily.Default)
    }
}

@Composable
fun rememberIosClockFontForThickness(thickness: Float): FontFamily {
    val context = LocalContext.current
    val file = when {
        thickness < 0.20f -> "fonts/TextUltralight.otf"
        thickness < 0.40f -> "fonts/TextLight.otf"
        thickness < 0.58f -> "fonts/TextMedium.otf"
        thickness < 0.76f -> "fonts/TextSemiBold.ttf"
        else -> "fonts/Number.otf"
    }
    return remember(context, file) {
        runCatching { FontFamily(Typeface.createFromAsset(context.assets, file)) }
            .getOrDefault(FontFamily.Default)
    }
}

@Composable
fun rememberIosClockFontByStyle(fontIndex: Int, thickness: Float): FontFamily {
    val context = LocalContext.current
    val assetFile = when (fontIndex) {
        0 -> when {
            thickness < 0.22f -> "fonts/TextUltralight.otf"
            thickness < 0.45f -> "fonts/TextLight.otf"
            thickness < 0.68f -> "fonts/TextMedium.otf"
            thickness < 0.85f -> "fonts/TextSemiBold.ttf"
            else -> "fonts/Number.otf"
        }
        1 -> "fonts/NumberCorner.otf"
        2 -> if (thickness < 0.50f) "fonts/TextLight.otf" else "fonts/TextSemiBold.ttf"
        else -> null
    }
    if (assetFile == null) return FontFamily.Serif
    return remember(context, assetFile) {
        runCatching { FontFamily(Typeface.createFromAsset(context.assets, assetFile)) }
            .getOrDefault(FontFamily.Default)
    }
}

@Composable
fun rememberIosNumberCornerFont(): FontFamily {
    val context = LocalContext.current
    return remember(context) {
        runCatching { FontFamily(Typeface.createFromAsset(context.assets, "fonts/NumberCorner.otf")) }
            .getOrDefault(FontFamily.Default)
    }
}

@Composable
fun rememberIosTextFont(semiBold: Boolean = false): FontFamily {
    val context = LocalContext.current
    val file = if (semiBold) "fonts/TextSemiBold.ttf" else "fonts/TextMedium.otf"
    return remember(context, file) {
        runCatching { FontFamily(Typeface.createFromAsset(context.assets, file)) }
            .getOrDefault(FontFamily.Default)
    }
}

fun readBatteryLevel(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val lvl = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    return if (lvl in 0..100) lvl else 88
}

fun toggleTorchSafe(context: Context, enable: Boolean): Boolean = runCatching {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val id = cm.cameraIdList.firstOrNull {
        val c = cm.getCameraCharacteristics(it)
        c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    } ?: return false
    cm.setTorchMode(id, enable)
    true
}.getOrDefault(false)

fun setTorchStrengthSafe(context: Context, level: Int): Boolean = runCatching {
    if (level <= 0) return toggleTorchSafe(context, false)
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val id = cm.cameraIdList.firstOrNull {
        val c = cm.getCameraCharacteristics(it)
        c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    } ?: return false
    val method = runCatching {
        cm.javaClass.getMethod("turnOnTorchWithStrengthLevel", String::class.java, Int::class.javaPrimitiveType)
    }.getOrNull()
    if (method != null) {
        runCatching { method.invoke(cm, id, level.coerceIn(1, 5)); true }.getOrElse { cm.setTorchMode(id, true); true }
    } else {
        cm.setTorchMode(id, true)
        true
    }
}.getOrDefault(false)

object SystemBrightnessHelper {
    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)
    fun openWriteSettingsPage(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    fun getCurrentBrightness(context: Context): Float = runCatching {
        (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(0.05f, 1f)
    }.getOrDefault(0.5f)
    fun setBrightness(context: Context, fraction: Float) {
        val clamped = fraction.coerceIn(0.02f, 1f)
        (context as? Activity)?.window?.let { win ->
            val lp = win.attributes; lp.screenBrightness = clamped; win.attributes = lp
        }
        if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (clamped * 255f).roundToInt().coerceIn(5, 255))
            }
        }
    }
}

object SystemVolumeHelper {
    fun getCurrentVolume(context: Context): Float {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }
    fun setVolume(context: Context, fraction: Float) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max), 0)
    }
}

object SystemMediaHelper {
    fun isMusicActive(context: Context): Boolean = runCatching {
        (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive
    }.getOrDefault(false)
    fun sendMediaKey(context: Context, keyCode: Int) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }
    fun openMusicApp(context: Context) {
        runCatching {
            context.startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    glassAlpha: Float = 0.20f,
    blurRadius: Float = 28f,
    borderAlpha: Float = 0.58f,
    activeWhite: Boolean = false,
    tintColor: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val waterdrop = LocalWaterdropIntensity.current
    val refraction = LocalWaterdropRefraction.current
    val strength = LocalWaterdropStrength.current
    val widgetBlur = LocalWidgetBlurDp.current.coerceIn(0f, 80f)
    val backdrop = LocalBackdropBlur.current
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(modifier = modifier.clip(shape).then(clickMod)) {
        if (activeWhite) {
            Box(
                modifier = Modifier.matchParentSize().background(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.96f), Color(0xFFEAF2FA).copy(alpha = 0.90f)))
                )
            )
        } else {
            val blurBmp = if (widgetBlur > 0.5f) backdrop.widgetBlurred else null
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .waterdropGlass(cornerRadius, glassAlpha, borderAlpha, waterdrop, tintColor, refraction, strength, blurBmp)
            )
        }
        content()
    }
}






fun Modifier.conditionalBlur(radiusDp: Float): Modifier =
    if (radiusDp > 0.5f) this.blur(radiusDp.dp) else this

@Composable
fun Modifier.waterdropGlass(
    cornerRadius: Dp,
    fillAlpha: Float,
    borderAlpha: Float,
    waterdropIntensity: Float,
    tintColor: Color = Color.Transparent,
    refraction: Float = LocalWaterdropRefraction.current,
    strength: Float = LocalWaterdropStrength.current,
    backdropBitmap: ImageBitmap? = null
): Modifier {
    val bd = LocalBackdropBlur.current
    val withBackdrop = if (backdropBitmap != null || bd.wallpaper != null) {
        this.realWaterdropBackdrop(backdropBitmap, bd.wallpaper, bd.rootWidthPx, bd.rootHeightPx, cornerRadius, refraction, strength)
    } else {
        this.clip(RoundedCornerShape(cornerRadius))
    }

    return withBackdrop.drawWithCache {
        val w = waterdropIntensity.coerceIn(0f, 1f)
        val rf = refraction.coerceIn(0f, 1f)
        val st = strength.coerceIn(0.4f, 2.2f)
        val power = (w * st).coerceIn(0f, 2.2f)
        val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
        val cr = CornerRadius(radiusPx, radiusPx)

        val baseGradient = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = (fillAlpha + 0.14f * power).coerceIn(0f, 0.56f)),
                Color.White.copy(alpha = (fillAlpha * 0.30f).coerceIn(0.02f, 0.26f)),
                Color(0xFFFFF8EE).copy(alpha = (fillAlpha + 0.11f * power).coerceIn(0f, 0.48f))
            ),
            Offset.Zero, Offset(size.width, size.height)
        )
        val topMeniscus = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.48f * power * (0.45f + 0.55f * rf)).coerceIn(0f, 0.88f)),
                Color.White.copy(alpha = (0.14f * power).coerceIn(0f, 0.32f)),
                Color.Transparent
            ),
            startY = 0f, endY = size.height * 0.28f
        )
        val cornerDroplet = Brush.radialGradient(
            listOf(
                Color.White.copy(alpha = (0.48f * power * rf).coerceIn(0f, 0.88f)),
                Color(0xFFFFE5BE).copy(alpha = (0.22f * power * rf).coerceIn(0f, 0.48f)),
                Color.Transparent
            ),
            center = Offset(size.width * 0.85f, size.height * 0.14f),
            radius = (size.minDimension * 0.48f).coerceAtLeast(1f)
        )
        val topLeftSheen = Brush.radialGradient(
            listOf(
                Color.White.copy(alpha = (0.44f * power).coerceIn(0f, 0.84f)),
                Color(0xFFD9F6FF).copy(alpha = (0.16f * power).coerceIn(0f, 0.38f)),
                Color.Transparent
            ),
            center = Offset(size.width * 0.20f, size.height * 0.13f),
            radius = (size.minDimension * 0.72f).coerceAtLeast(1f)
        )
        val bottomCaustic = Brush.radialGradient(
            listOf(
                Color(0xFFCFF4FF).copy(alpha = (0.36f * power * rf).coerceIn(0f, 0.76f)),
                Color.White.copy(alpha = (0.16f * power).coerceIn(0f, 0.38f)),
                Color.Transparent
            ),
            center = Offset(size.width * 0.74f, size.height * 0.90f),
            radius = (size.minDimension * 0.68f).coerceAtLeast(1f)
        )
        val innerDepth = Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = (0.04f * rf * st).coerceIn(0f, 0.10f)),
                Color.Transparent,
                Color.Black.copy(alpha = (0.07f * power).coerceIn(0f, 0.14f))
            ),
            startY = 0f, endY = size.height
        )
        val outerRim = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = (borderAlpha + 0.36f * power).coerceIn(0f, 1f)),
                Color(0xFFCCF2FF).copy(alpha = (borderAlpha * 0.30f + 0.08f * st).coerceIn(0.06f, 0.55f)),
                Color.White.copy(alpha = (borderAlpha * 0.90f + 0.18f * power).coerceIn(0f, 0.98f))
            ),
            Offset.Zero, Offset(size.width, size.height)
        )
        val liquidLensRing = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = (0.62f * power * rf).coerceIn(0f, 0.96f)),
                Color.Transparent,
                Color(0xFFFFF1D6).copy(alpha = (0.40f * power * rf).coerceIn(0f, 0.80f)),
                Color(0xFFBDF0FF).copy(alpha = (0.42f * power * rf).coerceIn(0f, 0.84f))
            ),
            Offset.Zero, Offset(size.width, size.height)
        )

        val outerStrokePx = (1.15f + 0.95f * power).coerceAtMost(3.4f).dp.toPx()
        val lensStrokePx = (2.4f * power * rf).coerceAtMost(5.8f).dp.toPx()
        val insetPx = outerStrokePx + lensStrokePx * 0.55f
        val specularStrokePx = (1.6f * power).coerceAtMost(3.8f).dp.toPx()

        onDrawBehind {
            if (tintColor != Color.Transparent) drawRoundRect(color = tintColor, cornerRadius = cr)
            drawRoundRect(brush = baseGradient, cornerRadius = cr)
            if (w > 0.01f) {
                drawRoundRect(brush = innerDepth, cornerRadius = cr)
                drawRoundRect(brush = topMeniscus, cornerRadius = cr)
                drawRoundRect(brush = topLeftSheen, cornerRadius = cr)
                if (rf > 0.05f) drawRoundRect(brush = cornerDroplet, cornerRadius = cr)
                drawRoundRect(brush = bottomCaustic, cornerRadius = cr)
                if (lensStrokePx > 0.5f && size.width > insetPx * 2f && size.height > insetPx * 2f) {
                    val innerR = (radiusPx - insetPx).coerceAtLeast(0f)
                    drawRoundRect(
                        brush = liquidLensRing,
                        topLeft = Offset(insetPx, insetPx),
                        size = Size(size.width - insetPx * 2f, size.height - insetPx * 2f),
                        cornerRadius = CornerRadius(innerR, innerR),
                        style = Stroke(width = lensStrokePx)
                    )
                }
                if (st > 0.85f && size.width > radiusPx * 2.4f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = (0.50f * power).coerceIn(0f, 0.94f)), Color.Transparent)
                        ),
                        start = Offset(radiusPx * 0.7f, outerStrokePx * 1.15f),
                        end = Offset(size.width - radiusPx * 0.7f, outerStrokePx * 1.15f),
                        strokeWidth = specularStrokePx,
                        cap = StrokeCap.Round
                    )
                }
            }
            drawRoundRect(brush = outerRim, cornerRadius = cr, style = Stroke(width = outerStrokePx))
        }
    }
}

fun Modifier.liquidTouchRubberBand(intensity: Float = 1f): Modifier = composed {
    val scope = rememberCoroutineScope()
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    val shiftXAnim = remember { Animatable(0f) }
    val shiftYAnim = remember { Animatable(0f) }
    val k = intensity.coerceIn(0.5f, 1.5f)

    this
        .graphicsLayer {
            val sx = scaleXAnim.value
            val sy = scaleYAnim.value
            if (sx != 1f || sy != 1f || shiftXAnim.value != 0f || shiftYAnim.value != 0f) {
                scaleX = sx
                scaleY = sy
                translationX = shiftXAnim.value
                translationY = shiftYAnim.value
            }
        }
        .pointerInput(k) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startPos = down.position
                val jx = scope.launch { scaleXAnim.animateTo(1f + 0.065f * k, spring(0.42f, Spring.StiffnessMedium)) }
                val jy = scope.launch { scaleYAnim.animateTo(1f - 0.070f * k, spring(0.42f, Spring.StiffnessMedium)) }
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = event.changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) break
                    val dx = (ch.position.x - startPos.x).coerceIn(-48f, 48f)
                    val dy = (ch.position.y - startPos.y).coerceIn(-48f, 48f)
                    if (kotlin.math.abs(dy) > 36f) {
                        jx.cancel(); jy.cancel()
                        break
                    }
                    scope.launch { shiftXAnim.snapTo(dx * 0.16f * k) }
                    scope.launch { shiftYAnim.snapTo(dy * 0.14f * k) }
                }
                scope.launch { scaleXAnim.animateTo(1f, spring(0.36f, Spring.StiffnessMediumLow)) }
                scope.launch { scaleYAnim.animateTo(1f, spring(0.36f, Spring.StiffnessMediumLow)) }
                scope.launch { shiftXAnim.animateTo(0f, spring(0.38f, Spring.StiffnessMediumLow)) }
                scope.launch { shiftYAnim.animateTo(0f, spring(0.38f, Spring.StiffnessMediumLow)) }
            }
        }
}

val LocalWallpaperBrightness = compositionLocalOf { 1.14f }
val LocalIconBrightness = compositionLocalOf { 1.14f }

@Composable
fun rememberVividBrightnessFilter(brightness: Float, saturation: Float = 1.12f): ColorFilter? {
    return remember(brightness, saturation) {
        val b = brightness.coerceIn(0.75f, 1.45f)
        val s = saturation.coerceIn(0.80f, 1.40f)
        if (kotlin.math.abs(b - 1f) < 0.01f && kotlin.math.abs(s - 1f) < 0.01f) null
        else {
            val cm = ColorMatrix().apply { setToSaturation(s) }
            val lift = ((b - 1f) * 28f).coerceIn(-40f, 48f)
            val scale = (1f + (b - 1f) * 0.50f).coerceIn(0.75f, 1.35f)
            val v = cm.values
            v[0] *= scale; v[1] *= scale; v[2] *= scale; v[4] += lift
            v[5] *= scale; v[6] *= scale; v[7] *= scale; v[9] += lift
            v[10] *= scale; v[11] *= scale; v[12] *= scale; v[14] += lift
            ColorFilter.colorMatrix(cm)
        }
    }
}

@Composable
fun rememberIphoneIconVividFilter(brightness: Float): ColorFilter {
    return remember(brightness) {
        val b = brightness.coerceIn(0.85f, 1.45f)
        // WhatsApp-style OLED pop: high chroma + crisp pure iPhone white without milky grey washout
        val sat = (1.16f + (b - 0.85f) * 0.42f).coerceIn(1.12f, 1.42f)
        val scale = (1.02f + (b - 1.0f) * 0.72f).coerceIn(0.88f, 1.32f)
        val lift = ((b - 1.0f) * 6f).coerceIn(-12f, 12f)
        val cm = ColorMatrix().apply { setToSaturation(sat) }
        val v = cm.values
        v[0] *= scale; v[1] *= scale; v[2] *= scale; v[4] += lift
        v[5] *= scale; v[6] *= scale; v[7] *= scale; v[9] += lift
        v[10] *= scale; v[11] *= scale; v[12] *= scale; v[14] += lift
        ColorFilter.colorMatrix(cm)
    }
}
