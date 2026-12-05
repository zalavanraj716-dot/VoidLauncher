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

var voidAppLaunchInterceptor: ((Context, String) -> Boolean)? = null

fun voidLaunchAppDirect(context: Context, pkg: String) {
    runCatching {
        context.packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
        }
    }
}

fun voidLaunchApp(context: Context, pkg: String) {
    if (voidAppLaunchInterceptor?.invoke(context, pkg) == true) return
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
uniform float2 uResolution;
uniform float uHue;
uniform float uScale;
uniform float uRotation;
uniform float uBend;
uniform float uThickness;
uniform float uGlass;
uniform float uLight;
uniform float uDepth;
uniform float uGrain;
uniform float uDark;

float2x2 rotate2d(float a) { return float2x2(cos(a), -sin(a), sin(a), cos(a)); }

float3 palette(float t) {
    return 0.52 + 0.46 * cos(6.2831853 * (t + uHue + float3(0.0, 0.16, 0.34)));
}

float3 backdrop(float2 p) {
    float wash = smoothstep(-1.2, 1.1, p.y + p.x * 0.45);
    float3 a = mix(float3(0.91, 0.94, 0.97), palette(0.12), 0.24);
    float3 b = mix(float3(0.72, 0.81, 0.90), palette(0.30), 0.40);
    float3 c = mix(a, b, wash);
    c += 0.11 * exp(-2.0 * dot(p - float2(-0.4, 0.55), p - float2(-0.4, 0.55)));
    return mix(c, c * 0.10 + palette(0.05) * 0.055, uDark);
}

float3 ribbon(float3 under, float2 p, float2 center, float2 axes, float angle, float tint, float width) {
    float2x2 rot = rotate2d(angle);
    float2 q = rot * (p - center);
    q.x += uBend * 0.15 * sin(q.y * 2.7 + tint * 6.0);
    float2 e = q / axes;
    float theta = atan(e.y, e.x);
    float len = max(length(e), 0.001);
    float wave = 0.055 * uBend * sin(theta * 3.0 + tint * 9.0);
    float d = (len - 1.0 - wave) * min(axes.x, axes.y);
    float thick = width * uThickness * (1.0 + 0.20 * sin(theta + tint * 4.0));
    float aa = 2.0 / max(uResolution.y, 1.0) / max(uScale, 0.1);
    float coverage = 1.0 - smoothstep(thick - aa, thick + aa, abs(d));
    float shadow = exp(-max(abs(d) - thick, 0.0) * 17.0 / (0.5 + uDepth));
    under *= 1.0 - shadow * 0.20 * uDepth * (1.0 - coverage);
    if (coverage < 0.001) return under;

    float crossSection = clamp(d / max(thick, 0.0001), -0.999, 0.999);
    float z = sqrt(max(1.0 - crossSection * crossSection, 0.001));
    float2 radial = normalize(e / axes);
    float2 worldNormal = float2(
        rot[0][0] * radial.x + rot[0][1] * radial.y,
        rot[1][0] * radial.x + rot[1][1] * radial.y
    );
    float3 n = normalize(float3(worldNormal * crossSection, z / max(uDepth, 0.1)));
    float3 light = normalize(float3(cos(uLight), sin(uLight), 1.3));
    float diffuse = max(dot(n, light), 0.0);
    float fresnel = pow(1.0 - n.z, 2.3);
    float3 hue = palette(tint + sin(theta) * 0.055 + cos(theta) * 0.025);
    float3 ceramic = hue * (0.40 + 0.62 * diffuse);
    ceramic += float3(0.75, 0.87, 1.0) * pow(max(dot(reflect(-light, n), float3(0.0, 0.0, 1.0)), 0.0), 30.0) * 0.8;

    float2 refracted = p - n.xy * (0.15 + 0.24 * uDepth);
    float3 glass = mix(backdrop(refracted), under, 0.35);
    glass = mix(glass, hue, 0.20 + fresnel * 0.40);
    float softbox = pow(max(dot(n, normalize(float3(cos(uLight), sin(uLight), 0.65))), 0.0), 18.0);
    float strip = pow(max(1.0 - abs(dot(n, normalize(float3(0.85, 0.25, 0.45)))), 0.0), 34.0);
    glass += (softbox * 0.60 + strip * 0.23) * mix(float3(1.0), palette(tint + 0.25), 0.25);
    glass += fresnel * 0.25 * palette(tint + crossSection * 0.13);
    float rim = pow(abs(crossSection), 18.0);
    glass += rim * (0.10 + 0.24 * diffuse);
    float3 material = mix(ceramic, glass, uGlass);
    material += pow(z, 10.0) * 0.055;
    return mix(under, material, coverage);
}

half4 main(float2 fragCoord) {
    float2 p = (fragCoord - uResolution * 0.5) / max(uResolution.y, 1.0) * 2.0;
    float3 color = backdrop(p);
    float2 q = rotate2d(uRotation) * p / max(uScale, 0.1);
    color = ribbon(color, q, float2(0.27, 0.38), float2(0.66, 0.91), -0.62, 0.04, 0.14);
    color = ribbon(color, q, float2(-0.27, -0.49), float2(0.59, 0.87), -0.64, 0.22, 0.18);
    color = ribbon(color, q, float2(0.50, -1.08), float2(0.58, 0.76), 0.55, 0.40, 0.10);
    float noise = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    color += noise * uGrain * 0.018;
    color *= 1.0 - 0.09 * smoothstep(0.3, 1.6, length(p));
    return half4(clamp(color, 0.0, 1.0), 1.0);
}
"""

@Composable
fun VoidPrismBackground(tilt: Offset, speed: Float, modifier: Modifier = Modifier) {
    val tr = rememberInfiniteTransition(label = "prismBg")
    val phase by tr.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween((18000f / speed.coerceIn(0.2f, 2f)).toInt().coerceIn(6000, 36000), easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "prismPhase"
    )
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching { RuntimeShader(VOID_PRISM_SHADER) }.getOrNull() else null
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
            shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("uHue", (phase / (2.0 * PI).toFloat()) * 0.35f)
            shader.setFloatUniform("uScale", 1.04f)
            shader.setFloatUniform("uRotation", tilt.x * 0.28f + kotlin.math.sin(phase) * 0.10f)
            shader.setFloatUniform("uBend", 0.88f + tilt.y * 0.30f)
            shader.setFloatUniform("uThickness", 1.02f)
            shader.setFloatUniform("uGlass", 0.80f)
            shader.setFloatUniform("uLight", phase + tilt.x * 0.8f)
            shader.setFloatUniform("uDepth", 0.95f)
            shader.setFloatUniform("uGrain", 0.55f)
            shader.setFloatUniform("uDark", 0.88f)
            drawRect(brush = ShaderBrush(shader))
        } else {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF070A16), Color(0xFF131B36), Color(0xFF0A1F33)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
        }
    }
}
