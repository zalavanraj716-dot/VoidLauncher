package com.vanraj.ios26

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class WallpaperTarget { LOCK, HOME, BOTH }

data class BackdropBlurData(
    val wallpaper: ImageBitmap? = null,
    val lockWallpaper: ImageBitmap? = null,
    val widgetBlurred: ImageBitmap? = null,
    val ccTileBlurred: ImageBitmap? = null,
    val lockBlurred: ImageBitmap? = null,
    val rootWidthPx: Float = 1f,
    val rootHeightPx: Float = 1f
)

val LocalBackdropBlur = compositionLocalOf { BackdropBlurData() }

object WallpaperStore {
    private const val LEGACY_WALLPAPER_FILE = "ios26_wallpaper.jpg"
    private const val LOCK_WALLPAPER_FILE = "ios26_lock_wallpaper.jpg"
    private const val HOME_WALLPAPER_FILE = "ios26_home_wallpaper.jpg"
    private const val CUTOUT_FILE = "ios26_depth_cutout.png"

    fun decodePreviewBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } ?: return null
        val maxSide = 1920
        if (max(raw.width, raw.height) > maxSide) {
            val ratio = maxSide.toFloat() / max(raw.width, raw.height).toFloat()
            val scaled = Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).roundToInt().coerceAtLeast(1),
                (raw.height * ratio).roundToInt().coerceAtLeast(1),
                true
            )
            raw.recycle()
            scaled
        } else raw
    }.getOrNull()

    fun saveCroppedWallpaper(context: Context, cropped: Bitmap, target: WallpaperTarget): Boolean = runCatching {
        fun writeFile(name: String) {
            FileOutputStream(File(context.filesDir, name)).use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 94, out)
            }
        }
        when (target) {
            WallpaperTarget.LOCK -> {
                writeFile(LOCK_WALLPAPER_FILE)
                clearCustomDepthCutout(context)
            }
            WallpaperTarget.HOME -> {
                writeFile(HOME_WALLPAPER_FILE)
            }
            WallpaperTarget.BOTH -> {
                writeFile(LOCK_WALLPAPER_FILE)
                writeFile(HOME_WALLPAPER_FILE)
                clearCustomDepthCutout(context)
            }
        }
        true
    }.getOrDefault(false)

    fun savePickedWallpaper(context: Context, uri: Uri): Boolean {
        val bmp = decodePreviewBitmap(context, uri) ?: return false
        val ok = saveCroppedWallpaper(context, bmp, WallpaperTarget.BOTH)
        bmp.recycle()
        return ok
    }

    fun saveCustomDepthCutout(context: Context, uri: Uri): Boolean = runCatching {
        val raw = decodePreviewBitmap(context, uri) ?: return false
        FileOutputStream(File(context.filesDir, CUTOUT_FILE)).use { out ->
            raw.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        raw.recycle()
        true
    }.getOrDefault(false)

    fun clearCustomDepthCutout(context: Context) {
        runCatching { File(context.filesDir, CUTOUT_FILE).delete() }
    }

    fun hasSavedLockWallpaper(context: Context): Boolean =
        File(context.filesDir, LOCK_WALLPAPER_FILE).exists() || File(context.filesDir, LEGACY_WALLPAPER_FILE).exists()

    fun hasSavedHomeWallpaper(context: Context): Boolean =
        File(context.filesDir, HOME_WALLPAPER_FILE).exists() || File(context.filesDir, LEGACY_WALLPAPER_FILE).exists()

    fun hasSavedWallpaper(context: Context): Boolean =
        hasSavedLockWallpaper(context) || hasSavedHomeWallpaper(context)

    fun hasCustomCutout(context: Context): Boolean = File(context.filesDir, CUTOUT_FILE).exists()

    private fun decodeSavedFile(context: Context, name: String): Bitmap? = runCatching {
        val f = File(context.filesDir, name)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }.getOrNull()

    fun loadLockWallpaperBitmap(context: Context): Bitmap? {
        return decodeSavedFile(context, LOCK_WALLPAPER_FILE)
            ?: decodeSavedFile(context, LEGACY_WALLPAPER_FILE)
            ?: decodeSavedFile(context, HOME_WALLPAPER_FILE)
            ?: runCatching { WallpaperManager.getInstance(context).drawable?.toBitmap() }.getOrNull()
    }

    fun loadHomeWallpaperBitmap(context: Context): Bitmap? {
        return decodeSavedFile(context, HOME_WALLPAPER_FILE)
            ?: decodeSavedFile(context, LEGACY_WALLPAPER_FILE)
            ?: decodeSavedFile(context, LOCK_WALLPAPER_FILE)
            ?: runCatching { WallpaperManager.getInstance(context).drawable?.toBitmap() }.getOrNull()
    }

    fun loadWallpaperBitmap(context: Context): Bitmap? = loadHomeWallpaperBitmap(context)

    fun loadCustomCutoutBitmap(context: Context): Bitmap? = decodeSavedFile(context, CUTOUT_FILE)

    fun createBlurredBitmap(src: Bitmap, radiusDp: Float): Bitmap {
        val targetW = 240
        val targetH = (src.height.toFloat() * targetW / src.width.coerceAtLeast(1)).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        val r = (radiusDp * 0.68f).roundToInt().coerceIn(0, 48)
        if (r <= 0) return small
        val w = small.width
        val h = small.height
        val pix = IntArray(w * h)
        small.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            boxBlurH(pix, tmp, w, h, r)
            boxBlurV(tmp, pix, w, h, r)
        }
        small.setPixels(pix, 0, w, 0, 0, w, h)
        return small
    }

    private fun boxBlurH(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val c = src[row + i.coerceIn(0, w - 1)]
                sr += (c ushr 16) and 0xFF; sg += (c ushr 8) and 0xFF; sb += c and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val addC = src[row + (x + r + 1).coerceAtMost(w - 1)]
                val remC = src[row + (x - r).coerceAtLeast(0)]
                sr += ((addC ushr 16) and 0xFF) - ((remC ushr 16) and 0xFF)
                sg += ((addC ushr 8) and 0xFF) - ((remC ushr 8) and 0xFF)
                sb += (addC and 0xFF) - (remC and 0xFF)
            }
        }
    }

    private fun boxBlurV(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        for (x in 0 until w) {
            var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val c = src[i.coerceIn(0, h - 1) * w + x]
                sr += (c ushr 16) and 0xFF; sg += (c ushr 8) and 0xFF; sb += c and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val addC = src[(y + r + 1).coerceAtMost(h - 1) * w + x]
                val remC = src[(y - r).coerceAtLeast(0) * w + x]
                sr += ((addC ushr 16) and 0xFF) - ((remC ushr 16) and 0xFF)
                sg += ((addC ushr 8) and 0xFF) - ((remC ushr 8) and 0xFF)
                sb += (addC and 0xFF) - (remC and 0xFF)
            }
        }
    }

    private fun smoothFloatH(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1).toFloat()
        for (y in 0 until h) {
            val row = y * w
            var acc = 0f
            for (i in -r..r) acc += src[row + i.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                dst[row + x] = acc / div
                acc += src[row + (x + r + 1).coerceAtMost(w - 1)] - src[row + (x - r).coerceAtLeast(0)]
            }
        }
    }

    private fun smoothFloatV(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1).toFloat()
        for (x in 0 until w) {
            var acc = 0f
            for (i in -r..r) acc += src[i.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                dst[y * w + x] = acc / div
                acc += src[(y + r + 1).coerceAtMost(h - 1) * w + x] - src[(y - r).coerceAtLeast(0) * w + x]
            }
        }
    }

    suspend fun createBestDepthCutout(src: Bitmap, sensitivity: Float): Bitmap {
        val aiCutout = runMlKitPersonCutout(src, sensitivity)
        if (aiCutout != null) return aiCutout
        return createAutoDepthCutout(src, sensitivity)
    }

    // HD Bilinear Upscaled + 2-Pass Gaussian Smoothstep AI Subject Cutout (Zero jagged pixels!)
    private suspend fun runMlKitPersonCutout(src: Bitmap, sensitivity: Float): Bitmap? = suspendCancellableCoroutine { cont ->
        runCatching {
            val maxSide = 1080
            val workBmp = if (max(src.width, src.height) > maxSide) {
                val ratio = maxSide.toFloat() / max(src.width, src.height).toFloat()
                Bitmap.createScaledBitmap(
                    src,
                    (src.width * ratio).roundToInt().coerceAtLeast(1),
                    (src.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else src

            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .enableRawSizeMask()
                .build()
            val segmenter = Segmentation.getClient(options)
            val input = InputImage.fromBitmap(workBmp, 0)

            segmenter.process(input)
                .addOnSuccessListener { mask ->
                    val result = runCatching {
                        val mw = mask.width
                        val mh = mask.height
                        val buf = mask.buffer
                        buf.rewind()
                        val maskFloats = FloatArray(mw * mh)
                        for (i in 0 until mw * mh) {
                            maskFloats[i] = if (buf.remaining() >= 4) buf.float else 0f
                        }

                        val w = workBmp.width
                        val h = workBmp.height
                        val pixels = IntArray(w * h)
                        workBmp.getPixels(pixels, 0, w, 0, 0, w, h)

                        // Step 1: Smooth Bilinear Interpolation from ML Kit mask to HD workBmp resolution
                        val hiMask = FloatArray(w * h)
                        val scaleX = mw.toFloat() / w.toFloat()
                        val scaleY = mh.toFloat() / h.toFloat()
                        for (y in 0 until h) {
                            val fy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, (mh - 1).toFloat())
                            val y0 = fy.toInt()
                            val y1 = (y0 + 1).coerceAtMost(mh - 1)
                            val wy = fy - y0
                            val rowOut = y * w
                            val r0 = y0 * mw
                            val r1 = y1 * mw
                            for (x in 0 until w) {
                                val fx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, (mw - 1).toFloat())
                                val x0 = fx.toInt()
                                val x1 = (x0 + 1).coerceAtMost(mw - 1)
                                val wx = fx - x0
                                val top = maskFloats[r0 + x0] * (1f - wx) + maskFloats[r0 + x1] * wx
                                val bot = maskFloats[r1 + x0] * (1f - wx) + maskFloats[r1 + x1] * wx
                                hiMask[rowOut + x] = top * (1f - wy) + bot * wy
                            }
                        }

                        // Step 2: 2-Pass Separable Gaussian-Like Smoothing to remove all staircase pixels
                        val tmpMask = FloatArray(w * h)
                        repeat(2) {
                            smoothFloatH(hiMask, tmpMask, w, h, 2)
                            smoothFloatV(tmpMask, hiMask, w, h, 2)
                        }

                        // Step 3: Crisp Anti-Aliased Hermite Smoothstep Alpha Ramp
                        val centerThresh = (0.76f - sensitivity.coerceIn(0.05f, 1f) * 0.48f).coerceIn(0.24f, 0.78f)
                        val low = (centerThresh - 0.04f).coerceIn(0.08f, 0.88f)
                        val high = (centerThresh + 0.05f).coerceIn(low + 0.04f, 0.98f)
                        val invRange = 1f / (high - low)

                        var fgCount = 0
                        for (i in 0 until w * h) {
                            val t = ((hiMask[i] - low) * invRange).coerceIn(0f, 1f)
                            val smooth = t * t * (3f - 2f * t)
                            val a = (smooth * 255f).roundToInt().coerceIn(0, 255)
                            if (a > 120) fgCount++
                            pixels[i] = (a shl 24) or (pixels[i] and 0x00FFFFFF)
                        }

                        if (fgCount > (w * h * 0.015f)) {
                            for (x in 0 until w) pixels[x] = pixels[x] and 0x00FFFFFF
                            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                                setPixels(pixels, 0, w, 0, 0, w, h)
                            }
                        } else null
                    }.getOrNull()

                    runCatching { segmenter.close() }
                    if (workBmp !== src) workBmp.recycle()
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener {
                    runCatching { segmenter.close() }
                    if (workBmp !== src) workBmp.recycle()
                    if (cont.isActive) cont.resume(null)
                }
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    fun createAutoDepthCutout(src: Bitmap, sensitivity: Float): Bitmap {
        val w = 540
        val h = (src.height.toFloat() * w / src.width.coerceAtLeast(1)).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val sens = sensitivity.coerceIn(0.05f, 1f)
        val borderThresh = (48 + sens * 185).roundToInt()
        val neighborThresh = (16 + sens * 38).roundToInt()
        val maxBgY = (h * (0.50f + sens * 0.25f)).roundToInt().coerceIn(1, h - 1)
        val samples = ArrayList<Int>(48)
        for (x in 0 until w step max(1, w / 16)) samples.add(pixels[x])
        for (y in 0 until maxBgY step max(1, maxBgY / 12)) {
            samples.add(pixels[y * w]); samples.add(pixels[y * w + (w - 1)])
        }
        val isBg = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0; var tail = 0
        fun pushIfNew(idx: Int) { if (!isBg[idx]) { isBg[idx] = true; queue[tail++] = idx } }
        for (x in 0 until w) pushIfNew(x)
        for (y in 0 until (maxBgY * 0.85f).roundToInt()) { pushIfNew(y * w); pushIfNew(y * w + (w - 1)) }
        fun colorDist(c1: Int, c2: Int) = abs(((c1 ushr 16) and 0xFF) - ((c2 ushr 16) and 0xFF)) +
            abs(((c1 ushr 8) and 0xFF) - ((c2 ushr 8) and 0xFF)) + abs((c1 and 0xFF) - (c2 and 0xFF))
        fun matchesBorder(c: Int): Boolean { for (i in 0 until samples.size) if (colorDist(c, samples[i]) <= borderThresh) return true; return false }
        val dx = intArrayOf(1, -1, 0, 0); val dy = intArrayOf(0, 0, 1, -1)
        while (head < tail) {
            val cur = queue[head++]; val cx = cur % w; val cy = cur / w; val curColor = pixels[cur]
            for (d in 0..3) {
                val nx = cx + dx[d]; val ny = cy + dy[d]
                if (nx !in 0 until w || ny !in 0 until maxBgY) continue
                val nIdx = ny * w + nx
                if (isBg[nIdx]) continue
                val nColor = pixels[nIdx]
                if (matchesBorder(nColor) || colorDist(curColor, nColor) <= neighborThresh) { isBg[nIdx] = true; queue[tail++] = nIdx }
            }
        }
        val mask = FloatArray(w * h) { i -> if (isBg[i]) 0f else 1f }
        val tmp = FloatArray(w * h)
        repeat(2) {
            smoothFloatH(mask, tmp, w, h, 2)
            smoothFloatV(tmp, mask, w, h, 2)
        }
        for (i in 0 until w * h) {
            val a = (mask[i].coerceIn(0f, 1f) * 255f).roundToInt()
            pixels[i] = (a shl 24) or (pixels[i] and 0x00FFFFFF)
        }
        for (x in 0 until w) pixels[x] = pixels[x] and 0x00FFFFFF
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }
}
