package com.vanraj.ios26

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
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
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VoidIconTheme(val label: String) {
    DARK("Void Dark"),
    LIGHT("Void Light"),
    GLASS("Liquid Glass"),
    ORIGINAL("Original")
}

enum class VoidHomeStyle(val label: String) {
    PERSONAL("Personal"),
    CLASSIC("Classic")
}

enum class VoidWallpaperMode(val label: String) {
    SYSTEM("Wallpaper"),
    PRISM("Prism Live"),
    SPATIAL("Spatial Tilt")
}

enum class VoidClockStyle(val label: String) {
    VOID_BIG("Void Big"),
    OPPO_TALL("Oppo Tall"),
    CLASSIC("Classic"),
    MINIMAL("Minimal")
}

@Immutable
data class VoidDesignState(
    val enabled: Boolean = true,
    val iconTheme: VoidIconTheme = VoidIconTheme.DARK,
    val homeStyle: VoidHomeStyle = VoidHomeStyle.PERSONAL,
    val wallpaperMode: VoidWallpaperMode = VoidWallpaperMode.SYSTEM,
    val clockStyle: VoidClockStyle = VoidClockStyle.VOID_BIG,
    val appDrawerEnabled: Boolean = true,
    val drawerFastScroller: Boolean = true,
    val drawerDarkSheet: Boolean = true,
    val showFingerprintIcon: Boolean = true,
    val spatialTiltStrength: Float = 0.65f,
    val prismSpeed: Float = 0.60f,
    val prismIntensity: Float = 0.82f,
    val iconCornerPercent: Float = 0.26f
)

object VoidPrefs {
    private const val PREF_NAME = "void_redesign_prefs_v1"

    fun load(context: Context): VoidDesignState {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return VoidDesignState(
            enabled = p.getBoolean("enabled", true),
            iconTheme = runCatching { VoidIconTheme.valueOf(p.getString("iconTheme", "DARK") ?: "DARK") }.getOrDefault(VoidIconTheme.DARK),
            homeStyle = runCatching { VoidHomeStyle.valueOf(p.getString("homeStyle", "PERSONAL") ?: "PERSONAL") }.getOrDefault(VoidHomeStyle.PERSONAL),
            wallpaperMode = runCatching { VoidWallpaperMode.valueOf(p.getString("wallpaperMode", "SYSTEM") ?: "SYSTEM") }.getOrDefault(VoidWallpaperMode.SYSTEM),
            clockStyle = runCatching { VoidClockStyle.valueOf(p.getString("clockStyle", "VOID_BIG") ?: "VOID_BIG") }.getOrDefault(VoidClockStyle.VOID_BIG),
            appDrawerEnabled = p.getBoolean("appDrawerEnabled", true),
            drawerFastScroller = p.getBoolean("drawerFastScroller", true),
            drawerDarkSheet = p.getBoolean("drawerDarkSheet", true),
            showFingerprintIcon = p.getBoolean("showFingerprintIcon", true),
            spatialTiltStrength = p.getFloat("spatialTiltStrength", 0.65f).coerceIn(0f, 1.5f),
            prismSpeed = p.getFloat("prismSpeed", 0.60f).coerceIn(0.1f, 2f),
            prismIntensity = p.getFloat("prismIntensity", 0.82f).coerceIn(0.2f, 1.2f),
            iconCornerPercent = p.getFloat("iconCornerPercent", 0.26f).coerceIn(0.14f, 0.50f)
        )
    }

    fun save(context: Context, s: VoidDesignState) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", s.enabled)
            .putString("iconTheme", s.iconTheme.name)
            .putString("homeStyle", s.homeStyle.name)
            .putString("wallpaperMode", s.wallpaperMode.name)
            .putString("clockStyle", s.clockStyle.name)
            .putBoolean("appDrawerEnabled", s.appDrawerEnabled)
            .putBoolean("drawerFastScroller", s.drawerFastScroller)
            .putBoolean("drawerDarkSheet", s.drawerDarkSheet)
            .putBoolean("showFingerprintIcon", s.showFingerprintIcon)
            .putFloat("spatialTiltStrength", s.spatialTiltStrength)
            .putFloat("prismSpeed", s.prismSpeed)
            .putFloat("prismIntensity", s.prismIntensity)
            .putFloat("iconCornerPercent", s.iconCornerPercent)
            .apply()
    }
}

val LocalVoidDesign = compositionLocalOf { VoidDesignState() }

@Composable
fun rememberSpatialTiltOffset(enabled: Boolean, strength: Float = 0.65f): State<Offset> {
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
                override fun onSensorChanged(event: SensorEvent) {
                    val nx = (-event.values[0] / 9.81f).coerceIn(-1f, 1f)
                    val ny = ((event.values[1] - 4.5f) / 9.81f).coerceIn(-1f, 1f)
                    sx += (nx - sx) * 0.14f
                    sy += (ny - sy) * 0.14f
                    tilt.value = Offset(sx * strength, sy * strength)
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (sm != null && sensor != null) {
                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                sm?.unregisterListener(listener)
            }
        }
    }
    return tilt
}

private const val VOID_PRISM_AGSL = """
uniform float2 uRes;
uniform float uTime;
uniform float2 uTilt;
uniform float uIntensity;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uRes, float2(1.0));
    float2 p = (uv - 0.5) * float2(uRes.x / max(uRes.y, 1.0), 1.0);
    p += uTilt * 0.16;

    float wave1 = sin(p.x * 3.4 + uTime * 0.9 + cos(p.y * 2.6 - uTime * 0.6));
    float wave2 = cos(p.y * 4.2 - uTime * 0.7 + sin(p.x * 3.0 + uTime * 0.5));
    float band = sin((p.x * 2.2 - p.y * 2.8) + wave1 * 0.85 + wave2 * 0.65);

    float3 deepVoid = float3(0.035, 0.042, 0.070);
    float3 cyanGlow = float3(0.10, 0.68, 0.96);
    float3 violetGlow = float3(0.56, 0.24, 0.92);
    float3 warmPrism = float3(0.95, 0.42, 0.66);

    float m1 = smoothstep(-0.6, 0.9, band);
    float m2 = smoothstep(-0.3, 0.95, wave1 * wave2);
    float spec = pow(clamp(1.0 - abs(band), 0.0, 1.0), 5.0);

    float3 col = mix(deepVoid, violetGlow * 0.55, m1 * 0.78);
    col = mix(col, cyanGlow * 0.62, m2 * 0.65);
    col += warmPrism * spec * 0.42 * uIntensity;
    col += float3(0.92, 0.97, 1.0) * pow(spec, 3.0) * 0.26 * uIntensity;

    float vig = smoothstep(1.25, 0.18, length(p));
    col *= mix(0.55, 1.08, vig);
    return half4(half3(clamp(col, 0.0, 1.0)), half(1.0));
}
"""

@Composable
fun VoidPrismWallpaperBackground(
    tiltOffset: Offset,
    speed: Float = 0.60f,
    intensity: Float = 0.82f,
    modifier: Modifier = Modifier
) {
    val tr = rememberInfiniteTransition(label = "voidPrism")
    val phase by tr.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (14000f / speed.coerceIn(0.2f, 2f)).toInt().coerceIn(5000, 30000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "prismPhase"
    )

    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(VOID_PRISM_AGSL) }.getOrNull()
        } else null
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
            agslShader.setFloatUniform("uRes", size.width, size.height)
            agslShader.setFloatUniform("uTime", phase)
            agslShader.setFloatUniform("uTilt", tiltOffset.x, tiltOffset.y)
            agslShader.setFloatUniform("uIntensity", intensity)
            drawRect(brush = ShaderBrush(agslShader))
        } else {
            val dx = (sin(phase) * 0.22f + tiltOffset.x * 0.2f) * size.width
            val dy = (cos(phase) * 0.22f + tiltOffset.y * 0.2f) * size.height
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF070A14), Color(0xFF1A1033), Color(0xFF0A1D2E)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x6640B8FF), Color.Transparent),
                    center = Offset(size.width * 0.35f + dx, size.height * 0.30f + dy),
                    radius = size.maxDimension * 0.65f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55A044FF), Color.Transparent),
                    center = Offset(size.width * 0.72f - dx, size.height * 0.68f - dy),
                    radius = size.maxDimension * 0.62f
                )
            )
        }
    }
}

object VoidThemeBus {
    val state = mutableStateOf(VoidDesignState())
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (!loaded) {
            state.value = VoidPrefs.load(context)
            loaded = true
        }
    }

    fun update(context: Context, next: VoidDesignState) {
        state.value = next
        loaded = true
        VoidPrefs.save(context, next)
    }
}
