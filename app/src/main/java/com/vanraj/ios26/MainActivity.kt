package com.vanraj.ios26
import androidx.compose.runtime.getValue

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.Build
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.WallpaperManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.draw.drawBehind

@Immutable
data class HomeAppItem(
    val name: String,
    val pkg: String,
    val icon: ImageBitmap,
    val category: String = "Other",
    val canUninstall: Boolean = true
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(false)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        @Suppress("DEPRECATION")
        window.clearFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawableResource(android.R.color.transparent)

        val prefs = LauncherPrefs.load(this)
        if (prefs.enableRealLockScreen || prefs.globalCcOverlayEnabled) {
            runCatching { IosLockScreenService.start(this) }
        }
        addOnNewIntentListener { newIntent ->
            setIntent(newIntent)
            when {
                newIntent.getBooleanExtra("extra_show_lock", false) -> {
                    newIntent.removeExtra("extra_show_lock")
                    LockScreenBus.armLockScreen()
                }
                newIntent.getBooleanExtra("extra_open_settings", false) -> {
                    newIntent.removeExtra("extra_open_settings")
                    LockScreenBus.openSettings()
                }
                newIntent.action == Intent.ACTION_MAIN && newIntent.hasCategory(Intent.CATEGORY_HOME) -> {
                    LockScreenBus.goHome()
                }
            }
        }

        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val startLocked = (km?.isKeyguardLocked == true) || (intent?.getBooleanExtra("extra_show_lock", false) == true)
        intent?.removeExtra("extra_show_lock")

        requestHighRefreshRate()
        enableEdgeToEdge()
        setContent { Ios26LauncherRoot(initialLocked = startLocked) }
    }


    @Suppress("DEPRECATION")
    private fun requestHighRefreshRate() {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
            val bestMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate > 60f) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                    preferredRefreshRate = bestMode.refreshRate
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LockScreenBus.setLauncherForeground(true)
        LockScreenBus.refreshApps()
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked != true && intent?.getBooleanExtra("extra_show_lock", false) != true) {
            // Never stay stuck locked after system unlock when returning to Home
            LockScreenBus.goHome()
        }
    }

    override fun onPause() {
        LockScreenBus.setLauncherForeground(false)
        super.onPause()
    }
}

@Composable
fun Ios26LauncherRoot(initialLocked: Boolean = false) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var apps by remember { mutableStateOf<List<HomeAppItem>>(emptyList()) }
    var showLock by remember { mutableStateOf(initialLocked) }
    var showSettings by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    ObserveSystemTorch { torchOn = it }
    var homeOverlayOrWidgetOpen by remember { mutableStateOf(false) }
    val todaySwipeState = remember { mutableFloatStateOf(0f) }
    var searchTrigger by remember { mutableIntStateOf(0) }
    var lastUnlockMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(showLock) {
        if (!showLock) {
            lastUnlockMs = System.currentTimeMillis()
            searchTrigger = 0
        }
    }
    var homePressTrigger by remember { mutableIntStateOf(0) }
    var lockUnlockProgress by remember { mutableFloatStateOf(0f) }
    var lockState by remember { mutableStateOf(LauncherPrefs.load(context)) }

    val lockBusTick = LockScreenBus.lockTrigger.intValue
    LaunchedEffect(lockBusTick) {
        if (lockBusTick > 0) {
            showSettings = false
            showLock = true
        }
    }

    val settingsBusTick = LockScreenBus.settingsTrigger.intValue
    LaunchedEffect(settingsBusTick) {
        if (settingsBusTick > 0) {
            showLock = false
            showSettings = true
        }
    }

    val unlockBusTick = LockScreenBus.unlockTrigger.intValue
    LaunchedEffect(unlockBusTick) {
        if (unlockBusTick > 0) {
            showLock = false
        }
    }

    val ccAnim = remember { Animatable(0f) }
    val ccOverscroll = remember { Animatable(0f) }
    val swipeSens = lockState.swipeSensitivity.coerceIn(0.5f, 2.5f)
    val openDistPx = with(density) { (230.dp / swipeSens).coerceIn(85.dp, 300.dp).toPx() }

    val homeBusTick = LockScreenBus.homeTrigger.intValue
    LaunchedEffect(homeBusTick) {
        if (homeBusTick > 0 && !showLock) {
            if (ccAnim.value > 0.01f) {
                ccOverscroll.snapTo(0f)
                ccAnim.animateTo(0f, spring(0.86f, Spring.StiffnessMediumLow))
            }
        }
    }

    // Standard Default Launcher Back Button behavior: NEVER crash or finish the Home activity!
    BackHandler(enabled = true) {
        when {
            showSettings -> showSettings = false
            ccAnim.value > 0.05f -> scope.launch {
                ccOverscroll.snapTo(0f)
                ccAnim.animateTo(0f, spring(0.86f, Spring.StiffnessMediumLow))
            }
            !showLock -> homePressTrigger++
            else -> {}
        }
    }

    var pendingPickTarget by remember { mutableStateOf(WallpaperTarget.LOCK) }
    var cropPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var rootW by remember { mutableFloatStateOf(1f) }
    var rootH by remember { mutableFloatStateOf(1f) }

    var rawLockBmp by remember { mutableStateOf<Bitmap?>(null) }
    var rawHomeBmp by remember { mutableStateOf<Bitmap?>(null) }
    var lockWallImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var homeWallImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var widgetBlurredImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var ccTileBlurredImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var ccWallBlurredImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var todayWallBlurredImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var depthCutoutImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var lockClockBlurredImage by remember { mutableStateOf<ImageBitmap?>(null) }

    val updateState: (LockCustomState) -> Unit = { next ->
        lockState = next
        LauncherPrefs.save(context, next)
    }

    val globalWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { WallpaperStore.decodePreviewBitmap(context, uri) }
                if (decoded != null) cropPreviewBitmap = decoded
            }
        }
    }

    val requestPickWallpaper: (WallpaperTarget) -> Unit = { target ->
        pendingPickTarget = target
        globalWallpaperPicker.launch("image/*")
    }

    LaunchedEffect(lockState.lockWallpaperVersion, lockState.wallpaperVersion) {
        val loaded = withContext(Dispatchers.IO) { WallpaperStore.loadLockWallpaperBitmap(context) }
        rawLockBmp = loaded
        lockWallImage = loaded?.asImageBitmap()
    }

    LaunchedEffect(lockState.homeWallpaperVersion, lockState.wallpaperVersion) {
        val loaded = withContext(Dispatchers.IO) { WallpaperStore.loadHomeWallpaperBitmap(context) }
        rawHomeBmp = loaded
        homeWallImage = loaded?.asImageBitmap()
    }

    // Debounced blur bitmap generation -> silky smooth slider dragging & zero frame drops!
    LaunchedEffect(rawHomeBmp, lockState.widgetBlurDp.toInt()) {
        val src = rawHomeBmp
        if (src == null || lockState.widgetBlurDp <= 0.5f) {
            widgetBlurredImage = null
            return@LaunchedEffect
        }
        delay(80L)
        widgetBlurredImage = withContext(Dispatchers.Default) {
            WallpaperStore.createBlurredBitmap(src, lockState.widgetBlurDp).asImageBitmap()
        }
    }

    LaunchedEffect(rawHomeBmp, lockState.ccTileBlurDp.toInt()) {
        val src = rawHomeBmp
        if (src == null || lockState.ccTileBlurDp <= 0.5f) {
            ccTileBlurredImage = null
            return@LaunchedEffect
        }
        delay(80L)
        ccTileBlurredImage = withContext(Dispatchers.Default) {
            WallpaperStore.createBlurredBitmap(src, lockState.ccTileBlurDp).asImageBitmap()
        }
    }

    // Dedicated Quick Center Behind-Wallpaper Blur bitmap!
    LaunchedEffect(rawHomeBmp, lockState.ccWallpaperBlurDp.toInt()) {
        val src = rawHomeBmp
        if (src == null || lockState.ccWallpaperBlurDp <= 0.5f) {
            ccWallBlurredImage = null
            return@LaunchedEffect
        }
        delay(80L)
        ccWallBlurredImage = withContext(Dispatchers.Default) {
            WallpaperStore.createBlurredBitmap(src, lockState.ccWallpaperBlurDp).asImageBitmap()
        }
    }

    // Dedicated Widgets/Overlay Behind-Wallpaper Blur bitmap!
    LaunchedEffect(rawHomeBmp, lockState.todayBgBlurDp.toInt()) {
        val src = rawHomeBmp
        if (src == null || lockState.todayBgBlurDp <= 0.5f) {
            todayWallBlurredImage = null
            return@LaunchedEffect
        }
        delay(80L)
        todayWallBlurredImage = withContext(Dispatchers.Default) {
            WallpaperStore.createBlurredBitmap(src, lockState.todayBgBlurDp).asImageBitmap()
        }
    }

    LaunchedEffect(rawLockBmp, lockState.clockBehindBlurDp.toInt(), (lockState.clockFrostedAmount * 20).toInt()) {
        val src = rawLockBmp
        if (src == null || lockState.clockBehindBlurDp <= 0.5f) {
            lockClockBlurredImage = null
            return@LaunchedEffect
        }
        delay(80L)
        lockClockBlurredImage = withContext(Dispatchers.Default) {
            WallpaperStore.createBlurredBitmap(src, lockState.clockBehindBlurDp).asImageBitmap()
        }
    }

    LaunchedEffect(rawLockBmp, lockState.lockWallpaperVersion, lockState.depthEffectEnabled, (lockState.depthSensitivity * 20).toInt()) {
        if (!lockState.depthEffectEnabled) {
            depthCutoutImage = null
            return@LaunchedEffect
        }
        depthCutoutImage = withContext(Dispatchers.Default) {
            val custom = WallpaperStore.loadCustomCutoutBitmap(context)
            if (custom != null) custom.asImageBitmap()
            else rawLockBmp?.let { WallpaperStore.createBestDepthCutout(it, lockState.depthSensitivity).asImageBitmap() }
        }
    }

    val appsRefreshTick = LockScreenBus.appsRefreshTrigger.intValue
    LaunchedEffect(appsRefreshTick) {
        apps = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val mainIntent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
                pm.queryIntentActivities(mainIntent, 0)
                    .filter { it.activityInfo.packageName != context.packageName }
                    .sortedBy { it.loadLabel(pm).toString().lowercase() }
                    .mapNotNull { ri ->
                        runCatching {
                            val label = ri.loadLabel(pm).toString()
                            val pkg = ri.activityInfo.packageName
                            val flags = ri.activityInfo.applicationInfo.flags
                            val removable = (flags and ApplicationInfo.FLAG_SYSTEM) == 0 || (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                            HomeAppItem(label, pkg, ri.loadIcon(pm).toBitmap128(), classifyIosCategory(ri, label, pkg), removable)
                        }.getOrNull()
                    }
            }.getOrDefault(emptyList())
        }
    }

    val ccVisible by remember {
        derivedStateOf { ccAnim.value > 0.005f || ccOverscroll.value != 0f }
    }

    val modalBlurAlphaState = animateFloatAsState(
        targetValue = if (!showLock && !showSettings && homeOverlayOrWidgetOpen && lockState.todayBgBlurDp > 0.5f) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMediumLow),
        label = "todayBlurAlpha"
    )

    // Quantize behind-icon blur in 3dp steps during Quick Center pull -> 3x fewer Skia shader rebuilds!
    val liveHomeIconBlurDp by remember(lockState.ccIconBlurDp) {
        derivedStateOf {
            val p = ccAnim.value.coerceIn(0f, 1f)
            if (p <= 0.02f || lockState.ccIconBlurDp <= 0.5f) 0f
            else ((lockState.ccIconBlurDp * p) / 3f).roundToInt() * 3f
        }
    }

    // System window blur fallback ONLY when user has no custom Home wallpaper (zero root recomposition!)
    LaunchedEffect(showLock, showSettings, homeWallImage != null, lockState.todayBgBlurDp.toInt(), lockState.ccWallpaperBlurDp.toInt()) {
        val activity = context as? Activity ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        if (showLock || showSettings || homeWallImage != null) {
            runCatching {
                activity.window.setBackgroundBlurRadius(0)
                activity.window.attributes = activity.window.attributes.apply { blurBehindRadius = 0 }
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
            return@LaunchedEffect
        }
        snapshotFlow {
            val ccP = ccAnim.value.coerceIn(0f, 1f)
            val tP = maxOf(todaySwipeState.floatValue, modalBlurAlphaState.value).coerceIn(0f, 1f)
            val dp = when {
                ccP > 0.01f -> lockState.ccWallpaperBlurDp * ccP
                tP > 0.01f -> lockState.todayBgBlurDp * tP
                else -> 0f
            }.coerceIn(0f, 80f)
            (dp / 3f).roundToInt() * 3
        }.collect { qDp ->
            runCatching {
                val px = (qDp * context.resources.displayMetrics.density).toInt().coerceIn(0, 150)
                if (px > 0) {
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    activity.window.setBackgroundBlurRadius(px)
                    activity.window.attributes = activity.window.attributes.apply { blurBehindRadius = px }
                } else {
                    activity.window.setBackgroundBlurRadius(0)
                    activity.window.attributes = activity.window.attributes.apply { blurBehindRadius = 0 }
                    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
    }

    val backdropData = remember(homeWallImage, lockWallImage, widgetBlurredImage, ccTileBlurredImage, lockClockBlurredImage, rootW, rootH, rawLockBmp) {
        BackdropBlurData(homeWallImage, lockWallImage, widgetBlurredImage, ccTileBlurredImage, lockClockBlurredImage, rootW, rootH
        )
    }


    // Hide bottom system navigation bar on Lock Screen so swipe-up unlocks instead of opening One UI Recents
    LaunchedEffect(showLock) {
        val act = context as? Activity ?: return@LaunchedEffect
        runCatching {
            val ctrl = WindowCompat.getInsetsController(act.window, act.window.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showLock) {
                ctrl.hide(WindowInsetsCompat.Type.navigationBars())
            } else {
                ctrl.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }

    // Sync custom Home & Lock wallpapers to Android system WallpaperManager so One UI wallpaper never flashes in Recents
    LaunchedEffect(homeWallImage, rawLockBmp, lockState.homeWallpaperVersion, lockState.lockWallpaperVersion) {
        withContext(Dispatchers.IO) {
            homeWallImage?.let { hw ->
                syncSystemWallpaperIfNeeded(
                    context = context,
                    bmp = hw.asAndroidBitmap(),
                    version = lockState.homeWallpaperVersion,
                    flag = WallpaperManager.FLAG_SYSTEM,
                    prefKey = "synced_home_wall_v1"
                )
            }
            val lockBmp = rawLockBmp ?: homeWallImage?.asAndroidBitmap()
            if (lockBmp != null) {
                syncSystemWallpaperIfNeeded(
                    context = context,
                    bmp = lockBmp,
                    version = lockState.lockWallpaperVersion,
                    flag = WallpaperManager.FLAG_LOCK,
                    prefKey = "synced_lock_wall_v1"
                )
            }
        }
    }

    val _voidCtx = LocalContext.current
    val _voidState = VoidThemeBus.state.value
    LaunchedEffect(Unit) { VoidThemeBus.ensureLoaded(_voidCtx) }
    val _voidTilt by rememberSpatialTiltOffset(
        enabled = _voidState.enabled && _voidState.wallpaperMode != VoidWallpaperMode.SYSTEM,
        strength = _voidState.spatialTiltStrength
    )
    CompositionLocalProvider(
        LocalVoidDesign provides _voidState,
        LocalWaterdropIntensity provides lockState.waterdropIntensity,
        LocalWaterdropRefraction provides lockState.waterdropRefraction,
        LocalWaterdropStrength provides lockState.waterdropStrength,
        LocalLiquidDistortion provides lockState.liquidDistortionStrength,
        LocalLiquidNoiseFreq provides lockState.liquidNoiseFreq,
        LocalLiquidInnerGlow provides lockState.liquidInnerGlow,
        LocalWallpaperBrightness provides lockState.wallpaperBrightness,
        LocalIconBrightness provides lockState.iconBrightness,
        LocalWidgetBlurDp provides lockState.widgetBlurDp,
        LocalBackdropBlur provides backdropData
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    rootW = coords.size.width.toFloat().coerceAtLeast(1f)
                    rootH = coords.size.height.toFloat().coerceAtLeast(1f)
                }
        ) {
            // Isolated GPU-only Wallpaper & Pre-Blurred Layers (ZERO recompositions while swiping!)
            HomeWallpaperBackdropLayer(
                homeWallImage = homeWallImage,
                todayWallBlurredImage = todayWallBlurredImage,
                ccWallBlurredImage = ccWallBlurredImage,
                todayBlurEnabled = !showLock && !showSettings && lockState.todayBgBlurDp > 0.5f,
                ccBlurEnabled = !showLock && !showSettings && lockState.ccWallpaperBlurDp > 0.5f,
                todayAlphaProvider = { maxOf(todaySwipeState.floatValue, modalBlurAlphaState.value) },
                ccProgressProvider = { ccAnim.value.coerceIn(0f, 1f) }
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (!showLock) {
                            val a = (lockState.wallpaperDimAlpha + 0.14f * ccAnim.value.coerceIn(0f, 1f)).coerceIn(0f, 0.72f)
                            if (a > 0.005f) drawRect(Color.Black.copy(alpha = a))
                        }
                    }
            ) {
                AnimatedVisibility(
                    visible = !showLock && !showSettings,
                    enter = fadeIn(tween(220)) + scaleIn(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow * lockState.animationSpeed),
                        initialScale = 0.94f
                    ),
                    exit = fadeOut(tween(150))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // REAL Behind-Icons Blur when Quick Center is open; 0% GPU cost when closed!
                            .conditionalBlur(liveHomeIconBlurDp)
                            .graphicsLayer {
                                val p = ccAnim.value.coerceIn(0f, 1f)
                                if (p > 0.005f) {
                                    val s = 1f - 0.025f * p
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                            .pointerInput(homeOverlayOrWidgetOpen, openDistPx, swipeSens) {
                                if (homeOverlayOrWidgetOpen) return@pointerInput
                                val topZonePx = 175.dp.toPx()
                                val triggerPx = (34.dp / swipeSens).coerceIn(12.dp, 46.dp).toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    if (ccAnim.value > 0.05f) return@awaitEachGesture
                                    val startX = down.position.x
                                    val startY = down.position.y
                                    if (startY > topZonePx) return@awaitEachGesture

                                    val isRightCcZone = startX >= size.width * 0.52f
                                    var draggingCc = false

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (draggingCc) {
                                                val shouldOpen = ccAnim.value > (0.24f / swipeSens).coerceIn(0.08f, 0.34f)
                                                scope.launch { ccOverscroll.animateTo(0f, spring(0.58f, Spring.StiffnessMediumLow)) }
                                                scope.launch { ccAnim.animateTo(if (shouldOpen) 1f else 0f, spring(0.82f, Spring.StiffnessMediumLow)) }
                                            }
                                            break
                                        }
                                        val dx = change.position.x - startX
                                        val dy = change.position.y - startY
                                        if (!draggingCc) {
                                            if (abs(dx) > 24f && abs(dx) > abs(dy)) break
                                            if (isRightCcZone && dy > (12f / swipeSens).coerceIn(5f, 20f) && dy > abs(dx) * 1.12f) {
                                                draggingCc = true
                                            } else if (!isRightCcZone && dy > (triggerPx * 2.1f).coerceAtLeast(52.dp.toPx()) && dy > abs(dx) * 2.55f) {
                                                change.consume()
                                                if (startX <= size.width * 0.30f) {
                                                    showLock = true
                                                } else if (System.currentTimeMillis() - lastUnlockMs > 600L) {
                                                    searchTrigger++
                                                }
                                                break
                                            }
                                        }
                                        if (draggingCc) {
                                            change.consume()
                                            val prog = (dy / openDistPx).coerceIn(0f, 1f)
                                            val over = if (dy > openDistPx) rubberBandOffset(dy - openDistPx, 95f) else 0f
                                            scope.launch { ccAnim.snapTo(prog) }
                                            scope.launch { ccOverscroll.snapTo(over) }
                                        }
                                    }
                                }
                            }
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                if (_voidState.enabled && _voidState.wallpaperMode == VoidWallpaperMode.PRISM) {
                    VoidPrismWallpaperBackground(
                        tiltOffset = _voidTilt,
                        speed = _voidState.prismSpeed,
                        intensity = _voidState.prismIntensity
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (_voidState.enabled && _voidState.wallpaperMode == VoidWallpaperMode.SPATIAL) {
                                translationX = _voidTilt.x * 16f
                                translationY = _voidTilt.y * 12f
                            }
                        }
                ) {
                    HomeScreenView(
                            apps = apps,
                            lockState = lockState,
                            onUpdateLockState = updateState,
                            onOpenLockScreen = { showLock = true },
                            onOpenControlCenter = { scope.launch { ccAnim.animateTo(1f, spring(0.82f, Spring.StiffnessMediumLow)) } },
                            onOpenSettings = { showSettings = true },
                            onBackdropBlurRequested = { homeOverlayOrWidgetOpen = it },
                            onTodaySwipeBlurProgress = { todaySwipeState.floatValue = it },
                            searchTrigger = searchTrigger,
                            homePressTrigger = homePressTrigger
                        )
                }
            }
                        if (ccVisible) {
                            Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                                awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }
                            })
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showLock && !showSettings,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    TallClockLockView(
                        lockState = lockState,
                        lockWallpaperBitmap = lockWallImage ?: homeWallImage,
                        lockClockBlurredBitmap = lockClockBlurredImage,
                        depthSubjectBitmap = depthCutoutImage,
                        onUpdateLockState = updateState,
                        onRequestPickWallpaper = requestPickWallpaper,
                        onUnlockProgressChanged = { lockUnlockProgress = it },
                        torchOn = torchOn,
                        onToggleTorch = { val next = !torchOn; if (toggleTorchSafe(context, next)) torchOn = next },
                        onOpenCalc = { runCatching { context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                        onOpenTimer = { runCatching { context.startActivity(Intent(android.provider.AlarmClock.ACTION_SET_TIMER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                        onUnlock = { showLock = false }
                    )
                }

                if (ccVisible && !showSettings) {
                    ControlCenterView(
                        lockState = lockState,
                        onUpdateLockState = updateState,
                        torchOn = torchOn,
                        onToggleTorch = { val next = !torchOn; if (toggleTorchSafe(context, next)) torchOn = next },
                        progress = ccAnim.value.coerceIn(0f, 1f),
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
                            val keepOpen = ccAnim.value > (1f - (0.26f / swipeSens).coerceIn(0.10f, 0.32f))
                            scope.launch { ccOverscroll.animateTo(0f, spring(0.56f, Spring.StiffnessMediumLow)) }
                            scope.launch { ccAnim.animateTo(if (keepOpen) 1f else 0f, spring(0.84f, Spring.StiffnessMediumLow)) }
                        },
                        onOpenSettings = { showSettings = true },
                        onDismiss = {
                            scope.launch { ccOverscroll.snapTo(0f) }
                            scope.launch { ccAnim.animateTo(0f, spring(0.86f, Spring.StiffnessMediumLow)) }
                        }
                    )
                }

                AnimatedVisibility(
                    visible = showSettings,
                    enter = fadeIn(tween(200)) + scaleIn(spring(0.86f, Spring.StiffnessMediumLow), initialScale = 0.96f),
                    exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.96f)
                ) {
                    LauncherSettingsScreen(
                        apps = apps,
                        lockState = lockState,
                        depthSubjectBitmap = depthCutoutImage,
                        onUpdateLockState = updateState,
                        onRequestPickWallpaper = requestPickWallpaper,
                        onOpenLockScreen = { showLock = true },
                        onOpenControlCenter = { scope.launch { ccAnim.animateTo(1f, spring(0.82f, Spring.StiffnessMediumLow)) } },
                        onClose = { showSettings = false }
                    )
                }

                cropPreviewBitmap?.let { bmp ->
                    WallpaperCropDialog(
                        sourceBitmap = bmp,
                        initialTarget = pendingPickTarget,
                        lockState = lockState,
                        onCancel = { cropPreviewBitmap = null },
                        onConfirm = { cropped, target ->
                            cropPreviewBitmap = null
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    WallpaperStore.saveCroppedWallpaper(context, cropped, target)
                                }
                                if (ok) {
                                    val next = when (target) {
                                        WallpaperTarget.LOCK -> lockState.copy(depthEffectEnabled = true, lockWallpaperVersion = lockState.lockWallpaperVersion + 1)
                                        WallpaperTarget.HOME -> lockState.copy(homeWallpaperVersion = lockState.homeWallpaperVersion + 1)
                                        WallpaperTarget.BOTH -> lockState.copy(
                                            depthEffectEnabled = true,
                                            lockWallpaperVersion = lockState.lockWallpaperVersion + 1,
                                            homeWallpaperVersion = lockState.homeWallpaperVersion + 1
                                        )
                                    }
                                    updateState(next)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun classifyIosCategory(ri: ResolveInfo, label: String, pkg: String): String {
    val s = "${label.lowercase()} ${pkg.lowercase()}"
    return when {
        listOf("whatsapp", "instagram", "facebook", "telegram", "snapchat", "messenger", "twitter", "discord", "dialer", "phone", "contacts", "messaging", "sms", "call", "meet", "zoom", "truecaller").any { s.contains(it) } -> "Social"
        listOf("chatgpt", "openai", "claude", "anthropic", "gemini", "bard", "gmail", "mail", "drive", "docs", "sheets", "calendar", "digilocker", "scanner", "notes", "keep", "office", "pdf", "notion", "todo").any { s.contains(it) } -> "AI & Productivity"
        listOf("youtube", "spotify", "music", "photos", "gallery", "camera", "pinterest", "netflix", "hotstar", "prime", "video", "player", "recorder", "audio", "diskwala", "mxplayer", "vlc").any { s.contains(it) } -> "Entertainment"
        listOf("chrome", "browser", "firefox", "opera", "brave", "googlequicksearchbox", "bhaskar", "news", "reddit", "quora", "wikipedia").any { s.contains(it) } -> "Browsers & News"
        listOf("vending", "play store", "galaxyapps", "store", "amazon", "flipkart", "myntra", "meesho", "swiggy", "zomato", "paytm", "phonepe", "gpay", "paisa", "bank", "upi", "shop").any { s.contains(it) } -> "Shopping & Finance"
        listOf("clock", "calc", "settings", "files", "myfiles", "zip", "termux", "controlcenter", "finelock", "goodlock", "launcher", "glass", "maps", "find", "easyshare", "share", "backup", "cleaner", "weather", "compass", "apk").any { s.contains(it) } -> "Utilities"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
            when (ri.activityInfo.applicationInfo.category) {
                ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "AI & Productivity"
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> "Entertainment"
                ApplicationInfo.CATEGORY_NEWS -> "Browsers & News"
                ApplicationInfo.CATEGORY_GAME -> "Games"
                ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_ACCESSIBILITY -> "Utilities"
                else -> "Other"
            }
        }
        else -> "Other"
    }
}

private fun Drawable.toBitmap128(): ImageBitmap {
    val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && this is AdaptiveIconDrawable) {
        val bg = background?.constantState?.newDrawable()?.mutate() ?: background
        val fg = foreground?.constantState?.newDrawable()?.mutate() ?: foreground
        if (bg != null) {
            bg.setBounds(-30, -30, 158, 158)
            bg.draw(canvas)
        } else {
            canvas.drawColor(android.graphics.Color.WHITE)
        }
        fg?.let {
            it.setBounds(-30, -30, 158, 158)
            it.draw(canvas)
        }
    } else {
        setBounds(0, 0, 128, 128)
        draw(canvas)
    }
    return bmp.asImageBitmap()
}

@Composable
private fun HomeWallpaperBackdropLayer(
    homeWallImage: ImageBitmap?,
    todayWallBlurredImage: ImageBitmap?,
    ccWallBlurredImage: ImageBitmap?,
    todayBlurEnabled: Boolean,
    ccBlurEnabled: Boolean,
    todayAlphaProvider: () -> Float,
    ccProgressProvider: () -> Float
) {
    if (homeWallImage == null) return
    val showToday by remember(todayBlurEnabled) {
        derivedStateOf { todayBlurEnabled && todayAlphaProvider() > 0.005f }
    }
    val showCc by remember(ccBlurEnabled) {
        derivedStateOf { ccBlurEnabled && ccProgressProvider() > 0.005f }
    }

    val wallFilter = rememberVividBrightnessFilter(LocalWallpaperBrightness.current, 1.12f)
    Image(
        bitmap = homeWallImage,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = wallFilter,
        modifier = Modifier.fillMaxSize()
    )
    if (todayWallBlurredImage != null && showToday) {
        Image(
            bitmap = todayWallBlurredImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = wallFilter,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = todayAlphaProvider().coerceIn(0f, 1f)
            }
        )
    }
    if (ccWallBlurredImage != null && showCc) {
        Image(
            bitmap = ccWallBlurredImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = wallFilter,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = ccProgressProvider().coerceIn(0f, 1f)
            }
        )
    }
}

private fun syncSystemWallpaperIfNeeded(
    context: Context,
    bmp: android.graphics.Bitmap,
    version: Int,
    flag: Int,
    prefKey: String
) {
    val prefs = context.getSharedPreferences("ios26_wall_sync", Context.MODE_PRIVATE)
    val sig = "${version}_${bmp.width}x${bmp.height}"
    if (prefs.getString(prefKey, null) == sig) return
    runCatching {
        val wm = WallpaperManager.getInstance(context.applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            wm.setBitmap(bmp, null, true, flag)
        } else if (flag == WallpaperManager.FLAG_SYSTEM) {
            wm.setBitmap(bmp)
        }
        prefs.edit().putString(prefKey, sig).apply()
    }
}
