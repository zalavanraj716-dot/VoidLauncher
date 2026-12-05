package com.vanraj.ios26

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class CcPopupType {
    CONNECTIVITY, MUSIC, FOCUS, AIRDROP, FLASHLIGHT, TIMER, CAMERA, DISPLAY, SOUND
}

private fun isWifiOn(context: Context): Boolean = runCatching {
    (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
}.getOrDefault(true)

private fun isBtOn(context: Context): Boolean = runCatching {
    (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled == true
}.getOrDefault(true)

private fun openSettingsAction(context: Context, action: String) {
    runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun openWirelessPanel(context: Context, wifi: Boolean) {
    val action = if (wifi) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
    } else Settings.ACTION_BLUETOOTH_SETTINGS
    openSettingsAction(context, action)
}

private fun toggleAutoRotateSafe(context: Context, lockRotation: Boolean) {
    if (Settings.System.canWrite(context)) {
        runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (lockRotation) 0 else 1)
        }
    }
}

private fun toggleSilentModeSafe(context: Context, silent: Boolean) {
    runCatching {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.ringerMode = if (silent) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
    }
}

private fun startTimerPreset(context: Context, seconds: Int, label: String) {
    runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ControlCenterView(
    lockState: LockCustomState,
    onUpdateLockState: (LockCustomState) -> Unit = {},
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    progress: Float = 1f,
    overscrollPx: Float = 0f,
    onSwipeProgressDrag: (Float) -> Unit = {},
    onSwipeProgressEnd: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val iosSemiFont = rememberIosTextFont(semiBold = true)
    val backdrop = LocalBackdropBlur.current
    val tileBlurBmp = if (lockState.ccTileBlurDp > 0.5f) backdrop.ccTileBlurred else null

    var activePopup by remember { mutableStateOf<CcPopupType?>(null) }
    var askedWritePerm by remember { mutableStateOf(false) }

    var airplaneOn by remember { mutableStateOf(false) }
    var airdropOn by remember { mutableStateOf(false) }
    var airdropMode by remember { mutableStateOf("Contacts Only") }
    var wifiOn by remember { mutableStateOf(isWifiOn(context)) }
    var cellularOn by remember { mutableStateOf(true) }
    var bluetoothOn by remember { mutableStateOf(isBtOn(context)) }
    var hotspotOn by remember { mutableStateOf(false) }
    var rotationLockOn by remember { mutableStateOf(true) }
    var silentOn by remember { mutableStateOf(false) }
    var focusOn by remember { mutableStateOf(false) }
    var activeFocusName by remember { mutableStateOf("Do Not Disturb") }
    var timerActive by remember { mutableStateOf(false) }
    var mirrorOn by remember { mutableStateOf(false) }
    var torchLevel by remember { mutableIntStateOf(3) }
    var mediaInfo by remember { mutableStateOf(RealMediaController.readState(context)) }
    var isPlaying by remember { mutableStateOf(mediaInfo.isPlaying) }
    var musicProgress by remember { mutableFloatStateOf(0f) }

    var brightness by remember { mutableFloatStateOf(SystemToggleController.readAllStates(context).brightness) }
    var autoBrightnessOn by remember { mutableStateOf(SystemToggleController.readAllStates(context).autoBrightnessOn) }
    var lastManualBrightMs by remember { mutableLongStateOf(0L) }
    var volume by remember { mutableFloatStateOf(SystemVolumeHelper.getCurrentVolume(context)) }

    val liveSys = rememberLiveSystemStates(activePolling = progress > 0.05f)
    LaunchedEffect(liveSys) {
        airplaneOn = liveSys.airplaneOn
        wifiOn = liveSys.wifiOn
        cellularOn = liveSys.mobileDataOn
        bluetoothOn = liveSys.bluetoothOn
        hotspotOn = liveSys.hotspotOn
        rotationLockOn = !liveSys.autoRotateOn
        silentOn = liveSys.silentOn
        focusOn = liveSys.dndOn
        autoBrightnessOn = liveSys.autoBrightnessOn
    }
    LaunchedEffect(liveSys.brightness) { if (System.currentTimeMillis() - lastManualBrightMs > 900L) brightness = liveSys.brightness }
    LaunchedEffect(liveSys.volume) { volume = liveSys.volume }


    LaunchedEffect(Unit) {
        while (true) {
            val info = RealMediaController.readState(context)
            mediaInfo = info
            isPlaying = info.isPlaying
            musicProgress = if (info.durationMs > 0L) (info.positionMs.toFloat() / info.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            delay(800L)
        }
    }

    val popupBlurDp by animateFloatAsState(
        targetValue = if (activePopup != null) 14f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "ccPopupBlur"
    )

    val fillAlpha = lockState.glassAlpha.coerceIn(0.08f, 0.50f)
    val borderAlpha = lockState.borderAlpha.coerceIn(0.15f, 0.95f)
    val waterdrop = lockState.waterdropIntensity.coerceIn(0f, 1f)
    val refraction = lockState.waterdropRefraction.coerceIn(0f, 1f)
    val p = progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = ((lockState.wallpaperDimAlpha + 0.12f) * p).coerceIn(0f, 0.56f)))
            .graphicsLayer {
                alpha = p
                translationY = -(1f - p) * 140f + overscrollPx * 0.45f
                val baseScale = 0.91f + 0.09f * p
                val rubberStretch = (overscrollPx / 1500f).coerceIn(-0.04f, 0.07f)
                scaleX = baseScale - rubberStretch * 0.35f
                scaleY = baseScale + rubberStretch
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(modifier = Modifier.fillMaxSize().conditionalBlur(popupBlurDp)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .pointerInput(activePopup) {
                        if (activePopup != null) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = { onSwipeProgressEnd() },
                            onDragCancel = { onSwipeProgressEnd() },
                            onVerticalDrag = { _, dragAmount -> onSwipeProgressDrag(dragAmount) }
                        )
                    }
                    .padding(start = 18.dp, end = 26.dp, top = 8.dp, bottom = 58.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    GlassCircleButton(38.dp, fillAlpha, borderAlpha, waterdrop, refraction, tileBlurBmp, onClick = onDismiss) {
                        Canvas(modifier = Modifier.size(18.dp)) { drawPowerIcon(Color.White) }
                    }
                }

                // Row 1: Connectivity Tile + Music Tile
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .liquidTouchRubberBand(1.05f)
                            .waterdropGlass(28.dp, fillAlpha, borderAlpha, waterdrop, refraction = refraction, backdropBitmap = tileBlurBmp)
                            .combinedClickable(
                                onClick = { activePopup = CcPopupType.CONNECTIVITY },
                                onLongClick = { activePopup = CcPopupType.CONNECTIVITY }
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ToggleCircle(
                                active = airplaneOn, activeColor = Color(0xFFFF9500), waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                                onClick = { SystemToggleController.toggleAirplane(context) },
                                onLongClick = { openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }
                            ) { Canvas(modifier = Modifier.size(22.dp)) { drawAirplaneIcon(Color.White) } }

                            ToggleCircle(
                                active = airdropOn, activeColor = Color(0xFF0A84FF), waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                                onClick = { airdropOn = !airdropOn },
                                onLongClick = { activePopup = CcPopupType.AIRDROP }
                            ) { Canvas(modifier = Modifier.size(22.dp)) { drawAntennaIcon(Color.White) } }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            ToggleCircle(
                                active = wifiOn, activeColor = Color(0xFF0A84FF), waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                                onClick = { SystemToggleController.toggleWifi(context) },
                                onLongClick = { openWirelessPanel(context, true) }
                            ) { Canvas(modifier = Modifier.size(22.dp)) { drawWifiIcon(Color.White) } }

                            Column(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { activePopup = CcPopupType.CONNECTIVITY },
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    MiniToggleDot(cellularOn, Color(0xFF30D158), waterdrop, refraction) {
                                        Canvas(modifier = Modifier.size(13.dp)) { drawSignalBars(Color.White) }
                                    }
                                    MiniToggleDot(bluetoothOn, Color(0xFF0A84FF), waterdrop, refraction) {
                                        Text("B", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    MiniToggleDot(hotspotOn, Color(0xFF30D158), waterdrop, refraction) {
                                        Canvas(modifier = Modifier.size(12.dp)) { drawCircle(Color.White.copy(alpha = 0.82f), style = Stroke(1.5.dp.toPx())) }
                                    }
                                    MiniToggleDot(airdropOn, Color(0xFF0A84FF), waterdrop, refraction) {
                                        Canvas(modifier = Modifier.size(12.dp)) { drawAntennaIcon(Color.White.copy(alpha = 0.82f)) }
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .liquidTouchRubberBand(1.05f)
                            .waterdropGlass(28.dp, fillAlpha, borderAlpha, waterdrop, refraction = refraction, backdropBitmap = tileBlurBmp)
                            .combinedClickable(
                                onClick = { activePopup = CcPopupType.MUSIC },
                                onLongClick = { activePopup = CcPopupType.MUSIC }
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(
                                    Brush.linearGradient(
                                        if (isPlaying) listOf(Color(0xFFFA2D48), Color(0xFFFF6A88))
                                        else listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.10f))
                                    )
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mediaInfo.artwork != null) {
                                    Image(bitmap = mediaInfo.artwork!!, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text("♫", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Box(modifier = Modifier.size(30.dp).waterdropGlass(15.dp, fillAlpha + 0.04f, borderAlpha * 0.7f, waterdrop, refraction = refraction), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.size(15.dp)) { drawAntennaIcon(Color.White) }
                            }
                        }
                        Column {
                            Text(mediaInfo.title, color = Color.White, fontSize = 14.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(mediaInfo.artist, color = Color.White.copy(alpha = 0.76f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("◀◀", color = Color.White.copy(alpha = 0.90f), fontSize = 14.sp, modifier = Modifier.clickable { RealMediaController.previous(context) }.padding(4.dp))
                            Text(if (isPlaying) "❚❚" else "▶", color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable { RealMediaController.playPause(context); isPlaying = !isPlaying }.padding(4.dp))
                            Text("▶▶", color = Color.White.copy(alpha = 0.90f), fontSize = 14.sp, modifier = Modifier.clickable { RealMediaController.next(context) }.padding(4.dp))
                        }
                    }
                }

                // Row 2: Rotation, Silent, Focus + Brightness & Volume Sliders
                Row(modifier = Modifier.fillMaxWidth().height(152.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            GlassCircleTile(
                                modifier = Modifier.weight(1f), active = rotationLockOn, activeTint = Color(0xFF30D158).copy(alpha = 0.55f),
                                fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                                onClick = { rotationLockOn = !SystemToggleController.toggleAutoRotate(context) },
                                onLongClick = { openSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS) }
                            ) {
                                Canvas(modifier = Modifier.size(26.dp)) {
                                    drawArc(Color.White, 30f, 300f, false, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                                    drawRoundRect(Color.White, Offset(size.width * 0.34f, size.height * 0.42f), Size(size.width * 0.32f, size.height * 0.26f), CornerRadius(3.dp.toPx()))
                                }
                            }
                            GlassCircleTile(
                                modifier = Modifier.weight(1f), active = silentOn, activeTint = Color(0xFFFF453A).copy(alpha = 0.55f),
                                fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                                onClick = { silentOn = SystemToggleController.toggleSilent(context); toggleSilentModeSafe(context, silentOn) },
                                onLongClick = { openSettingsAction(context, Settings.ACTION_SOUND_SETTINGS) }
                            ) { Canvas(modifier = Modifier.size(26.dp)) { drawBellIcon(Color.White) } }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().height(68.dp)
                                .waterdropGlass(34.dp, fillAlpha, borderAlpha, waterdrop, if (focusOn) Color(0xFF5E5CE6).copy(alpha = 0.58f) else Color.Transparent, refraction, backdropBitmap = tileBlurBmp)
                                .combinedClickable(
                                    onClick = { focusOn = SystemToggleController.toggleDnd(context) },
                                    onLongClick = { activePopup = CcPopupType.FOCUS }
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.size(42.dp).waterdropGlass(21.dp, fillAlpha + 0.08f, borderAlpha * 0.7f, waterdrop, refraction = refraction), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.size(20.dp)) { drawMoonIcon(Color.White) }
                            }
                            Text(if (focusOn) activeFocusName else "Focus ⌄", color = Color.White, fontSize = 14.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    Row(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        RubberBandVerticalSlider(
                            value = brightness,
                            onValueChange = { newVal ->
                                brightness = newVal
                                lastManualBrightMs = System.currentTimeMillis()
                                autoBrightnessOn = false
                                if (!SystemToggleController.setBrightness(context, newVal) && !askedWritePerm) {
                                    askedWritePerm = true
                                    SystemToggleController.openWriteSettingsPermission(context)
                                }
                            },
                            onLongClick = { activePopup = CcPopupType.DISPLAY },
                            fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) { Canvas(modifier = Modifier.size(24.dp)) { drawSunIcon(Color(0xFFFFCC00)) } }

                        RubberBandVerticalSlider(
                            value = volume,
                            onValueChange = { newVal -> volume = newVal; SystemVolumeHelper.setVolume(context, newVal) },
                            onLongClick = { activePopup = CcPopupType.SOUND },
                            fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) { Canvas(modifier = Modifier.size(24.dp)) { drawVolumeIcon(Color(0xFF0A84FF)) } }
                    }
                }

                // Row 3: Flashlight, Timer, Calculator, Camera
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlassCircleTile(
                        Modifier.weight(1f), torchOn, Color(0xFF0A84FF).copy(alpha = 0.55f), fillAlpha, borderAlpha, waterdrop, refraction, tileBlurBmp,
                        onClick = onToggleTorch,
                        onLongClick = { activePopup = CcPopupType.FLASHLIGHT }
                    ) { Canvas(modifier = Modifier.size(26.dp)) { drawFlashlightIcon(Color.White) } }

                    GlassCircleTile(
                        Modifier.weight(1f), timerActive, Color(0xFFFF9500).copy(alpha = 0.55f), fillAlpha, borderAlpha, waterdrop, refraction, tileBlurBmp,
                        onClick = { timerActive = !timerActive },
                        onLongClick = { activePopup = CcPopupType.TIMER }
                    ) { Canvas(modifier = Modifier.size(26.dp)) { drawTimerIcon(Color.White) } }

                    GlassCircleTile(
                        Modifier.weight(1f), false, fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                        onLongClick = { openSettingsAction(context, Settings.ACTION_APPLICATION_SETTINGS) }
                    ) { Canvas(modifier = Modifier.size(26.dp)) { drawCalculatorIcon(Color.White) } }

                    GlassCircleTile(
                        Modifier.weight(1f), false, fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                        onClick = { openSettingsAction(context, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) },
                        onLongClick = { activePopup = CcPopupType.CAMERA }
                    ) { Canvas(modifier = Modifier.size(26.dp)) { drawCameraIcon(Color.White) } }
                }

                // Row 4: Screen Mirroring & Settings
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlassCircleTile(
                        Modifier.weight(1f), mirrorOn, Color(0xFF0A84FF).copy(alpha = 0.55f), fillAlpha, borderAlpha, waterdrop, refraction, tileBlurBmp,
                        onClick = { mirrorOn = !mirrorOn },
                        onLongClick = { openSettingsAction(context, Settings.ACTION_CAST_SETTINGS) }
                    ) { Canvas(modifier = Modifier.size(26.dp)) { drawMirrorIcon(Color.White) } }

                    GlassCircleTile(
                        Modifier.weight(1f), false, fillAlpha = fillAlpha, borderAlpha = borderAlpha, waterdrop = waterdrop, refraction = refraction, blurBmp = tileBlurBmp,
                        onClick = { onDismiss(); onOpenSettings() },
                        onLongClick = { openSettingsAction(context, Settings.ACTION_SETTINGS) }
                    ) { Text("⚙", color = Color.White, fontSize = 24.sp) }

                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            Column(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("♥", color = Color.White, fontSize = 12.sp)
                Text("♫", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                Canvas(modifier = Modifier.size(12.dp)) { drawAntennaIcon(Color.White.copy(alpha = 0.55f)) }
            }

            Box(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(50.dp)
                    .pointerInput(activePopup) {
                        if (activePopup != null) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = { onSwipeProgressEnd() },
                            onDragCancel = { onSwipeProgressEnd() },
                            onVerticalDrag = { change, dragAmount -> change.consume(); onSwipeProgressDrag(dragAmount) }
                        )
                    }
            )
        }

        // Expanded iPhone-Style Popups
        activePopup?.let { popup ->
            val popScale = remember(popup) { Animatable(0.82f) }
            val popAlpha = remember(popup) { Animatable(0f) }
            LaunchedEffect(popup) { popScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
            LaunchedEffect(popup) { popAlpha.animateTo(1f, spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium)) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f * popAlpha.value))
                    .clickable { activePopup = null }
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { scaleX = popScale.value; scaleY = popScale.value; alpha = popAlpha.value }
                        .waterdropGlass(34.dp, (fillAlpha + 0.10f).coerceAtMost(0.52f), borderAlpha, waterdrop, Color(0xFF141820).copy(alpha = 0.42f), refraction, backdropBitmap = tileBlurBmp)
                        .clickable(enabled = false) {}
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (popup) {
                        CcPopupType.CONNECTIVITY -> {
                            Text("Connectivity", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                PopupCircleAction("Airplane", if (airplaneOn) "On" else "Off", airplaneOn, Color(0xFFFF9500), { SystemToggleController.toggleAirplane(context) }, { openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS) }) {
                                    Canvas(Modifier.size(24.dp)) { drawAirplaneIcon(Color.White) }
                                }
                                PopupCircleAction("Mobile Data", if (cellularOn) "5G On" else "Off", cellularOn, Color(0xFF30D158), { SystemToggleController.toggleMobileData(context) }, { openSettingsAction(context, Settings.ACTION_WIRELESS_SETTINGS) }) {
                                    Canvas(Modifier.size(20.dp)) { drawSignalBars(Color.White) }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                PopupCircleAction("Wi-Fi", if (wifiOn) "Connected" else "Off", wifiOn, Color(0xFF0A84FF), { SystemToggleController.toggleWifi(context) }, { openWirelessPanel(context, true) }) {
                                    Canvas(Modifier.size(24.dp)) { drawWifiIcon(Color.White) }
                                }
                                PopupCircleAction("Bluetooth", if (bluetoothOn) "On" else "Off", bluetoothOn, Color(0xFF0A84FF), { SystemToggleController.toggleBluetooth(context) }, { openWirelessPanel(context, false) }) {
                                    Text("B", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                PopupCircleAction("AirDrop", if (airdropOn) airdropMode else "Off", airdropOn, Color(0xFF0A84FF), { airdropOn = !airdropOn }, { activePopup = CcPopupType.AIRDROP }) {
                                    Canvas(Modifier.size(22.dp)) { drawAntennaIcon(Color.White) }
                                }
                                PopupCircleAction("Hotspot", if (hotspotOn) "Discoverable" else "Off", hotspotOn, Color(0xFF30D158), { SystemToggleController.toggleHotspot(context) }, { openSettingsAction(context, Settings.ACTION_WIRELESS_SETTINGS) }) {
                                    Canvas(Modifier.size(22.dp)) { drawCircle(Color.White, style = Stroke(2.2.dp.toPx())) }
                                }
                            }
                            Text("Tap to toggle • Long-press for settings", color = Color.White.copy(0.65f), fontSize = 11.sp)
                        }

                        CcPopupType.MUSIC -> {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(
                                        Brush.linearGradient(listOf(Color(0xFFFA2D48), Color(0xFFFF6A88), Color(0xFF5856D6)))
                                    ).clickable { RealMediaController.openActivePlayer(context); activePopup = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (mediaInfo.artwork != null) {
                                        Image(bitmap = mediaInfo.artwork!!, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Text("♫", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (isPlaying) "NOW PLAYING" else "MUSIC PLAYER", color = Color(0xFF64D2FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(mediaInfo.title, color = Color.White, fontSize = 17.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(mediaInfo.artist, color = Color.White.copy(0.78f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(0.18f)).clickable { openSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS) },
                                    contentAlignment = Alignment.Center
                                ) { Canvas(Modifier.size(18.dp)) { drawAntennaIcon(Color.White) } }
                            }

                            if (!mediaInfo.hasAccess) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0A84FF))
                                        .clickable { RealMediaController.openNotificationAccessSettings(context) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Enable Live Song, Seek & Full Control", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Slider(
                                    value = musicProgress,
                                    onValueChange = { v ->
                                        musicProgress = v
                                        if (mediaInfo.durationMs > 0L) {
                                            RealMediaController.seekTo(context, (v * mediaInfo.durationMs).toLong())
                                        }
                                    },
                                    valueRange = 0f..1f
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(RealMediaController.formatTime(mediaInfo.positionMs), color = Color.White.copy(0.72f), fontSize = 11.sp)
                                    val rem = (mediaInfo.durationMs - mediaInfo.positionMs).coerceAtLeast(0L)
                                    Text(if (mediaInfo.durationMs > 0L) "-${RealMediaController.formatTime(rem)}" else "--:--", color = Color.White.copy(0.72f), fontSize = 11.sp)
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                Text("-15s", color = Color.White.copy(0.85f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).clickable { RealMediaController.skipBy(context, -15_000L) }.padding(8.dp))
                                Text("◀◀", color = Color.White, fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable { RealMediaController.previous(context) }.padding(10.dp))
                                Box(
                                    modifier = Modifier.size(62.dp).clip(CircleShape).background(Color.White.copy(0.24f))
                                        .clickable { RealMediaController.playPause(context); isPlaying = !isPlaying },
                                    contentAlignment = Alignment.Center
                                ) { Text(if (isPlaying) "❚❚" else "▶", color = Color.White, fontSize = 26.sp) }
                                Text("▶▶", color = Color.White, fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable { RealMediaController.next(context) }.padding(10.dp))
                                Text("+15s", color = Color.White.copy(0.85f), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).clickable { RealMediaController.skipBy(context, 15_000L) }.padding(8.dp))
                            }

                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Canvas(Modifier.size(18.dp)) { drawVolumeIcon(Color.White.copy(0.85f)) }
                                Slider(value = volume, onValueChange = { volume = it; SystemVolumeHelper.setVolume(context, it) }, valueRange = 0f..1f, modifier = Modifier.weight(1f))
                            }
                        }

                        CcPopupType.FOCUS -> {
                            Text("Focus Modes", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            listOf("Do Not Disturb", "Personal", "Work", "Sleep").forEach { mode ->
                                val sel = focusOn && activeFocusName == mode
                                PopupMenuRow(mode, sel, Color(0xFF5E5CE6)) {
                                    activeFocusName = mode; if (!focusOn) { focusOn = SystemToggleController.toggleDnd(context) }; activePopup = null
                                }
                            }
                        }

                        CcPopupType.AIRDROP -> {
                            Text("AirDrop Receiving", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            listOf("Receiving Off", "Contacts Only", "Everyone for 10 Minutes").forEach { mode ->
                                val sel = (mode == "Receiving Off" && !airdropOn) || (airdropOn && airdropMode == mode)
                                PopupMenuRow(mode, sel, Color(0xFF0A84FF)) {
                                    if (mode == "Receiving Off") airdropOn = false else { airdropOn = true; airdropMode = mode }
                                    activePopup = null
                                }
                            }
                        }

                        CcPopupType.FLASHLIGHT -> {
                            Text("Flashlight Intensity", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                (4 downTo 1).forEach { lvl ->
                                    val lit = torchOn && torchLevel >= lvl
                                    Box(
                                        modifier = Modifier.width(120.dp).height(34.dp).clip(RoundedCornerShape(14.dp))
                                            .background(if (lit) Color.White.copy(0.92f) else Color.White.copy(0.18f))
                                            .clickable {
                                                torchLevel = lvl
                                                setTorchStrengthSafe(context, lvl)
                                                if (!torchOn) onToggleTorch()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) { Text("Level $lvl", color = if (lit) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                }
                                PopupMenuRow(if (torchOn) "Turn Off" else "Turn On", torchOn, Color(0xFF0A84FF)) { onToggleTorch(); activePopup = null }
                            }
                        }

                        CcPopupType.TIMER -> {
                            Text("Quick Timer Menu", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            listOf("1 Minute" to 60, "5 Minutes" to 300, "10 Minutes" to 600, "15 Minutes" to 900, "30 Minutes" to 1800).forEach { (lbl, sec) ->
                                PopupMenuRow("Start $lbl", false, Color(0xFFFF9500)) {
                                    timerActive = true; startTimerPreset(context, sec, lbl); activePopup = null
                                }
                            }
                        }

                        CcPopupType.CAMERA -> {
                            Text("Camera Quick Menu", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            PopupMenuRow("Take Photo", false, Color(0xFF0A84FF)) { openSettingsAction(context, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA); activePopup = null }
                            PopupMenuRow("Record Video", false, Color(0xFFFF453A)) { openSettingsAction(context, MediaStore.INTENT_ACTION_VIDEO_CAMERA); activePopup = null }
                        }

                        CcPopupType.DISPLAY -> {
                            Text("Display & Brightness", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            Text("${(brightness * 100).toInt()}%", color = Color(0xFFFFD60A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = brightness,
                                onValueChange = { v ->
                                    brightness = v
                                    lastManualBrightMs = System.currentTimeMillis()
                                    autoBrightnessOn = false
                                    if (!SystemToggleController.setBrightness(context, v)) {
                                        SystemToggleController.openWriteSettingsPermission(context)
                                    }
                                },
                                valueRange = 0.01f..1f
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (autoBrightnessOn) Color(0xFF0A84FF).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        autoBrightnessOn = SystemToggleController.toggleAutoBrightness(context)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Auto Brightness", color = Color.White, fontSize = 15.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (autoBrightnessOn) "Adaptive Brightness On" else "Manual Control",
                                        color = Color.White.copy(alpha = 0.82f),
                                        fontSize = 11.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (autoBrightnessOn) Color.White else Color.White.copy(alpha = 0.22f))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        if (autoBrightnessOn) "ON" else "OFF",
                                        color = if (autoBrightnessOn) Color(0xFF0A84FF) else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (!Settings.System.canWrite(context)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFFFF9500))
                                        .clickable { SystemToggleController.openWriteSettingsPermission(context) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Allow Modify System Settings (Required)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        CcPopupType.SOUND -> {
                            Text("Media Volume", color = Color.White, fontSize = 18.sp, fontFamily = iosSemiFont, fontWeight = FontWeight.Bold)
                            Slider(value = volume, onValueChange = { volume = it; SystemVolumeHelper.setVolume(context, it) }, valueRange = 0f..1f)
                            PopupMenuRow("Open Sound Settings", false, Color(0xFF0A84FF)) { openSettingsAction(context, Settings.ACTION_SOUND_SETTINGS); activePopup = null }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PopupCircleAction(
    label: String,
    status: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.width(110.dp)) {
        Box(
            modifier = Modifier.size(62.dp).clip(CircleShape)
                .background(if (active) activeColor else Color.White.copy(alpha = 0.18f))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            contentAlignment = Alignment.Center
        ) { icon() }
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(status, color = Color.White.copy(0.68f), fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun PopupMenuRow(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.15f))
            .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) { Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun RubberBandVerticalSlider(value: Float, onValueChange: (Float) -> Unit, onLongClick: () -> Unit, fillAlpha: Float, borderAlpha: Float, waterdrop: Float, refraction: Float, blurBmp: ImageBitmap?, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    var heightPx by remember { mutableIntStateOf(1) }
    val stretchAnim = remember { Animatable(0f) }
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = stretchAnim.value
                scaleY = 1f + kotlin.math.abs(s) * 0.08f
                scaleX = 1f - kotlin.math.abs(s) * 0.045f
                translationY = -s * 14f
            }
            .waterdropGlass(28.dp, fillAlpha, borderAlpha, waterdrop, refraction = refraction, backdropBitmap = blurBmp)
            .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onLongClick() },
                    onTap = { offset -> onValueChange(1f - (offset.y / heightPx.toFloat()).coerceIn(0f, 1f)) }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { scope.launch { stretchAnim.animateTo(0f, spring(0.45f, Spring.StiffnessMedium)) } },
                    onDragCancel = { scope.launch { stretchAnim.animateTo(0f, spring(0.45f, Spring.StiffnessMedium)) } },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val raw = 1f - (change.position.y / heightPx.toFloat())
                        onValueChange(raw.coerceIn(0f, 1f))
                        val over = when { raw > 1f -> rubberBandOffset(raw - 1f, 1f); raw < 0f -> rubberBandOffset(raw, 1f); else -> 0f }
                        scope.launch { stretchAnim.snapTo(over) }
                    }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(value.coerceIn(0.05f, 1f)).background(Color.White.copy(alpha = 0.90f)))
        Box(modifier = Modifier.padding(bottom = 18.dp), contentAlignment = Alignment.Center) { icon() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassCircleTile(modifier: Modifier = Modifier, active: Boolean = false, activeTint: Color = Color(0xFF0A84FF).copy(alpha = 0.55f), fillAlpha: Float = 0.16f, borderAlpha: Float = 0.35f, waterdrop: Float = 0.88f, refraction: Float = 0.85f, blurBmp: ImageBitmap? = null, onClick: () -> Unit, onLongClick: () -> Unit = {}, content: @Composable () -> Unit) {
    val scale by animateFloatAsState(if (active) 1.06f else 1f, spring(0.48f, Spring.StiffnessMedium), label = "tileBounce")
    Box(
        modifier = modifier.aspectRatio(1f).graphicsLayer { scaleX = scale; scaleY = scale }
            .liquidTouchRubberBand(1.15f)
            .waterdropGlass(100.dp, fillAlpha, borderAlpha, waterdrop, if (active) activeTint else Color.Transparent, refraction, backdropBitmap = blurBmp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun GlassCircleButton(size: Dp, fillAlpha: Float, borderAlpha: Float, waterdrop: Float, refraction: Float, blurBmp: ImageBitmap?, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier = Modifier.size(size).waterdropGlass(size / 2f, fillAlpha, borderAlpha, waterdrop, refraction = refraction, backdropBitmap = blurBmp).clickable { onClick() }, contentAlignment = Alignment.Center) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToggleCircle(active: Boolean, activeColor: Color, waterdrop: Float, refraction: Float, blurBmp: ImageBitmap?, onClick: () -> Unit, onLongClick: () -> Unit = {}, content: @Composable () -> Unit) {
    val scale by animateFloatAsState(if (active) 1.07f else 1f, spring(0.48f, Spring.StiffnessMedium), label = "toggleBounce")
    Box(
        modifier = Modifier.size(56.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .liquidTouchRubberBand(1.15f)
            .waterdropGlass(28.dp, 0.16f, 0.42f, waterdrop, if (active) activeColor.copy(alpha = 0.82f) else Color.Transparent, refraction, backdropBitmap = blurBmp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun MiniToggleDot(active: Boolean, activeColor: Color, waterdrop: Float, refraction: Float, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(25.dp)
            .waterdropGlass(13.dp, 0.14f, 0.35f, waterdrop, if (active) activeColor.copy(alpha = 0.85f) else Color.Transparent, refraction),
        contentAlignment = Alignment.Center
    ) { content() }
}

private fun DrawScope.drawPowerIcon(color: Color) {
    val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    drawArc(color, -60f, 300f, false, style = stroke)
    drawLine(color, Offset(size.width / 2f, 1.dp.toPx()), Offset(size.width / 2f, size.height * 0.48f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}
private fun DrawScope.drawWifiIcon(color: Color) {
    val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    drawArc(color, -135f, 90f, false, Offset(0f, size.height * 0.15f), Size(size.width, size.height), style = stroke)
    drawArc(color, -135f, 90f, false, Offset(size.width * 0.22f, size.height * 0.38f), Size(size.width * 0.56f, size.height * 0.56f), style = stroke)
    drawCircle(color, 2.dp.toPx(), Offset(size.width / 2f, size.height * 0.82f))
}
private fun DrawScope.drawAirplaneIcon(color: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.1f); lineTo(size.width * 0.6f, size.height * 0.42f)
        lineTo(size.width * 0.9f, size.height * 0.55f); lineTo(size.width * 0.9f, size.height * 0.65f)
        lineTo(size.width * 0.58f, size.height * 0.58f); lineTo(size.width * 0.58f, size.height * 0.8f)
        lineTo(size.width * 0.72f, size.height * 0.9f); lineTo(size.width * 0.28f, size.height * 0.9f)
        lineTo(size.width * 0.42f, size.height * 0.8f); lineTo(size.width * 0.42f, size.height * 0.58f)
        lineTo(size.width * 0.1f, size.height * 0.65f); lineTo(size.width * 0.1f, size.height * 0.55f)
        lineTo(size.width * 0.4f, size.height * 0.42f); close()
    }
    drawPath(path, color)
}
private fun DrawScope.drawAntennaIcon(color: Color) {
    val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(color, 2.dp.toPx(), Offset(size.width / 2f, size.height * 0.55f))
    drawArc(color, -150f, 120f, false, Offset(size.width * 0.2f, size.height * 0.25f), Size(size.width * 0.6f, size.height * 0.6f), style = stroke)
    drawArc(color, -150f, 120f, false, Offset(size.width * 0.05f, size.height * 0.1f), Size(size.width * 0.9f, size.height * 0.9f), style = stroke)
}
private fun DrawScope.drawSignalBars(color: Color) {
    val barW = size.width / 6f
    for (i in 0..3) {
        val h = size.height * (0.35f + i * 0.2f)
        drawRoundRect(color, Offset(i * (barW * 1.4f), size.height - h), Size(barW, h), CornerRadius(1.dp.toPx()))
    }
}
private fun DrawScope.drawBellIcon(color: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.5f, size.height * 0.15f)
        cubicTo(size.width * 0.25f, size.height * 0.15f, size.width * 0.25f, size.height * 0.65f, size.width * 0.15f, size.height * 0.72f)
        lineTo(size.width * 0.85f, size.height * 0.72f)
        cubicTo(size.width * 0.75f, size.height * 0.65f, size.width * 0.75f, size.height * 0.15f, size.width * 0.5f, size.height * 0.15f)
        close()
    }
    drawPath(path, color)
    drawCircle(color, 2.5.dp.toPx(), Offset(size.width * 0.5f, size.height * 0.84f))
}
private fun DrawScope.drawMoonIcon(color: Color) {
    drawCircle(color, size.minDimension * 0.38f, Offset(size.width * 0.46f, size.height * 0.5f))
    drawCircle(Color(0xFF3A3A5A), size.minDimension * 0.30f, Offset(size.width * 0.62f, size.height * 0.40f))
}
private fun DrawScope.drawSunIcon(color: Color) {
    val c = Offset(size.width / 2f, size.height / 2f)
    drawCircle(color, size.minDimension * 0.24f, c)
    for (i in 0 until 8) {
        val angle = Math.toRadians((i * 45).toDouble())
        drawLine(color, Offset(c.x + (Math.cos(angle) * size.minDimension * 0.34f).toFloat(), c.y + (Math.sin(angle) * size.minDimension * 0.34f).toFloat()), Offset(c.x + (Math.cos(angle) * size.minDimension * 0.46f).toFloat(), c.y + (Math.sin(angle) * size.minDimension * 0.46f).toFloat()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}
private fun DrawScope.drawVolumeIcon(color: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.18f, size.height * 0.38f); lineTo(size.width * 0.36f, size.height * 0.38f)
        lineTo(size.width * 0.58f, size.height * 0.20f); lineTo(size.width * 0.58f, size.height * 0.80f)
        lineTo(size.width * 0.36f, size.height * 0.62f); lineTo(size.width * 0.18f, size.height * 0.62f); close()
    }
    drawPath(path, color)
    drawArc(color, -45f, 90f, false, Offset(size.width * 0.52f, size.height * 0.32f), Size(size.width * 0.28f, size.height * 0.36f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
}
private fun DrawScope.drawFlashlightIcon(color: Color) {
    drawRoundRect(color, Offset(size.width * 0.32f, size.height * 0.14f), Size(size.width * 0.36f, size.height * 0.18f), CornerRadius(2.dp.toPx()))
    drawRoundRect(color, Offset(size.width * 0.38f, size.height * 0.35f), Size(size.width * 0.24f, size.height * 0.52f), CornerRadius(3.dp.toPx()))
}
private fun DrawScope.drawTimerIcon(color: Color) {
    val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(color, size.minDimension * 0.38f, Offset(size.width / 2f, size.height * 0.54f), style = stroke)
    drawLine(color, Offset(size.width / 2f, size.height * 0.54f), Offset(size.width * 0.68f, size.height * 0.38f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}
private fun DrawScope.drawCalculatorIcon(color: Color) {
    drawRoundRect(color, Offset(size.width * 0.22f, size.height * 0.14f), Size(size.width * 0.56f, size.height * 0.72f), CornerRadius(4.dp.toPx()), style = Stroke(width = 1.8.dp.toPx()))
    drawRect(color, Offset(size.width * 0.30f, size.height * 0.22f), Size(size.width * 0.40f, size.height * 0.14f))
}
private fun DrawScope.drawCameraIcon(color: Color) {
    val stroke = Stroke(width = 2.dp.toPx())
    drawRoundRect(color, Offset(size.width * 0.14f, size.height * 0.28f), Size(size.width * 0.72f, size.height * 0.48f), CornerRadius(5.dp.toPx()), style = stroke)
    drawCircle(color, size.minDimension * 0.14f, Offset(size.width / 2f, size.height * 0.52f), style = stroke)
}
private fun DrawScope.drawMirrorIcon(color: Color) {
    val stroke = Stroke(width = 1.8.dp.toPx())
    drawRoundRect(color, Offset(size.width * 0.16f, size.height * 0.22f), Size(size.width * 0.48f, size.height * 0.40f), CornerRadius(3.dp.toPx()), style = stroke)
    drawRoundRect(color, Offset(size.width * 0.36f, size.height * 0.38f), Size(size.width * 0.48f, size.height * 0.40f), CornerRadius(3.dp.toPx()), style = stroke)
}
