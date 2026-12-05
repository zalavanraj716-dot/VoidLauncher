package com.vanraj.voidlauncher
import androidx.compose.ui.input.pointer.pointerInput

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun VoidQuickCenter(
    config: VoidConfig,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLockScreen: () -> Unit
) {
    val context = LocalContext.current
    var brightness by remember { mutableFloatStateOf(readSysBrightness(context)) }
    var volume by remember { mutableFloatStateOf(readSysVolume(context)) }
    var torchOn by remember { mutableStateOf(false) }
    var silentOn by remember { mutableStateOf(isSilentMode(context)) }
    var rotLocked by remember { mutableStateOf(isRotationLocked(context)) }
    var wifiOn by remember { mutableStateOf(isWifiEnabled(context)) }
    var askedPerm by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable { onDismiss() }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth().clickable(enabled = false) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Void Quick Center", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoidGlassCard(modifier = Modifier.size(38.dp), cornerRadius = 19.dp, onClick = { onDismiss(); onOpenSettings() }) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Tune, "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    VoidGlassCard(modifier = Modifier.size(38.dp), cornerRadius = 19.dp, onClick = { onDismiss(); onOpenLockScreen() }) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Lock, "Lock", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    VoidGlassCard(modifier = Modifier.size(38.dp), cornerRadius = 19.dp, onClick = onDismiss) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Row 1: Connectivity 2x2 + Media 2x2
            Row(
                modifier = Modifier.fillMaxWidth().height(152.dp).clickable(enabled = false) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VoidGlassCard(modifier = Modifier.weight(1f).fillMaxHeight(), cornerRadius = 28.dp) {
                    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            QuickCircleBtn(Icons.Rounded.AirplanemodeActive, false, Color(0xFFFF9F0A)) {
                                openQuickIntent(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
                            }
                            QuickCircleBtn(Icons.Rounded.CellTower, true, Color(0xFF30D158)) {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                                else Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
                                openQuickIntent(context, intent)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            QuickCircleBtn(Icons.Rounded.Wifi, wifiOn, Color(0xFF0EA5E9)) {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI)
                                else Intent(Settings.ACTION_WIFI_SETTINGS)
                                openQuickIntent(context, intent)
                                wifiOn = isWifiEnabled(context)
                            }
                            QuickCircleBtn(Icons.Rounded.Bluetooth, false, Color(0xFF3B82F6)) {
                                openQuickIntent(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }
                        }
                    }
                }

                VoidGlassCard(modifier = Modifier.weight(1f).fillMaxHeight(), cornerRadius = 28.dp) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFFF43F5E), modifier = Modifier.size(20.dp))
                            Text("Now Playing", color = Color.White.copy(0.84f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SkipPrevious, "Prev", tint = Color.White, modifier = Modifier.size(28.dp).clickable { sendMediaBtn(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
                            Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(36.dp).clickable { sendMediaBtn(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp).clickable { sendMediaBtn(context, KeyEvent.KEYCODE_MEDIA_NEXT) })
                        }
                    }
                }
            }
            // Row 2: Left Toggles + Right Vertical Brightness & Volume Sliders
            Row(
                modifier = Modifier.fillMaxWidth().height(166.dp).clickable(enabled = false) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickToggleTile(Icons.Rounded.ScreenLockRotation, rotLocked, Color(0xFFF43F5E), Modifier.weight(1f).fillMaxHeight()) {
                            rotLocked = toggleRotationLock(context)
                        }
                        QuickToggleTile(Icons.Rounded.NotificationsOff, silentOn, Color(0xFFEF4444), Modifier.weight(1f).fillMaxHeight()) {
                            silentOn = toggleSilentMode(context)
                        }
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickToggleTile(Icons.Rounded.FlashlightOn, torchOn, Color(0xFFFACC15), Modifier.weight(1f).fillMaxHeight()) {
                            torchOn = voidToggleTorch(context, !torchOn)
                        }
                        QuickToggleTile(Icons.Rounded.CameraAlt, false, Color(0xFF38BDF8), Modifier.weight(1f).fillMaxHeight()) {
                            openQuickIntent(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                            onDismiss()
                        }
                    }
                }

                Row(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickVerticalSlider(
                        value = brightness,
                        icon = Icons.Rounded.WbSunny,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { v ->
                        brightness = v
                        if (!writeSysBrightness(context, v) && !askedPerm) {
                            askedPerm = true
                            openQuickIntent(context, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
                        }
                    }
                    QuickVerticalSlider(
                        value = volume,
                        icon = if (volume <= 0.02f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { v ->
                        volume = v
                        writeSysVolume(context, v)
                    }
                }
            }

            // Row 3: Quick System Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).clickable(enabled = false) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VoidGlassCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 22.dp,
                    onClick = { openQuickIntent(context, Intent(Settings.ACTION_SETTINGS)); onDismiss() }
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Settings, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                        Text("Phone Settings", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                VoidGlassCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 22.dp,
                    onClick = { onDismiss(); onOpenSettings() }
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Tune, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(20.dp))
                        Text("Void Settings", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCircleBtn(icon: ImageVector, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(46.dp).clip(CircleShape).background(if (active) activeColor else Color.White.copy(0.14f)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun QuickToggleTile(icon: ImageVector, active: Boolean, activeColor: Color, modifier: Modifier, onClick: () -> Unit) {
    VoidGlassCard(modifier = modifier, cornerRadius = 24.dp, onClick = onClick) {
        Box(
            modifier = Modifier.fillMaxSize().background(if (active) activeColor.copy(0.88f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = if (active && activeColor == Color(0xFFFACC15)) Color(0xFF111827) else Color.White, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun QuickVerticalSlider(value: Float, icon: ImageVector, modifier: Modifier, onChange: (Float) -> Unit) {
    val curVal by rememberUpdatedState(value)
    val curChange by rememberUpdatedState(onChange)
    VoidGlassCard(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var v = curVal
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) break
                    val dy = ch.position.y - ch.previousPosition.y
                    if (dy != 0f) {
                        ch.consume()
                        v = (v - dy / size.height.coerceAtLeast(1).toFloat()).coerceIn(0.02f, 1f)
                        curChange(v)
                    }
                }
            }
        },
        cornerRadius = 26.dp
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(value.coerceIn(0.05f, 1f))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(0.95f), Color.White.copy(0.84f))))
            )
            Icon(icon, null, tint = if (value > 0.28f) Color(0xFF111827) else Color.White, modifier = Modifier.padding(bottom = 14.dp).size(22.dp))
        }
    }
}

private fun readSysBrightness(context: Context): Float = runCatching {
    (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(0.02f, 1f)
}.getOrDefault(0.5f)

private fun writeSysBrightness(context: Context, value: Float): Boolean {
    if (!Settings.System.canWrite(context)) return false
    return runCatching {
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (value.coerceIn(0.02f, 1f) * 255f).roundToInt())
        true
    }.getOrDefault(false)
}

private fun readSysVolume(context: Context): Float = runCatching {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    (am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max).coerceIn(0f, 1f)
}.getOrDefault(0.5f)

private fun writeSysVolume(context: Context, value: Float) = runCatching {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    am.setStreamVolume(AudioManager.STREAM_MUSIC, (value.coerceIn(0f, 1f) * max).roundToInt(), 0)
}

private fun isSilentMode(context: Context): Boolean = runCatching {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    am.ringerMode != AudioManager.RINGER_MODE_NORMAL
}.getOrDefault(false)

private fun toggleSilentMode(context: Context): Boolean = runCatching {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    val next = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
    am.ringerMode = next
    next != AudioManager.RINGER_MODE_NORMAL
}.getOrElse {
    openQuickIntent(context, Intent(Settings.ACTION_SOUND_SETTINGS))
    isSilentMode(context)
}

private fun isRotationLocked(context: Context): Boolean = runCatching {
    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0
}.getOrDefault(false)

private fun toggleRotationLock(context: Context): Boolean {
    if (!Settings.System.canWrite(context)) {
        openQuickIntent(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))
        return isRotationLocked(context)
    }
    return runCatching {
        val locked = isRotationLocked(context)
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (locked) 1 else 0)
        !locked
    }.getOrDefault(false)
}

private fun isWifiEnabled(context: Context): Boolean = runCatching {
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    wm?.isWifiEnabled == true
}.getOrDefault(false)

private fun sendMediaBtn(context: Context, code: Int) = runCatching {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}

private fun openQuickIntent(context: Context, intent: Intent) = runCatching {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
