package com.vanraj.ios26

import android.app.Activity
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Immutable
data class LiveSystemStates(
    val wifiOn: Boolean = false,
    val mobileDataOn: Boolean = false,
    val bluetoothOn: Boolean = false,
    val airplaneOn: Boolean = false,
    val hotspotOn: Boolean = false,
    val autoRotateOn: Boolean = false,
    val dndOn: Boolean = false,
    val silentOn: Boolean = false,
    val autoBrightnessOn: Boolean = false,
    val brightness: Float = 0.5f,
    val volume: Float = 0.5f
)

object SystemToggleController {
    fun readAllStates(context: Context): LiveSystemStates {
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiOn = runCatching { wifiMgr?.isWifiEnabled == true }.getOrDefault(false)

        val hotspotOn = runCatching {
            val mState = wifiMgr?.javaClass?.getMethod("getWifiApState")
            val state = (mState?.invoke(wifiMgr) as? Int) ?: -1
            if (state >= 0) state == 13
            else {
                val mEnabled = wifiMgr?.javaClass?.getMethod("isWifiApEnabled")
                (mEnabled?.invoke(wifiMgr) as? Boolean) == true
            }
        }.getOrDefault(false)

        val airplaneOn = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)

        val mobileDataOn = runCatching {
            Settings.Global.getInt(context.contentResolver, "mobile_data", 0) != 0
        }.getOrDefault(false)

        val btOn = runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled == true
        }.getOrDefault(false)

        val autoRotateOn = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) != 0
        }.getOrDefault(false)

        val dndOn = runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val f = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        }.getOrDefault(false)

        val silentOn = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL
        }.getOrDefault(false)

        val autoBrightnessOn = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)

        val brightness = runCatching {
            val fVal = runCatching {
                Settings.System.getFloat(context.contentResolver, "screen_brightness_float", -1f)
            }.getOrDefault(-1f)
            if (fVal in 0f..1f) {
                fVal.coerceIn(0.01f, 1f)
            } else {
                (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f)
                    .coerceIn(0.01f, 1f)
            }
        }.getOrDefault(0.5f)

        val volume = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val maxV = (am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
            val curV = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 7
            (curV.toFloat() / maxV.toFloat()).coerceIn(0f, 1f)
        }.getOrDefault(0.5f)

        return LiveSystemStates(
            wifiOn = wifiOn,
            mobileDataOn = mobileDataOn,
            bluetoothOn = btOn,
            airplaneOn = airplaneOn,
            hotspotOn = hotspotOn,
            autoRotateOn = autoRotateOn,
            dndOn = dndOn,
            silentOn = silentOn,
            autoBrightnessOn = autoBrightnessOn,
            brightness = brightness,
            volume = volume
        )
    }

    fun openWriteSettingsPermission(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun toggleWifi(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                wm?.isWifiEnabled = !(wm?.isWifiEnabled ?: false)
            }
        }
    }

    fun toggleMobileData(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        } else {
            runCatching { context.startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun toggleBluetooth(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION", "MissingPermission")
            val ok = runCatching {
                val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                if (adapter != null) {
                    if (adapter.isEnabled) adapter.disable() else adapter.enable()
                    true
                } else false
            }.getOrDefault(false)
            if (ok) return
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun toggleAirplane(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun toggleHotspot(context: Context) {
        val launched = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName("com.android.settings", "com.android.settings.TetherSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun toggleAutoRotate(context: Context): Boolean {
        if (Settings.System.canWrite(context)) {
            val cur = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
            val next = if (cur == 0) 1 else 0
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
            return next == 1
        }
        openWriteSettingsPermission(context)
        return readAllStates(context).autoRotateOn
    }

    fun toggleDnd(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (nm.isNotificationPolicyAccessGranted) {
            val isOn = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            val next = if (isOn) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY
            nm.setInterruptionFilter(next)
            return !isOn
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        return readAllStates(context).dndOn
    }

    fun toggleSilent(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val isSilentNow = am.ringerMode != AudioManager.RINGER_MODE_NORMAL
        val ok = runCatching {
            am.ringerMode = if (isSilentNow) AudioManager.RINGER_MODE_NORMAL else AudioManager.RINGER_MODE_VIBRATE
            true
        }.getOrDefault(false)
        if (!ok) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        return am.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    fun toggleAutoBrightness(context: Context): Boolean {
        if (!Settings.System.canWrite(context)) {
            openWriteSettingsPermission(context)
            return readAllStates(context).autoBrightnessOn
        }
        val cr = context.contentResolver
        val curAuto = Settings.System.getInt(
            cr,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        val nextAuto = !curAuto
        runCatching {
            Settings.System.putInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (nextAuto) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            (context as? Activity)?.window?.let { win ->
                win.attributes = win.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
        return nextAuto
    }

    fun setBrightness(context: Context, fraction: Float): Boolean {
        val clamped = fraction.coerceIn(0.01f, 1f)
        if (!Settings.System.canWrite(context)) {
            return false
        }
        val cr = context.contentResolver
        runCatching {
            Settings.System.putInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val intVal = (clamped * 255f).roundToInt().coerceIn(1, 255)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, intVal)
            runCatching { Settings.System.putFloat(cr, "screen_brightness_float", clamped) }
            (context as? Activity)?.window?.let { win ->
                win.attributes = win.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
        return true
    }

    fun setVolume(context: Context, fraction: Float) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = (fraction.coerceIn(0f, 1f) * maxV).roundToInt().coerceIn(0, maxV)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }
}

@Composable
fun rememberLiveSystemStates(activePolling: Boolean = true): LiveSystemStates {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(LiveSystemStates()) }

    fun refreshAsync() {
        scope.launch {
            val next = withContext(Dispatchers.IO) { SystemToggleController.readAllStates(context) }
            if (next != state) state = next
        }
    }

    LaunchedEffect(Unit) { refreshAsync() }

    DisposableEffect(context) {
        val handler = Handler(Looper.getMainLooper())
        val refresh = { refreshAsync() }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) = refresh()
        }
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction("android.net.conn.CONNECTIVITY_CHANGE")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        }

        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) = refresh()
        }
        runCatching {
            val cr = context.contentResolver
            cr.registerContentObserver(Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON), false, observer)
            cr.registerContentObserver(Settings.Global.getUriFor("mobile_data"), false, observer)
            cr.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, observer)
            cr.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, observer)
            cr.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE), false, observer)
            cr.registerContentObserver(Settings.System.getUriFor("screen_brightness_float"), false, observer)
        }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }

    LaunchedEffect(activePolling) {
        while (activePolling) {
            val next = withContext(Dispatchers.IO) { SystemToggleController.readAllStates(context) }
            if (next != state) state = next
            delay(2400L)
        }
    }
    return state
}

@Composable
fun ObserveSystemTorch(onTorchChanged: (Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val currentCb by rememberUpdatedState(onTorchChanged)
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                currentCb(enabled)
            }
        }
        runCatching { cm?.registerTorchCallback(cb, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { cm?.unregisterTorchCallback(cb) } }
    }
}
