package com.vanraj.voidlauncher
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val homeSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                VoidLauncherRoot(homeSignal = homeSignal.intValue)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homeSignal.intValue += 1
    }
}

@Composable
fun VoidLauncherRoot(homeSignal: Int) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(VoidStorage.load(context)) }
    var apps by remember { mutableStateOf<List<VoidAppItem>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var showQuickCenter by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showLock by remember { mutableStateOf(false) }
    var hiddenPkgs by remember { mutableStateOf(VoidVaultStorage.loadHidden(context)) }
    var lockedPkgs by remember { mutableStateOf(VoidVaultStorage.loadLocked(context)) }
    var showVault by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinMode by remember { mutableStateOf(VoidPinMode.OPEN_VAULT) }
    var pendingLockedPkg by remember { mutableStateOf<String?>(null) }
    var pinSubtitle by remember { mutableStateOf("") }

    val visibleApps = remember(apps, hiddenPkgs) { apps.filter { it.pkg !in hiddenPkgs } }

    DisposableEffect(lockedPkgs, apps) {
        voidAppLaunchInterceptor = { ctx, pkg ->
            if (pkg in lockedPkgs && VoidVaultStorage.hasPin(ctx)) {
                pendingLockedPkg = pkg
                pinSubtitle = apps.firstOrNull { it.pkg == pkg }?.name ?: ""
                pinMode = VoidPinMode.UNLOCK_APP
                showPinDialog = true
                true
            } else {
                false
            }
        }
        onDispose { voidAppLaunchInterceptor = null }
    }

    val updateConfig: (VoidConfig) -> Unit = { updated ->
        config = updated
        VoidStorage.save(context, updated)
    }

    LaunchedEffect(homeSignal) {
        if (homeSignal > 0 && !showLock) {
            showQuickCenter = false
            showSettings = false
        }
    }

    LaunchedEffect(refreshTick) {
        apps = withContext(Dispatchers.IO) { loadVoidApps(context) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTick += 1
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    BackHandler(enabled = true) {
        when {
            showLock -> Unit
            showPinDialog -> { showPinDialog = false; pendingLockedPkg = null }
            showVault -> showVault = false
            showSettings -> showSettings = false
            showQuickCenter -> showQuickCenter = false
        }
    }

    val tilt by rememberVoidTilt(
        enabled = config.spatialTilt > 0.01f,
        strength = config.spatialTilt
    )

    Box(modifier = Modifier.fillMaxSize()) {
        when (config.wallpaperStyle) {
            VoidWallpaperStyle.PRISM -> {
                VoidPrismBackground(
                    tilt = tilt,
                    speed = config.prismSpeed,
                    modifier = Modifier.fillMaxSize()
                )
            }
            VoidWallpaperStyle.SPATIAL -> {
                VoidSpatialWallpaper(
                    tilt = tilt,
                    modifier = Modifier.fillMaxSize()
                )
            }
            VoidWallpaperStyle.TRANSPARENT -> Unit
        }

        VoidHomeScreen(
            apps = visibleApps,
            config = config,
            onUpdateConfig = updateConfig,
            onOpenQuickCenter = { showQuickCenter = true },
            onOpenLockScreen = { showLock = true },
            onOpenSettings = { showSettings = true },
            homeResetTick = homeSignal
        )

        AnimatedVisibility(
            visible = showQuickCenter,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            VoidQuickCenter(
                config = config,
                onDismiss = { showQuickCenter = false },
                onOpenSettings = {
                    showQuickCenter = false
                    showSettings = true
                },
                onOpenLockScreen = {
                    showQuickCenter = false
                    showLock = true
                }
            )
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            VoidSettingsScreen(
                config = config,
                onUpdateConfig = updateConfig,
                onOpenVault = {
                    showSettings = false
                    pinSubtitle = ""
                    pinMode = if (VoidVaultStorage.hasPin(context)) VoidPinMode.OPEN_VAULT else VoidPinMode.SET_PIN
                    showPinDialog = true
                },
                onDismiss = { showSettings = false }
            )
        }


        AnimatedVisibility(
            visible = showVault,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 }
        ) {
            VoidVaultManagerScreen(
                apps = apps,
                config = config,
                hiddenPkgs = hiddenPkgs,
                lockedPkgs = lockedPkgs,
                onHiddenChange = { updated ->
                    hiddenPkgs = updated
                    VoidVaultStorage.saveHidden(context, updated)
                },
                onLockedChange = { updated ->
                    lockedPkgs = updated
                    VoidVaultStorage.saveLocked(context, updated)
                },
                onRequestChangePin = {
                    pinSubtitle = ""
                    pinMode = VoidPinMode.SET_PIN
                    showPinDialog = true
                },
                onLaunchApp = { app ->
                    showVault = false
                    voidLaunchAppDirect(context, app.pkg)
                },
                onDismiss = { showVault = false }
            )
        }

        VoidPinDialog(
            visible = showPinDialog,
            mode = pinMode,
            subtitle = pinSubtitle,
            onSuccess = {
                showPinDialog = false
                when (pinMode) {
                    VoidPinMode.SET_PIN, VoidPinMode.OPEN_VAULT -> showVault = true
                    VoidPinMode.UNLOCK_APP -> {
                        val target = pendingLockedPkg
                        pendingLockedPkg = null
                        if (target != null) voidLaunchAppDirect(context, target)
                    }
                }
            },
            onDismiss = {
                showPinDialog = false
                pendingLockedPkg = null
            }
        )

        AnimatedVisibility(
            visible = showLock,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            VoidLockScreen(
                config = config,
                tilt = tilt,
                onUnlock = { showLock = false },
                onOpenSettings = {
                    showLock = false
                    showSettings = true
                }
            )
        }
    }
}


@Composable
fun VoidSpatialWallpaper(
    tilt: Offset,
    modifier: Modifier = Modifier,
    middleContent: @Composable BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val bg = remember { VoidAssets.loadBitmap(context, "void/spatial/boyFly/bg.png", maxDim = 1440) }
    val fg = remember { VoidAssets.loadBitmap(context, "void/spatial/boyFly/boy.png", maxDim = 1440) }

    Box(modifier = modifier.fillMaxSize()) {
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                        translationX = tilt.x * 22f
                        translationY = tilt.y * 22f
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1A1F38), Color(0xFF0A0D18), Color(0xFF04050A)),
                            center = Offset(540f + tilt.x * 160f, 700f + tilt.y * 160f),
                            radius = 1600f
                        )
                    )
            )
        }

        middleContent()

        if (fg != null) {
            Image(
                bitmap = fg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                        translationX = tilt.x * 52f
                        translationY = tilt.y * 52f
                    }
            )
        }
    }
}
