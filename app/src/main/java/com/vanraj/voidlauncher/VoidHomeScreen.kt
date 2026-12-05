package com.vanraj.voidlauncher
import androidx.compose.foundation.lazy.grid.itemsIndexed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoidHomeScreen(
    apps: List<VoidAppItem>,
    config: VoidConfig,
    onUpdateConfig: (VoidConfig) -> Unit,
    onOpenQuickCenter: () -> Unit,
    onOpenLockScreen: () -> Unit,
    onOpenSettings: () -> Unit,
    homeResetTick: Int = 0
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var showDrawer by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var swapPkg by remember { mutableStateOf<String?>(null) }

    var timeText by remember { mutableStateOf(SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date())) }
    var dateText by remember { mutableStateOf(SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())) }
    var batteryPct by remember { mutableIntStateOf(voidBatteryPct(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            timeText = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
            dateText = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now)
            batteryPct = voidBatteryPct(context)
            delay((60_000L - (System.currentTimeMillis() % 60_000L)).coerceAtLeast(1500L))
        }
    }

    val byPkg = remember(apps) { apps.associateBy { it.pkg } }
    val orderedApps = remember(apps, config.appOrderCsv) {
        if (config.appOrderCsv.isBlank()) apps
        else {
            val saved = config.appOrderCsv.split(",").mapNotNull { byPkg[it.trim()] }
            val seen = saved.map { it.pkg }.toHashSet()
            saved + apps.filter { it.pkg !in seen }
        }
    }

    val dockApps = remember(orderedApps, config.dockPkgsCsv) {
        val savedDock = config.dockPkgsCsv.split(",").mapNotNull { byPkg[it.trim()] }.distinctBy { it.pkg }
        if (savedDock.isNotEmpty()) savedDock.take(4) else orderedApps.take(4)
    }
    val dockSet = remember(dockApps) { dockApps.map { it.pkg }.toHashSet() }
    val gridApps = remember(orderedApps, dockSet) { orderedApps.filter { it.pkg !in dockSet } }

    val cols = config.gridCols.coerceIn(3, 6)
    val rows = config.gridRows.coerceIn(4, 7)
    val page1Cap = ((rows - 2).coerceAtLeast(2) * cols)
    val nextCap = (rows * cols).coerceAtLeast(12)

    val pages = remember(gridApps, page1Cap, nextCap) {
        if (gridApps.isEmpty()) listOf(emptyList())
        else listOf(gridApps.take(page1Cap)) + gridApps.drop(page1Cap).chunked(nextCap)
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size.coerceAtLeast(1) })

    LaunchedEffect(homeResetTick) {
        if (homeResetTick > 0) {
            showDrawer = false
            editMode = false
            swapPkg = null
            if (pagerState.currentPage != 0) pagerState.animateScrollToPage(0)
        }
    }

    fun saveOrder(newDock: List<VoidAppItem>, newGrid: List<VoidAppItem>) {
        val all = newDock + newGrid
        onUpdateConfig(
            config.copy(
                dockPkgsCsv = newDock.joinToString(",") { it.pkg },
                appOrderCsv = all.joinToString(",") { it.pkg }
            )
        )
    }

    fun swapApps(pkgA: String, pkgB: String) {
        if (pkgA == pkgB) return
        val d = dockApps.toMutableList()
        val g = gridApps.toMutableList()
        val dA = d.indexOfFirst { it.pkg == pkgA }; val dB = d.indexOfFirst { it.pkg == pkgB }
        val gA = g.indexOfFirst { it.pkg == pkgA }; val gB = g.indexOfFirst { it.pkg == pkgB }
        when {
            dA >= 0 && dB >= 0 -> { val t = d[dA]; d[dA] = d[dB]; d[dB] = t }
            gA >= 0 && gB >= 0 -> { val t = g[gA]; g[gA] = g[gB]; g[gB] = t }
            dA >= 0 && gB >= 0 -> { val t = d[dA]; d[dA] = g[gB]; g[gB] = t }
            gA >= 0 && dB >= 0 -> { val t = g[gA]; g[gA] = d[dB]; d[dB] = t }
            else -> return
        }
        saveOrder(d, g)
    }

    fun pinToDock(app: VoidAppItem) {
        if (app.pkg in dockSet) return
        val newDock = (listOf(app) + dockApps).take(4)
        val newDockSet = newDock.map { it.pkg }.toHashSet()
        val newGrid = orderedApps.filter { it.pkg !in newDockSet }
        saveOrder(newDock, newGrid)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(editMode, showDrawer) {
                if (!editMode && !showDrawer) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position
                        var done = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                            val dx = ch.position.x - start.x
                            val dy = ch.position.y - start.y
                            if (!done && abs(dy) > abs(dx) * 1.65f) {
                                if (dy < -54.dp.toPx()) {
                                    done = true; ch.consume(); showDrawer = true; break
                                } else if (dy > 62.dp.toPx()) {
                                    done = true; ch.consume(); onOpenQuickCenter(); break
                                }
                            }
                        }
                    }
                }
            }
    ) {
        val safeIconW = ((maxWidth - 28.dp - 8.dp * (cols - 1)) / cols.toFloat()).coerceIn(38.dp, 72.dp)
        val iconSize = config.iconSizeDp.dp.coerceAtMost(safeIconW)
        val dockIconSize = config.iconSizeDp.coerceIn(44f, 60f).dp
        var folders by remember { mutableStateOf(VoidFolderStorage.load(context)) }
        var openFolderId by remember { mutableStateOf<String?>(null) }
        val appsByPkg = remember(apps) { apps.associateBy { it.pkg } }
        val saveFolders: (List<VoidFolder>) -> Unit = { list ->
            folders = list
            VoidFolderStorage.save(context, list)
        }
        val createNewFolder: () -> Unit = {
            val f = VoidFolder(
                id = "f_${System.currentTimeMillis()}",
                name = "Folder ${folders.size + 1}",
                pkgs = emptyList()
            )
            saveFolders(folders + f)
            openFolderId = f.id
        }
        LaunchedEffect(showDrawer) {
            if (showDrawer) openFolderId = null
        }
        LaunchedEffect(homeResetTick) {
            if (homeResetTick > 0) openFolderId = null
        }
        BackHandler(enabled = openFolderId != null) {
            openFolderId = null
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (editMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (swapPkg != null) "Tap another app to swap" else "Edit Mode • Tap 2 apps to swap",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoidGlassCard(cornerRadius = 16.dp, onClick = createNewFolder) {
                            Text("+ Folder", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                        VoidGlassCard(cornerRadius = 16.dp, onClick = onOpenSettings) {
                            Text("Settings", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                        }
                        VoidGlassCard(cornerRadius = 16.dp, onClick = { editMode = false; swapPkg = null }) {
                            Text("Done", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { pageIdx ->
                val pageApps = pages.getOrElse(pageIdx) { emptyList() }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    userScrollEnabled = false,
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (pageIdx == 0) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "void_top_widget") {
                            VoidLiveWidgetDeck(
                                timeText = timeText,
                                dateText = dateText,
                                batteryPct = batteryPct,
                                onOpenLock = onOpenLockScreen,
                                onOpenSettings = onOpenSettings,
                                onCreateFolder = createNewFolder
                            )
                        }
                        itemsIndexed(folders, key = { _, f -> "folder_${f.id}" }) { fIdx, folder ->
                            VoidSpringHomeItem(editMode = editMode, index = fIdx) {
                                VoidGlassFolderTile(
                                    folder = folder,
                                    appsByPkg = appsByPkg,
                                    iconSize = iconSize,
                                    config = config,
                                    editMode = editMode,
                                    onOpen = { openFolderId = folder.id },
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        editMode = true
                                    },
                                    onDelete = {
                                        if (openFolderId == folder.id) openFolderId = null
                                        saveFolders(folders.filterNot { it.id == folder.id })
                                    }
                                )
                            }
                        }
                    }
                    itemsIndexed(pageApps, key = { _, it -> it.pkg }) { idx, app ->
                        VoidSpringHomeItem(editMode = editMode, index = idx + folders.size) {
                            VoidHomeAppTile(
                                app = app,
                                iconSize = iconSize,
                                config = config,
                                editMode = editMode,
                                selected = swapPkg == app.pkg,
                                onTap = {
                                    if (editMode) {
                                        if (swapPkg == null) swapPkg = app.pkg
                                        else if (swapPkg == app.pkg) swapPkg = null
                                        else { swapApps(swapPkg!!, app.pkg); swapPkg = null }
                                    } else {
                                        voidLaunchApp(context, app.pkg)
                                    }
                                },
                                onLongPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    editMode = true
                                    swapPkg = app.pkg
                                },
                                onUninstall = {
                                    editMode = false; swapPkg = null
                                    voidUninstallApp(context, app.pkg)
                                }
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pages.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(pages.size) { i ->
                            Box(
                                modifier = Modifier
                                    .size(if (pagerState.currentPage == i) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (pagerState.currentPage == i) Color.White else Color.White.copy(0.36f))
                            )
                        }
                    }
                }

                // Void Pill Bar: Search + All Apps + Settings
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    VoidGlassCard(cornerRadius = 18.dp, onClick = { showDrawer = true }) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("Search", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    VoidGlassCard(cornerRadius = 18.dp, onClick = { showDrawer = true }) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                            Text("Apps", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    VoidGlassCard(cornerRadius = 18.dp, onClick = onOpenSettings) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Tune, "Void Settings", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Floating Void Dock
                VoidGlassCard(
                    modifier = Modifier.fillMaxWidth().height((dockIconSize + 24.dp).coerceAtLeast(74.dp)),
                    cornerRadius = 30.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dockApps.forEach { app ->
                            VoidHomeAppTile(
                                app = app,
                                iconSize = dockIconSize,
                                config = config.copy(showLabels = false),
                                editMode = editMode,
                                selected = swapPkg == app.pkg,
                                onTap = {
                                    if (editMode) {
                                        if (swapPkg == null) swapPkg = app.pkg
                                        else if (swapPkg == app.pkg) swapPkg = null
                                        else { swapApps(swapPkg!!, app.pkg); swapPkg = null }
                                    } else {
                                        voidLaunchApp(context, app.pkg)
                                    }
                                },
                                onLongPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    editMode = true
                                    swapPkg = app.pkg
                                },
                                onUninstall = {
                                    editMode = false; swapPkg = null
                                    voidUninstallApp(context, app.pkg)
                                },
                                modifier = Modifier.width(dockIconSize + 10.dp)
                            )
                        }
                    }
                }
            }
        }

        VoidFolderOverlay(
            folder = folders.firstOrNull { it.id == openFolderId },
            allApps = apps,
            config = config,
            onUpdateFolder = { updated ->
                saveFolders(folders.map { if (it.id == updated.id) updated else it })
            },
            onDeleteFolder = { del ->
                if (openFolderId == del.id) openFolderId = null
                saveFolders(folders.filterNot { it.id == del.id })
            },
            onDismiss = { openFolderId = null }
        )

        BackHandler(enabled = showDrawer || editMode) {
            if (showDrawer) showDrawer = false
            else { editMode = false; swapPkg = null }
        }

        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
            modifier = Modifier.fillMaxSize().zIndex(100f)
        ) {
            VoidAllAppsDrawer(
                apps = orderedApps,
                config = config,
                onDismiss = { showDrawer = false },
                onLaunch = { app ->
                    showDrawer = false
                    voidLaunchApp(context, app.pkg)
                },
                onPinToDock = { app ->
                    pinToDock(app)
                    showDrawer = false
                }
            )
        }
    }
}

@Composable
private fun VoidTopWidgetCard(
    timeText: String,
    dateText: String,
    batteryPct: Int,
    onOpenLock: () -> Unit,
    onOpenSettings: () -> Unit
) {
    VoidGlassCard(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        cornerRadius = 28.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dateText, color = Color.White.copy(0.82f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x3334D399))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.BatteryChargingFull, null, tint = Color(0xFF34D399), modifier = Modifier.size(12.dp))
                        Text("$batteryPct%", color = Color(0xFFA7F3D0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(0.14f)).clickable { onOpenLock() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, "Lock Screen", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)))).clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Tune, "Settings", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VoidHomeAppTile(
    app: VoidAppItem,
    iconSize: Dp,
    config: VoidConfig,
    editMode: Boolean,
    selected: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onUninstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected && editMode) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tileScale"
    )
    val radius = (iconSize.value * config.iconCornerPct).dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        Box(
            contentAlignment = Alignment.TopStart,
            modifier = Modifier.then(
                if (selected && editMode) Modifier.border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(radius)) else Modifier
            )
        ) {
            VoidIconView(app, iconSize, config.iconStyle, config.iconCornerPct)
            if (editMode && app.canUninstall) {
                Box(
                    modifier = Modifier
                        .offset(x = (-5).dp, y = (-5).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF453A))
                        .border(1.dp, Color.White, CircleShape)
                        .clickable { onUninstall() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
                }
            }
        }
        if (config.showLabels) {
            Text(
                text = app.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(shadow = Shadow(Color.Black.copy(0.60f), Offset(0f, 1.5f), 4f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
