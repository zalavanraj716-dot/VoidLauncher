package com.vanraj.voidlauncher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

data class VoidFolder(
    val id: String,
    val name: String,
    val pkgs: List<String>
)

object VoidFolderStorage {
    private const val PREF = "void_folders_store"
    private const val KEY = "folders_v1"

    fun load(context: Context): List<VoidFolder> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 3) null
            else {
                val pkgs = parts[2].split(",").filter { it.isNotBlank() }
                VoidFolder(id = parts[0], name = parts[1].ifBlank { "Folder" }, pkgs = pkgs)
            }
        }
    }

    fun save(context: Context, folders: List<VoidFolder>) {
        val nl = 10.toChar().toString()
        val encoded = folders.joinToString(nl) { f ->
            val safeName = f.name.replace("|", " ").replace(nl, " ").trim().ifBlank { "Folder" }
            "${f.id}|$safeNameert{}${f.pkgs.distinct().joinToString(",")}"
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, encoded).apply()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoidGlassFolderTile(
    folder: VoidFolder,
    appsByPkg: Map<String, VoidAppItem>,
    iconSize: Dp,
    config: VoidConfig,
    editMode: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "folderScale"
    )
    val radius = (iconSize.value * config.iconCornerPct.coerceIn(0.14f, 0.42f)).dp
    val shape = RoundedCornerShape(radius)
    val previewApps = remember(folder.pkgs, appsByPkg) {
        folder.pkgs.mapNotNull { appsByPkg[it] }.take(4)
    }
    val miniSize = (iconSize.value * 0.38f).dp

    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onOpen,
                onLongClick = onLongPress
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(iconSize)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color.White.copy(0.26f), Color(0x66121A2E), Color.White.copy(0.14f))
                        )
                    )
                    .border(
                        1.1.dp,
                        Brush.linearGradient(listOf(Color.White.copy(0.68f), Color.White.copy(0.16f), Color(0x8838BDF8))),
                        shape
                    )
                    .padding(5.dp),
                contentAlignment = Alignment.Center
            ) {
                if (previewApps.isEmpty()) {
                    Icon(Icons.Rounded.Folder, folder.name, tint = Color.White.copy(0.75f), modifier = Modifier.size(iconSize * 0.45f))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (r in 0..1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (c in 0..1) {
                                    val item = previewApps.getOrNull(r * 2 + c)
                                    if (item != null) {
                                        VoidIconView(app = item, size = miniSize, style = config.iconStyle, cornerPct = config.iconCornerPct)
                                    } else {
                                        Spacer(Modifier.size(miniSize))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (editMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .border(1.dp, Color.White, CircleShape)
                        .clickable { onDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, "Delete Folder", tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
        if (config.showLabels) {
            Text(
                text = folder.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun VoidFolderOverlay(
    folder: VoidFolder?,
    allApps: List<VoidAppItem>,
    config: VoidConfig,
    onUpdateFolder: (VoidFolder) -> Unit,
    onDeleteFolder: (VoidFolder) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val appsByPkg = remember(allApps) { allApps.associateBy { it.pkg } }

    AnimatedVisibility(
        visible = folder != null,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f, animationSpec = spring(dampingRatio = 0.78f)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.90f)
    ) {
        val current = folder ?: return@AnimatedVisibility
        var editingTitle by remember(current.id) { mutableStateOf(false) }
        var titleDraft by remember(current.id, current.name) { mutableStateOf(current.name) }
        var pickingApps by remember(current.id) { mutableStateOf(false) }
        var manageMode by remember(current.id) { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(0.64f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            VoidGlassCard(
                cornerRadius = 30.dp,
                dark = true,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .heightIn(min = 240.dp, max = 520.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (editingTitle) {
                            BasicTextField(
                                value = titleDraft,
                                onValueChange = { titleDraft = it.take(20) },
                                singleLine = true,
                                cursorBrush = SolidColor(Color(0xFF38BDF8)),
                                textStyle = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(0.12f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                            Icon(
                                Icons.Rounded.Check,
                                "Save",
                                tint = Color(0xFF34D399),
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .size(24.dp)
                                    .clickable {
                                        onUpdateFolder(current.copy(name = titleDraft.trim().ifBlank { "Folder" }))
                                        editingTitle = false
                                    }
                            )
                        } else {
                            Text(
                                text = current.name,
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).clickable { editingTitle = true }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (pickingApps) Icons.Rounded.Check else Icons.Rounded.Add,
                                    "Add Apps",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(22.dp).clickable {
                                        pickingApps = !pickingApps
                                        manageMode = false
                                    }
                                )
                                Icon(
                                    Icons.Rounded.Edit,
                                    "Manage",
                                    tint = if (manageMode) Color(0xFFFBBF24) else Color.White.copy(0.75f),
                                    modifier = Modifier.size(20.dp).clickable {
                                        manageMode = !manageMode
                                        pickingApps = false
                                    }
                                )
                                Icon(
                                    Icons.Rounded.Delete,
                                    "Delete Folder",
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(20.dp).clickable {
                                        onDeleteFolder(current)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    if (pickingApps) {
                        val candidates = remember(allApps, current.pkgs) {
                            allApps.filter { it.pkg !in current.pkgs }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            candidates.forEach { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(0.08f))
                                        .clickable {
                                            onUpdateFolder(current.copy(pkgs = current.pkgs + app.pkg))
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VoidIconView(app = app, size = 34.dp, style = config.iconStyle, cornerPct = config.iconCornerPct)
                                    Text(app.name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Icon(Icons.Rounded.Add, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    } else {
                        val folderApps = current.pkgs.mapNotNull { appsByPkg[it] }
                        if (folderApps.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                                Text("ઉપર '+' દબાવીને આ ફોલ્ડરમાં એપ્સ ઉમેરો", color = Color.White.copy(0.68f), fontSize = 13.sp)
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                folderApps.chunked(3).forEach { rowApps ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        rowApps.forEach { app ->
                                            Column(
                                                modifier = Modifier
                                                    .width(82.dp)
                                                    .clickable {
                                                        if (manageMode) {
                                                            onUpdateFolder(current.copy(pkgs = current.pkgs.filterNot { it == app.pkg }))
                                                        } else {
                                                            onDismiss()
                                                            voidLaunchApp(context, app.pkg)
                                                        }
                                                    },
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Box {
                                                    VoidIconView(app = app, size = 54.dp, style = config.iconStyle, cornerPct = config.iconCornerPct)
                                                    if (manageMode) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(0xFFEF4444)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
                                                        }
                                                    }
                                                }
                                                Text(app.name, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                            }
                                        }
                                        repeat(3 - rowApps.size) { Spacer(Modifier.width(82.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoidSpringHomeItem(
    editMode: Boolean,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(14) * 16L))
        shown = true
    }
    val enterScale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.84f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "enterScale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(220),
        label = "enterAlpha"
    )
    val wiggleInf = rememberInfiniteTransition(label = "wiggle")
    val wiggleAngle by wiggleInf.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(150 + (index % 3) * 25, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wiggleDeg"
    )

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = enterScale
            scaleY = enterScale
            alpha = enterAlpha
            rotationZ = if (editMode) wiggleAngle else 0f
        }
    ) {
        content()
    }
}

private fun voidSendMediaKey(context: Context, keyCode: Int) {
    runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}

@Composable
fun VoidLiveWidgetDeck(
    timeText: String,
    dateText: String,
    batteryPct: Int,
    onOpenLock: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateFolder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 3 })

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth().height(104.dp)
        ) { page ->
            when (page) {
                0 -> VoidClockLiveCard(timeText, dateText, batteryPct, onOpenLock, onOpenSettings, onCreateFolder)
                1 -> VoidMediaLiveCard()
                else -> VoidDeviceStatsLiveCard(batteryPct)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { i ->
                val active = pagerState.currentPage == i
                val w by animateDpAsState(targetValue = if (active) 18.dp else 6.dp, label = "dotW")
                Box(
                    modifier = Modifier
                        .height(5.dp)
                        .width(w)
                        .clip(CircleShape)
                        .background(if (active) Color(0xFF38BDF8) else Color.White.copy(0.35f))
                )
            }
        }
    }
}

@Composable
private fun VoidClockLiveCard(
    timeText: String,
    dateText: String,
    batteryPct: Int,
    onOpenLock: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateFolder: (() -> Unit)?
) {
    val context = LocalContext.current
    val clockFont = remember { VoidAssets.loadClockFont(context, "Clock1.ttf") }
    VoidGlassCard(cornerRadius = 24.dp, dark = true, modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(timeText, color = Color.White, fontSize = 34.sp, fontFamily = clockFont, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dateText, color = Color.White.copy(0.82f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("$batteryPct%", color = Color(0xFF34D399), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onCreateFolder != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp).clip(CircleShape)
                            .background(Color.White.copy(0.14f))
                            .border(0.8.dp, Color.White.copy(0.28f), CircleShape)
                            .clickable { onCreateFolder() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, "New Folder", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp).clip(CircleShape)
                        .background(Color.White.copy(0.14f))
                        .border(0.8.dp, Color.White.copy(0.28f), CircleShape)
                        .clickable { onOpenLock() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, "Lock", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(36.dp).clip(CircleShape)
                        .background(Color.White.copy(0.14f))
                        .border(0.8.dp, Color.White.copy(0.28f), CircleShape)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Settings, "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun VoidMediaLiveCard() {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        while (true) {
            playing = runCatching { am.isMusicActive }.getOrDefault(false)
            delay(1200)
        }
    }
    val inf = rememberInfiniteTransition(label = "eq")
    val b1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by inf.animateFloat(0.95f, 0.2f, infiniteRepeatable(tween(340), RepeatMode.Reverse), label = "b2")
    val b3 by inf.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "b3")

    VoidGlassCard(cornerRadius = 24.dp, dark = true, modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)))),
                    contentAlignment = Alignment.Center
                ) {
                    if (playing) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(20.dp)) {
                            listOf(b1, b2, b3).forEach { h ->
                                Box(Modifier.width(4.dp).fillMaxHeight(h).clip(CircleShape).background(Color.White))
                            }
                        }
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Column {
                    Text(if (playing) "Now Playing" else "Media Ready", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(if (playing) "Live audio active" else "Tap play to resume", color = Color.White.copy(0.68f), fontSize = 11.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(0.12f))
                        .clickable { voidSendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.SkipPrevious, "Prev", tint = Color.White, modifier = Modifier.size(20.dp)) }
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(0.24f))
                        .clickable {
                            voidSendMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                            playing = !playing
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "PlayPause", tint = Color.White, modifier = Modifier.size(22.dp)) }
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(0.12f))
                        .clickable { voidSendMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

@Composable
private fun VoidDeviceStatsLiveCard(batteryPct: Int) {
    val context = LocalContext.current
    var ramPct by remember { mutableFloatStateOf(0.5f) }
    var storagePct by remember { mutableFloatStateOf(0.5f) }
    var freeGb by remember { mutableStateOf("--") }
    var tempC by remember { mutableStateOf("--") }

    LaunchedEffect(Unit) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        while (true) {
            runCatching {
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                if (mi.totalMem > 0L) ramPct = ((mi.totalMem - mi.availMem).toFloat() / mi.totalMem.toFloat()).coerceIn(0f, 1f)
            }
            runCatching {
                val sf = StatFs(Environment.getDataDirectory().path)
                val tot = sf.totalBytes.toFloat().coerceAtLeast(1f)
                val avail = sf.availableBytes.toFloat()
                storagePct = ((tot - avail) / tot).coerceIn(0f, 1f)
                freeGb = String.format(Locale.getDefault(), "%.1f GB", avail / 1_073_741_824f)
            }
            runCatching {
                val bi = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val t = (bi?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
                if (t > 0f) tempC = String.format(Locale.getDefault(), "%.1f°C", t)
            }
            delay(3500)
        }
    }

    VoidGlassCard(cornerRadius = 24.dp, dark = true, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("System Live", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Battery $batteryPct% • $tempC", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            VoidStatBar(label = "RAM ${(ramPct * 100).toInt()}%", frac = ramPct, color = Color(0xFF38BDF8))
            VoidStatBar(label = "Storage Free $freeGb", frac = storagePct, color = Color(0xFFA78BFA))
        }
    }
}

@Composable
private fun VoidStatBar(label: String, frac: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = Color.White.copy(0.80f), fontSize = 10.sp)
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(0.14f))) {
            Box(modifier = Modifier.fillMaxWidth(frac.coerceIn(0.05f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}
