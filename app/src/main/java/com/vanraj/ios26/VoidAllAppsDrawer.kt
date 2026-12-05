package com.vanraj.ios26

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoidAllAppsDrawer(
    apps: List<HomeAppItem>,
    voidState: VoidDesignState = LocalVoidDesign.current,
    columns: Int = 4,
    iconSize: Dp = 56.dp,
    onDismiss: () -> Unit,
    onLaunchApp: (HomeAppItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()

    var query by remember { mutableStateOf("") }
    var menuApp by remember { mutableStateOf<HomeAppItem?>(null) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var bubbleYpx by remember { mutableFloatStateOf(0f) }

    val sortedApps = remember(apps) {
        apps.sortedBy { it.name.trim().lowercase() }
    }
    val predictions = remember(apps) {
        apps.take(columns.coerceIn(4, 5))
    }
    val filteredApps = remember(sortedApps, query) {
        if (query.isBlank()) sortedApps
        else sortedApps.filter {
            it.name.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true)
        }
    }

    val letterIndexMap = remember(filteredApps, query) {
        val headerOffset = if (query.isBlank() && predictions.isNotEmpty()) 2 else 0
        val map = linkedMapOf<Char, Int>()
        filteredApps.forEachIndexed { idx, app ->
            val first = app.name.trim().firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (first in 'A'..'Z') first else '#'
            if (key !in map) map[key] = idx + headerOffset
        }
        map
    }
    val alphabet = remember { listOf('#') + ('A'..'Z').toList() }

    val sheetBg = if (voidState.drawerDarkSheet) {
        Brush.verticalGradient(listOf(Color(0xEE0B0D14), Color(0xF5111420), Color(0xFA090B10)))
    } else {
        Brush.verticalGradient(listOf(Color(0xEBEEF2F8), Color(0xF2E5EAF2)))
    }
    val primaryText = if (voidState.drawerDarkSheet) Color.White else Color(0xFF141822)
    val subText = if (voidState.drawerDarkSheet) Color.White.copy(alpha = 0.64f) else Color(0xFF4A5466)
    val pillBg = if (voidState.drawerDarkSheet) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val pillBorder = if (voidState.drawerDarkSheet) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(sheetBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top swipe handle + Close pill
            Box(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(42.dp)
                        .height(4.5.dp)
                        .clip(CircleShape)
                        .background(primaryText.copy(alpha = 0.32f))
                        .clickable { onDismiss() }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.8.dp, pillBorder, CircleShape)
                        .clickable { onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Close", color = primaryText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Void Search Bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps...", color = subText, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = subText, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = subText,
                            modifier = Modifier.size(19.dp).clickable { query = "" }
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        filteredApps.firstOrNull()?.let { app ->
                            onLaunchApp(app)
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText,
                    focusedContainerColor = pillBg,
                    unfocusedContainerColor = pillBg,
                    focusedBorderColor = Color(0xFF38BDF8),
                    unfocusedBorderColor = pillBorder
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Main Grid + A-Z Fast Scroller
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val endPad = if (voidState.drawerFastScroller && query.isBlank()) 24.dp else 0.dp

                if (filteredApps.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No apps found for \"$query\"", color = subText, fontSize = 14.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns.coerceIn(3, 6)),
                        contentPadding = PaddingValues(start = 2.dp, end = endPad, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Predictions Row (Void / Launcher3 Style)
                        if (query.isBlank() && predictions.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "void_predictions_card") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(pillBg)
                                        .border(0.9.dp, pillBorder, RoundedCornerShape(24.dp))
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Suggestions",
                                        color = subText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        predictions.forEach { predApp ->
                                            VoidDrawerAppTile(
                                                app = predApp,
                                                iconSize = (iconSize.value * 0.92f).dp,
                                                textColor = primaryText,
                                                theme = voidState.iconTheme,
                                                cornerPercent = voidState.iconCornerPercent,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onLaunchApp(predApp) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuApp = predApp
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            item(span = { GridItemSpan(maxLineSpan) }, key = "void_all_apps_divider") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("All Apps (${filteredApps.size})", color = subText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Box(Modifier.weight(1f).height(0.8.dp).background(pillBorder))
                                }
                            }
                        }

                        items(filteredApps, key = { it.pkg }) { app ->
                            VoidDrawerAppTile(
                                app = app,
                                iconSize = iconSize,
                                textColor = primaryText,
                                theme = voidState.iconTheme,
                                cornerPercent = voidState.iconCornerPercent,
                                onClick = { onLaunchApp(app) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuApp = app
                                }
                            )
                        }
                    }
                }
                // Right-Edge Interactive A-Z Fast Scroller Rail
                if (voidState.drawerFastScroller && query.isBlank() && filteredApps.isNotEmpty()) {
                    var railHeightPx by remember { mutableFloatStateOf(1f) }
                    val curMap by rememberUpdatedState(letterIndexMap)

                    fun selectAtY(yPx: Float) {
                        val frac = (yPx / railHeightPx.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
                        val idx = (frac * alphabet.size).toInt().coerceIn(0, alphabet.lastIndex)
                        val chosen = alphabet[idx]
                        bubbleYpx = yPx
                        if (activeLetter != chosen) {
                            activeLetter = chosen
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val targetIdx = curMap[chosen]
                                ?: alphabet.drop(idx).firstNotNullOfOrNull { curMap[it] }
                                ?: curMap.values.lastOrNull()
                            if (targetIdx != null) {
                                scope.launch { gridState.scrollToItem(targetIdx) }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(22.dp)
                            .fillMaxHeight(0.92f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillBg.copy(alpha = 0.55f))
                            .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                            .pointerInput(alphabet) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    selectAtY(down.position.y)
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch == null || !ch.pressed) {
                                            activeLetter = null
                                            break
                                        }
                                        ch.consume()
                                        selectAtY(ch.position.y)
                                    }
                                }
                            }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        alphabet.forEach { ch ->
                            val isHit = activeLetter == ch
                            val hasApps = ch in letterIndexMap
                            Text(
                                text = ch.toString(),
                                color = when {
                                    isHit -> Color(0xFF38BDF8)
                                    hasApps -> primaryText.copy(alpha = 0.85f)
                                    else -> subText.copy(alpha = 0.34f)
                                },
                                fontSize = if (isHit) 11.sp else 8.5.sp,
                                fontWeight = if (isHit) FontWeight.ExtraBold else FontWeight.SemiBold,
                                lineHeight = 9.sp
                            )
                        }
                    }

                    // Floating Void Fast-Scroller Letter Bubble
                    val density = LocalDensity.current
                    val bubbleOffsetY = (bubbleYpx - with(density) { 28.dp.toPx() }).roundToInt().coerceAtLeast(0)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeLetter != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.78f),
                        exit = fadeOut() + scaleOut(targetScale = 0.82f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 36.dp)
                            .offset { IntOffset(0, bubbleOffsetY) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(topStart = 27.dp, topEnd = 27.dp, bottomStart = 27.dp, bottomEnd = 6.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))))
                                .border(1.2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(topStart = 27.dp, topEnd = 27.dp, bottomStart = 27.dp, bottomEnd = 6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeLetter?.toString().orEmpty(),
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Quick Long-Press App Action Sheet (App Info / Uninstall)
        menuApp?.let { target ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { menuApp = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xF2151824))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
                        .clickable(enabled = false) {}
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    VoidThemedAppIcon(app = target, size = 54.dp, theme = voidState.iconTheme, cornerPercent = voidState.iconCornerPercent)
                    Text(target.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                menuApp = null
                                voidOpenAppInfo(context, target.pkg)
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(19.dp))
                        Text("App Info", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (target.canUninstall) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x33FF453A))
                                .clickable {
                                    menuApp = null
                                    voidUninstallApp(context, target.pkg)
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFFF453A), modifier = Modifier.size(19.dp))
                            Text("Uninstall", color = Color(0xFFFF6961), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VoidDrawerAppTile(
    app: HomeAppItem,
    iconSize: Dp,
    textColor: Color,
    theme: VoidIconTheme,
    cornerPercent: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 3.dp, horizontal = 2.dp)
    ) {
        VoidThemedAppIcon(app = app, size = iconSize, theme = theme, cornerPercent = cornerPercent)
        Text(
            text = app.name,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun voidOpenAppInfo(context: Context, pkg: String) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun voidUninstallApp(context: Context, pkg: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { voidOpenAppInfo(context, pkg) }
}
