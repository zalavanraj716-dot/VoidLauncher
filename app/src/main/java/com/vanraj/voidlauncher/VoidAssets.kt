package com.vanraj.voidlauncher

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import java.util.concurrent.ConcurrentHashMap

object VoidAssets {
    private class CachedBmp(val bmp: ImageBitmap?)

    private val bmpCache = ConcurrentHashMap<String, CachedBmp>()
    private val dirCache = ConcurrentHashMap<String, List<String>>()
    private val fontCache = ConcurrentHashMap<String, FontFamily>()

    private fun listDir(context: Context, path: String): List<String> =
        dirCache.getOrPut(path) {
            runCatching { context.assets.list(path)?.toList().orEmpty() }.getOrDefault(emptyList())
        }

    fun loadBitmap(context: Context, assetPath: String, maxDim: Int = 512): ImageBitmap? =
        bmpCache.getOrPut("$assetPath#$maxDim") {
            val img = runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
                var sample = 1
                val maxSide = maxOf(opts.outWidth, opts.outHeight)
                while (maxSide > 0 && maxSide / (sample * 2) >= maxDim) sample *= 2
                val dec = BitmapFactory.Options().apply { inSampleSize = sample }
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, dec)?.asImageBitmap() }
            }.getOrNull()
            CachedBmp(img)
        }.bmp

    fun loadClockFont(context: Context, fileName: String): FontFamily =
        fontCache.getOrPut(fileName) {
            runCatching {
                FontFamily(Typeface.createFromAsset(context.assets, "void/$fileName"))
            }.getOrDefault(FontFamily.SansSerif)
        }

    fun loadFingerprint(context: Context): ImageBitmap? =
        loadBitmap(context, "void/fingerprint.png", maxDim = 256)

    private fun iconKeyFor(pkg: String, name: String): String? {
        val p = pkg.lowercase()
        val n = name.lowercase()
        return when {
            "dialer" in p || "phone" in p || n == "phone" -> "dialer"
            "messaging" in p || "mms" in p || "sms" in p || n == "messages" -> "messages"
            "camera" in p || n == "camera" -> "camera"
            "gallery" in p || "photos" in p || n in listOf("gallery", "photos") -> "photos"
            "chrome" in p || n == "chrome" -> "chrome"
            "youtube" in p || n == "youtube" -> "youtube"
            "instagram" in p || n == "instagram" -> "instagram"
            "openai" in p || "chatgpt" in n -> "chatgpt"
            "gm" == p.substringAfterLast('.') || "gmail" in p || n == "gmail" -> "gmail"
            "settings" in p || n == "settings" -> "settings"
            "calc" in p || "calculator" in n -> "calculator"
            "deskclock" in p || "clock" in p || n == "clock" -> "clock_27"
            "calendar" in p || n == "calendar" -> "date"
            "contacts" in p || n == "contacts" -> "contacts"
            "files" in p || "myfiles" in p || "documentsui" in p || n in listOf("files", "my files") -> "files"
            "music" in p || "audio" in p || n == "music" -> "music"
            "notes" in p || "keep" in p || "memo" in p || n == "notes" -> "notes"
            "recorder" in p || "voicenote" in p || "recorder" in n -> "recorder"
            "weather" in p || "weather" in n -> "weather"
            "maps" in p || n == "maps" -> "gps"
            "googlequicksearchbox" in p || n == "google" -> "google"
            else -> null
        }
    }

    fun loadVoidAppIcon(context: Context, pkg: String, appName: String, dark: Boolean): ImageBitmap? {
        val key = iconKeyFor(pkg, appName) ?: return null
        val sub = if (dark) "void/AppIcons/dark" else "void/AppIcons/light"
        val file = listDir(context, sub).firstOrNull { it.startsWith("${key}_") } ?: return null
        return loadBitmap(context, "$sub/$file", maxDim = 192)
    }

    fun listSpatialAssets(context: Context, subFolder: String): List<String> =
        listDir(context, "void/$subFolder").map { "void/$subFolder/$it" }
}
