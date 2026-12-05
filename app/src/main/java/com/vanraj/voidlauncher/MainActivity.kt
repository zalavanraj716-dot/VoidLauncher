package com.vanraj.voidlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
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

    var showDrawer by remember { mutableStateOf(false) }
    var showQuickCenter by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showLock by remember { mutableStateOf(false) }

    val updateConfig: (VoidConfig) -> Unit = { updated ->
        config = updated
        VoidStorage.save(context, updated)
    }

    LaunchedEffect(homeSignal) {
        if (homeSignal > 0 && !showLock) {
            showDrawer = false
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
            showSettings -> showSettings = false
            showQuickCenter -> showQuickCenter = false
            showDrawer -> showDrawer = false
        }
    }

    val tilt = rememberVoidTilt(enabled = config.tiltEnabled)

    Box(modifier = Modifier.fillMaxSize()) {
        VoidPrismBackground(
            config = config,
            tilt = tilt
        )

        VoidHomeScreen(
            apps = apps,
            config = config,
            onConfigChange = updateConfig,
            onLaunchApp = { app -> voidLaunchApp(context, app) },
            onAppInfo = { app -> voidOpenAppInfo(context, app) },
            onUninstallApp = { app -> voidUninstallApp(context, app) },
            onOpenDrawer = { showDrawer = true },
            onOpenQuickCenter = { showQuickCenter = true },
            onOpenSettings = { showSettings = true },
            onLockScreen = { showLock = true }
        )

        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            VoidAllAppsDrawer(
                apps = apps,
                config = config,
                onConfigChange = updateConfig,
                onLaunchApp = { app ->
                    showDrawer = false
                    voidLaunchApp(context, app)
                },
                onAppInfo = { app -> voidOpenAppInfo(context, app) },
                onUninstallApp = { app -> voidUninstallApp(context, app) },
                onClose = { showDrawer = false }
            )
        }

        AnimatedVisibility(
            visible = showQuickCenter,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            VoidQuickCenter(
                config = config,
                onOpenSettings = {
                    showQuickCenter = false
                    showSettings = true
                },
                onLockScreen = {
                    showQuickCenter = false
                    showLock = true
                },
                onClose = { showQuickCenter = false }
            )
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            VoidSettingsScreen(
                config = config,
                onConfigChange = updateConfig,
                onPreviewLock = {
                    showSettings = false
                    showLock = true
                },
                onClose = { showSettings = false }
            )
        }

        AnimatedVisibility(
            visible = showLock,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            VoidLockScreen(
                config = config,
                onUnlock = { showLock = false }
            )
        }
    }
}
