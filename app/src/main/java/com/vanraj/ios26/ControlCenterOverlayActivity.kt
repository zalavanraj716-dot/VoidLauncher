package com.vanraj.ios26

import android.content.Intent
import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch

class ControlCenterOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LockScreenBus.markOverlayActive(true)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = AColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AColor.TRANSPARENT
        window.setBackgroundDrawableResource(android.R.color.transparent)

        setContent {
            GlobalControlCenterOverlayRoot(
                onOpenLauncherSettings = {
                    val i = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                        putExtra("extra_open_settings", true)
                    }
                    runCatching { startActivity(i) }
                    finishSilently()
                },
                onCloseOverlay = { finishSilently() }
            )
        }
    }

    private fun finishSilently() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onDestroy() {
        LockScreenBus.markOverlayActive(false)
        super.onDestroy()
    }
}

@Composable
private fun GlobalControlCenterOverlayRoot(
    onOpenLauncherSettings: () -> Unit,
    onCloseOverlay: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var lockState by remember { mutableStateOf(LauncherPrefs.load(context)) }
    var torchOn by remember { mutableStateOf(false) }
    ObserveSystemTorch { torchOn = it }

    var rootW by remember { mutableFloatStateOf(1f) }
    var rootH by remember { mutableFloatStateOf(1f) }

    val sens = lockState.swipeSensitivity.coerceIn(0.5f, 2.5f)
    val openDistPx = with(density) { (230.dp / sens).coerceIn(85.dp, 300.dp).toPx() }
    val ccAnim = remember { Animatable(0f) }
    val ccOverscroll = remember { Animatable(0f) }

    fun dismissSmoothly() {
        scope.launch {
            ccOverscroll.snapTo(0f)
            ccAnim.animateTo(0f, spring(0.88f, Spring.StiffnessMedium))
            onCloseOverlay()
        }
    }

    LaunchedEffect(Unit) {
        ccAnim.animateTo(1f, spring(0.82f, Spring.StiffnessMediumLow * lockState.animationSpeed))
    }

    BackHandler(enabled = true) { dismissSmoothly() }

    val progress = ccAnim.value.coerceIn(0f, 1f)

    // Real Android 12+ live window blur behind this transparent overlay over WHICHEVER app is running!
    LaunchedEffect((progress * 10f).toInt(), lockState.ccWallpaperBlurDp.toInt()) {
        val activity = context as? ControlCenterOverlayActivity ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val targetDp = lockState.ccWallpaperBlurDp.coerceIn(10f, 70f) * progress
                val px = (targetDp * context.resources.displayMetrics.density).toInt().coerceIn(0, 140)
                if (px > 0) {
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    activity.window.setBackgroundBlurRadius(px)
                    activity.window.attributes = activity.window.attributes.apply { blurBehindRadius = px }
                } else {
                    activity.window.setBackgroundBlurRadius(0)
                    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
    }

    val updateState: (LockCustomState) -> Unit = { next ->
        lockState = next
        LauncherPrefs.save(context, next)
    }

    val backdropData = remember(rootW, rootH) {
        BackdropBlurData(null, null, null, null, null, rootW, rootH)
    }

    CompositionLocalProvider(
        LocalWaterdropIntensity provides lockState.waterdropIntensity,
        LocalWaterdropRefraction provides lockState.waterdropRefraction,
        LocalWaterdropStrength provides lockState.waterdropStrength,
        LocalLiquidDistortion provides lockState.liquidDistortionStrength,
        LocalLiquidNoiseFreq provides lockState.liquidNoiseFreq,
        LocalLiquidInnerGlow provides lockState.liquidInnerGlow,
        LocalWidgetBlurDp provides lockState.widgetBlurDp,
        LocalBackdropBlur provides backdropData
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f * progress))
                .onGloballyPositioned { coords ->
                    rootW = coords.size.width.toFloat().coerceAtLeast(1f)
                    rootH = coords.size.height.toFloat().coerceAtLeast(1f)
                }
        ) {
            ControlCenterView(
                lockState = lockState,
                onUpdateLockState = updateState,
                torchOn = torchOn,
                onToggleTorch = { val next = !torchOn; if (toggleTorchSafe(context, next)) torchOn = next },
                progress = progress,
                overscrollPx = ccOverscroll.value,
                onSwipeProgressDrag = { deltaY ->
                    val nextRaw = ccAnim.value * openDistPx + ccOverscroll.value + deltaY
                    if (nextRaw >= openDistPx) {
                        scope.launch { ccAnim.snapTo(1f) }
                        scope.launch { ccOverscroll.snapTo(rubberBandOffset(nextRaw - openDistPx, 95f)) }
                    } else {
                        scope.launch { ccOverscroll.snapTo(0f) }
                        scope.launch { ccAnim.snapTo((nextRaw / openDistPx).coerceIn(0f, 1f)) }
                    }
                },
                onSwipeProgressEnd = {
                    val dismissDelta = (0.26f / sens).coerceIn(0.10f, 0.32f)
                    val keepOpen = ccAnim.value > (1f - dismissDelta)
                    if (keepOpen) {
                        scope.launch { ccOverscroll.animateTo(0f, spring(0.56f, Spring.StiffnessMediumLow)) }
                        scope.launch { ccAnim.animateTo(1f, spring(0.84f, Spring.StiffnessMediumLow)) }
                    } else {
                        dismissSmoothly()
                    }
                },
                onOpenSettings = onOpenLauncherSettings,
                onDismiss = { dismissSmoothly() }
            )
        }
    }
}
