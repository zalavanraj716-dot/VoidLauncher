package com.vanraj.voidlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class VoidAppItem(
    val name: String,
    val pkg: String,
    val icon: ImageBitmap,
    val canUninstall: Boolean
)

enum class VoidIconStyle(val label: String) {
    DARK("Void Dark"),
    LIGHT("Void Light"),
    GLASS("Liquid Glass"),
    ORIGINAL("Original")
}

enum class VoidWallpaperStyle(val label: String) {
    PRISM("Prism Live"),
    SPATIAL("Spatial Dark"),
    TRANSPARENT("System Wall")
}

enum class VoidClockStyle(val label: String) {
    VOID_BIG("Void Big"),
    OPPO_TALL("Oppo Tall"),
    CLASSIC("Classic"),
    MINIMAL("Minimal")
}

@Immutable
data class VoidConfig(
    val iconStyle: VoidIconStyle = VoidIconStyle.DARK,
    val wallpaperStyle: VoidWallpaperStyle = VoidWallpaperStyle.PRISM,
    val clockStyle: VoidClockStyle = VoidClockStyle.VOID_BIG,
    val gridCols: Int = 4,
    val gridRows: Int = 5,
    val iconSizeDp: Float = 56f,
    val iconCornerPct: Float = 0.27f,
    val showLabels: Boolean = true,
    val fastScroller: Boolean = true,
    val darkDrawer: Boolean = true,
    val showFingerprint: Boolean = true,
    val spatialTilt: Float = 0.70f,
    val prismSpeed: Float = 0.65f,
    val dockPkgsCsv: String = "",
    val appOrderCsv: String = ""
)

object VoidStorage {
    private const val PREF = "void_launcher_v1"

    fun load(context: Context): VoidConfig {
        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return VoidConfig(
            iconStyle = runCatching { VoidIconStyle.valueOf(p.getString("iconStyle", "DARK") ?: "DARK") }.getOrDefault(VoidIconStyle.DARK),
            wallpaperStyle = runCatching { VoidWallpaperStyle.valueOf(p.getString("wallpaperStyle", "PRISM") ?: "PRISM") }.getOrDefault(VoidWallpaperStyle.PRISM),
            clockStyle = runCatching { VoidClockStyle.valueOf(p.getString("clockStyle", "VOID_BIG") ?: "VOID_BIG") }.getOrDefault(VoidClockStyle.VOID_BIG),
            gridCols = p.getInt("gridCols", 4).coerceIn(3, 6),
            gridRows = p.getInt("gridRows", 5).coerceIn(4, 7),
            iconSizeDp = p.getFloat("iconSizeDp", 56f).coerceIn(40f, 74f),
            iconCornerPct = p.getFloat("iconCornerPct", 0.27f).coerceIn(0.14f, 0.50f),
            showLabels = p.getBoolean("showLabels", true),
            fastScroller = p.getBoolean("fastScroller", true),
            darkDrawer = p.getBoolean("darkDrawer", true),
            showFingerprint = p.getBoolean("showFingerprint", true),
            spatialTilt = p.getFloat("spatialTilt", 0.70f).coerceIn(0f, 1.5f),
            prismSpeed = p.getFloat("prismSpeed", 0.65f).coerceIn(0.2f, 2f),
            dockPkgsCsv = p.getString("dockPkgsCsv", "") ?: "",
            appOrderCsv = p.getString("appOrderCsv", "") ?: ""
        )
    }

    fun save(context: Context, c: VoidConfig) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("iconStyle", c.iconStyle.name)
            .putString("wallpaperStyle", c.wallpaperStyle.name)
            .putString("clockStyle", c.clockStyle.name)
            .putInt("gridCols", c.gridCols)
            .putInt("gridRows", c.gridRows)
            .putFloat("iconSizeDp", c.iconSizeDp)
            .putFloat("iconCornerPct", c.iconCornerPct)
            .putBoolean("showLabels", c.showLabels)
            .putBoolean("fastScroller", c.fastScroller)
            .putBoolean("darkDrawer", c.darkDrawer)
            .putBoolean("showFingerprint", c.showFingerprint)
            .putFloat("spatialTilt", c.spatialTilt)
            .putFloat("prismSpeed", c.prismSpeed)
            .putString("dockPkgsCsv", c.dockPkgsCsv)
            .putString("appOrderCsv", c.appOrderCsv)
            .apply()
    }
}

fun loadVoidApps(context: Context): List<VoidAppItem> {
    return runCatching {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != selfPkg }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { ri ->
                runCatching {
                    val pkg = ri.activityInfo.packageName
                    val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    val drawable = ri.loadIcon(pm)
                    val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                    val canvas = AndroidCanvas(bmp)
                    drawable.setBounds(0, 0, 128, 128)
                    drawable.draw(canvas)
                    val flags = ri.activityInfo.applicationInfo?.flags ?: 0
                    val isSys = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    VoidAppItem(label, pkg, bmp.asImageBitmap(), !isSys)
                }.getOrNull()
            }
            .sortedBy { it.name.lowercase() }
            .toList()
    }.getOrDefault(emptyList())
}

fun voidLaunchApp(context: Context, pkg: String) {
    runCatching {
        context.packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
        }
    }
}

fun voidOpenAppInfo(context: Context, pkg: String) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

fun voidUninstallApp(context: Context, pkg: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { voidOpenAppInfo(context, pkg) }
}

fun voidBatteryPct(context: Context): Int = runCatching {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
}.getOrDefault(100)

@Composable
fun rememberVoidTilt(enabled: Boolean, strength: Float): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(enabled, strength) {
        if (!enabled || strength <= 0.02f) {
            tilt.value = Offset.Zero
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var sx = 0f
            var sy = 0f
            val listener = object : SensorEventListener {
                override fun onSensorChanged(ev: SensorEvent) {
                    val nx = (-ev.values[0] / 9.81f).coerceIn(-1f, 1f)
                    val ny = ((ev.values[1] - 4.5f) / 9.81f).coerceIn(-1f, 1f)
                    sx += (nx - sx) * 0.14f
                    sy += (ny - sy) * 0.14f
                    tilt.value = Offset(sx * strength, sy * strength)
                }
                override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
            }
            if (sm != null && sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sm?.unregisterListener(listener) }
        }
    }
    return tilt
}

private const val VOID_PRISM_SHADER = """
uniform float2 uRes;
uniform float uTime;
uniform float2 uTilt;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uRes, float2(1.0));
    float2 p = (uv - 0.5) * float2(uRes.x / max(uRes.y, 1.0), 1.0) + uTilt * 0.15;
    float w1 = sin(p.x * 3.3 + uTime * 0.85 + cos(p.y * 2.5 - uTime * 0.55));
    float w2 = cos(p.y * 4.0 - uTime * 0.65 + sin(p.x * 2.8 + uTime * 0.45));
    float b = sin((p.x * 2.1 - p.y * 2.7) + w1 * 0.8 + w2 * 0.6);

    float3 base = float3(0.032, 0.038, 0.065);
    float3 cyan = float3(0.10, 0.68, 0.96);
    float3 violet = float3(0.55, 0.24, 0.92);
    float3 rose = float3(0.92, 0.38, 0.62);

    float spec = pow(clamp(1.0 - abs(b), 0.0, 1.0), 4.8);
    float3 col = mix(base, violet * 0.55, smoothstep(-0.55, 0.9, b) * 0.78);
    col = mix(col, cyan * 0.60, smoothstep(-0.3, 0.95, w1 * w2) * 0.65);
    col += rose * spec * 0.40 + float3(0.92, 0.96, 1.0) * pow(spec, 3.0) * 0.25;
    col *= mix(0.58, 1.08, smoothstep(1.25, 0.18, length(p)));
    return half4(half3(clamp(col, 0.0, 1.0)), half(1.0));
}
"""

@Composable
fun VoidPrismBackground(tilt: Offset, speed: Float, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "prismBg")
    val phase by tr.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween((14000f / speed.coerceIn(0.2f, 2f)).toInt().coerceIn(5000, 30000), easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "prismPhase"
    )
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching { RuntimeShader(VOID_PRISM_SHADER) }.getOrNull() else null
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            shader.setFloatUniform("uRes", size.width, size.height)
            shader.setFloatUniform("uTime", phase)
            shader.setFloatUniform("uTilt", tilt.x, tilt.y)
            drawRect(brush = ShaderBrush(shader))
        } else {
            val dx = (sin(phase) * 0.2f + tilt.x * 0.18f) * size.width
            val dy = (cos(phase) * 0.2f + tilt.y * 0.18f) * size.height
            drawRect(Brush.linearGradient(listOf(Color(0xFF060912), Color(0xFF17102E), Color(0xFF0A1B2B))))
            drawCircle(Brush.radialGradient(listOf(Color(0x6638BDF8), Color.Transparent), Offset(size.width * 0.35f + dx, size.height * 0.3f + dy), size.maxDimension * 0.65f))
            drawCircle(Brush.radialGradient(listOf(Color(0x558B5CF6), Color.Transparent), Offset(size.width * 0.72f - dx, size.height * 0.7f - dy), size.maxDimension * 0.60f))
        }
    }
}
