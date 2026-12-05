package com.vanraj.ios26
import android.service.notification.NotificationListenerService
import android.content.ComponentName

import android.app.Activity
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class LockNotificationItem(
    val key: String,
    val pkg: String,
    val appName: String,
    val title: String,
    val text: String,
    val timeText: String,
    val postTime: Long,
    val icon: ImageBitmap?,
    val contentIntent: PendingIntent?
)

object LockNotificationStore {
    private val uiHandler = Handler(Looper.getMainLooper())
    val notifications = mutableStateListOf<LockNotificationItem>()
    val listenerConnected = mutableStateOf(false)
    var onDismissKey: ((String) -> Unit)? = null
    var onRefreshRequested: (() -> Unit)? = null

    fun isAccessGranted(context: Context): Boolean = runCatching {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        enabled.contains(context.packageName)
    }.getOrDefault(false)

    fun requestRefresh(context: Context) {
        if (onRefreshRequested != null) {
            runCatching { onRefreshRequested?.invoke() }
        } else if (isAccessGranted(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(context.applicationContext, IosMediaListenerService::class.java)
                )
            }
        }
    }

    fun sendTestNotification(context: Context) {
        val fmt = SimpleDateFormat("h:mm", Locale.getDefault())
        val item = LockNotificationItem(
            key = "ios26_local_test_${System.currentTimeMillis()}",
            pkg = context.packageName,
            appName = "Messages",
            title = "Test Notification",
            text = "Lock Screen Notification Widget is working!",
            timeText = fmt.format(Date()),
            postTime = System.currentTimeMillis(),
            icon = null,
            contentIntent = null
        )
        uiHandler.post {
            notifications.removeAll { it.key.startsWith("ios26_local_test_") }
            notifications.add(0, item)
        }
    }

    fun syncFromService(context: Context, active: Array<StatusBarNotification>?) {
        val pm = context.packageManager
        val fmt = SimpleDateFormat("h:mm", Locale.getDefault())
        val seen = HashSet<String>()
        val items = (active ?: emptyArray())
            .sortedByDescending { it.postTime }
            .mapNotNull { sbn ->
                val n = sbn.notification ?: return@mapNotNull null
                if (sbn.packageName == context.packageName && sbn.tag != "ios26_test") return@mapNotNull null
                if (sbn.isOngoing && (n.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return@mapNotNull null
                val ex = n.extras
                val title = ex?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
                val textLines = ex?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                val lastLine = textLines?.lastOrNull()?.toString().orEmpty().trim()
                val subText = ex?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty().trim()
                val body = (ex?.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex?.getCharSequence(Notification.EXTRA_TEXT))
                    ?.toString().orEmpty().trim()
                    .ifEmpty { lastLine }
                    .ifEmpty { subText }
                    .ifEmpty { n.tickerText?.toString().orEmpty().trim() }
                if (title.isEmpty() && body.isEmpty()) return@mapNotNull null

                val dedupKey = "${sbn.packageName}|$title|$body"
                if (!seen.add(dedupKey)) return@mapNotNull null

                val appName = runCatching {
                    val ai = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(sbn.packageName.substringAfterLast('.'))
                val iconBmp = runCatching {
                    val d = pm.getApplicationIcon(sbn.packageName)
                    val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
                    val cv = Canvas(bmp)
                    d.setBounds(0, 0, 72, 72)
                    d.draw(cv)
                    bmp.asImageBitmap()
                }.getOrNull()

                LockNotificationItem(
                    key = sbn.key,
                    pkg = sbn.packageName,
                    appName = appName,
                    title = if (title.isNotEmpty()) title else appName,
                    text = body,
                    timeText = fmt.format(Date(sbn.postTime)),
                    postTime = sbn.postTime,
                    icon = iconBmp,
                    contentIntent = n.contentIntent
                )
            }
            .take(8)

        uiHandler.post {
            listenerConnected.value = true
            val localTests = notifications.filter { it.key.startsWith("ios26_local_test_") }
            notifications.clear()
            notifications.addAll(items)
            if (items.isEmpty() && localTests.isNotEmpty()) {
                notifications.addAll(localTests)
            }
        }
    }

    fun dismiss(key: String) {
        uiHandler.post {
            notifications.removeAll { it.key == key }
        }
        if (!key.startsWith("ios26_local_test_")) {
            onDismissKey?.invoke(key)
        }
    }
}

object LockScreenBus {
    val lockTrigger = mutableIntStateOf(0)
    val unlockTrigger = mutableIntStateOf(0)
    val homeTrigger = mutableIntStateOf(0)
    val settingsTrigger = mutableIntStateOf(0)
    val appsRefreshTrigger = mutableIntStateOf(0)

    @Volatile var activityForeground = false
    @Volatile var overlayActive = false
    @Volatile var onVisibilityStateChanged: (() -> Unit)? = null

    fun setLauncherForeground(fg: Boolean) {
        activityForeground = fg
        onVisibilityStateChanged?.invoke()
    }

    fun markOverlayActive(active: Boolean) {
        overlayActive = active
        onVisibilityStateChanged?.invoke()
    }

    fun armLockScreen() { lockTrigger.intValue++ }
    fun dismissLockScreen() { unlockTrigger.intValue++ }
    fun goHome() { homeTrigger.intValue++ }
    fun openSettings() { settingsTrigger.intValue++ }
    fun refreshApps() { appsRefreshTrigger.intValue++ }
}

fun requestSystemUnlock(context: Context, onUnlocked: () -> Unit) {
    val activity = context as? Activity
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    if (activity != null && km != null && km.isKeyguardLocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        km.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { activity.runOnUiThread { onUnlocked() } }
            override fun onDismissCancelled() {}
            override fun onDismissError() { activity.runOnUiThread { onUnlocked() } }
        })
    } else {
        onUnlocked()
    }
}

class IosLockScreenService : Service() {
    companion object {
        private const val CHANNEL_ID = "ios26_lockscreen_channel"
        private const val NOTIF_ID = 2601

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, IosLockScreenService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, IosLockScreenService::class.java)) }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var edgeView: View? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_SCREEN_OFF -> {
                    val prefs = LauncherPrefs.load(context)
                    if (!prefs.enableRealLockScreen) return
                    LockScreenBus.armLockScreen()
                    val lockIntent = Intent(context, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                        )
                        putExtra("extra_show_lock", true)
                    }
                    if (!LockScreenBus.activityForeground) {
                        mainHandler.postDelayed({
                            runCatching { context.startActivity(lockIntent) }
                        }, 180L)
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    LockScreenBus.dismissLockScreen()
                    refreshEdgeTrigger()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        startForegroundSafe()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(screenReceiver, filter)
            }
        }
        LockScreenBus.onVisibilityStateChanged = { refreshEdgeTrigger() }
        refreshEdgeTrigger()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        refreshEdgeTrigger()
        return START_STICKY
    }

    private fun refreshEdgeTrigger() {
        mainHandler.post {
            val prefs = LauncherPrefs.load(this)
            val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
            val shouldShow = prefs.globalCcOverlayEnabled && canDraw && !LockScreenBus.activityForeground && !LockScreenBus.overlayActive

            if (!shouldShow) {
                edgeView?.visibility = View.GONE
                return@post
            }

            if (edgeView == null) {
                attachTopRightEdgeStrip()
            } else {
                edgeView?.visibility = View.VISIBLE
            }
        }
    }

    private fun attachTopRightEdgeStrip() {
        runCatching {
            val dm = resources.displayMetrics
            val stripW = (dm.widthPixels * 0.36f).toInt().coerceAtLeast(120)
            val stripH = (26f * dm.density).toInt().coerceAtLeast(48)

            val view = View(this)
            var startX = 0f
            var startY = 0f
            var triggered = false

            view.setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = ev.rawX
                        startY = ev.rawY
                        triggered = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!triggered) {
                            val prefs = LauncherPrefs.load(this)
                            val sens = prefs.swipeSensitivity.coerceIn(0.5f, 2.5f)
                            val downThresh = (28f / sens).coerceIn(10f, 48f) * dm.density
                            val dx = ev.rawX - startX
                            val dy = ev.rawY - startY
                            if (dy > downThresh && dy > abs(dx) * 1.10f) {
                                triggered = true
                                launchGlobalControlCenter()
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        triggered = false
                        true
                    }
                    else -> false
                }
            }

            val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val lp = WindowManager.LayoutParams(
                stripW,
                stripH,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = 0
                y = 0
            }

            wm?.addView(view, lp)
            edgeView = view
        }
    }

    private fun launchGlobalControlCenter() {
        runCatching {
            val intent = Intent(this, ControlCenterOverlayActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
            startActivity(intent)
        }
    }

    private fun startForegroundSafe() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(CHANNEL_ID, "iOS 26 Lock Screen & Quick Center", NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
            }
            nm?.createNotificationChannel(ch)
        }
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("iOS 26 Active")
                .setContentText("Lock Screen & Global Quick Center ready")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("iOS 26 Active")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setOngoing(true)
                .build()
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notif, 1073741824)
            } else {
                startForeground(NOTIF_ID, notif)
            }
        }
    }

    override fun onDestroy() {
        LockScreenBus.onVisibilityStateChanged = null
        mainHandler.post {
            edgeView?.let { v -> runCatching { wm?.removeView(v) } }
            edgeView = null
        }
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
