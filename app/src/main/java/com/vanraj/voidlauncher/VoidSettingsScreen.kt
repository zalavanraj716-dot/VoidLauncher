package com.vanraj.voidlauncher

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun VoidSettingsScreen(
    config: VoidConfig,
    onUpdateConfig: (VoidConfig) -> Unit,
    onOpenVault: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xF6090C14), Color(0xFA101522), Color(0xFC07090F))))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Void Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Ad-Free Custom Launcher", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                VoidGlassCard(cornerRadius = 18.dp, onClick = onDismiss) {
                    Text("Done", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }

            // Set Default Home Launcher Button
            VoidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Home, null, tint = Color(0xFF34D399), modifier = Modifier.size(22.dp))
                        Column {
                            Text("Set as Default Launcher", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Open Android Home app settings", color = Color.White.copy(0.68f), fontSize = 11.sp)
                        }
                    }
                    Text("Open", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Icons Section
            VoidSettingsCard("Privacy & Void Vault") {
                VoidGlassCard(cornerRadius = 18.dp, onClick = onOpenVault, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Hidden Apps & App Lock", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("4-અંકના PIN વડે એપ્સ છુપાવો અને લોક કરો", color = Color.White.copy(0.68f), fontSize = 11.sp)
                        }
                        Text("Open", color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            VoidSettingsCard("Icons & Appearance") {
                VoidChipRow(
                    items = VoidIconStyle.values().map { it to it.label },
                    selected = config.iconStyle,
                    onSelect = { onUpdateConfig(config.copy(iconStyle = it)) }
                )
                Text("Icon Size: ${config.iconSizeDp.toInt()} dp", color = Color.White, fontSize = 12.sp)
                Slider(config.iconSizeDp, { onUpdateConfig(config.copy(iconSizeDp = it.coerceIn(40f, 72f))) }, valueRange = 40f..72f)
                Text("Icon Roundness: ${(config.iconCornerPct * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(config.iconCornerPct, { onUpdateConfig(config.copy(iconCornerPct = it.coerceIn(0.14f, 0.50f))) }, valueRange = 0.14f..0.50f)
                VoidSwitchRow("Show App Labels", config.showLabels) { onUpdateConfig(config.copy(showLabels = it)) }
            }

            // Wallpaper & Motion
            VoidSettingsCard("Wallpaper & Spatial Motion") {
                VoidChipRow(
                    items = VoidWallpaperStyle.values().map { it to it.label },
                    selected = config.wallpaperStyle,
                    onSelect = { onUpdateConfig(config.copy(wallpaperStyle = it)) }
                )
                Text("Spatial Tilt Strength: ${(config.spatialTilt * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(config.spatialTilt, { onUpdateConfig(config.copy(spatialTilt = it.coerceIn(0f, 1.5f))) }, valueRange = 0f..1.5f)
                if (config.wallpaperStyle == VoidWallpaperStyle.PRISM) {
                    Text("Prism Wave Speed: ${String.format("%.1fx", config.prismSpeed)}", color = Color.White, fontSize = 12.sp)
                    Slider(config.prismSpeed, { onUpdateConfig(config.copy(prismSpeed = it.coerceIn(0.2f, 2f))) }, valueRange = 0.2f..2f)
                }
            }

            // Lock Screen
            VoidSettingsCard("Void Lock Screen") {
                VoidChipRow(
                    items = VoidClockStyle.values().map { it to it.label },
                    selected = config.clockStyle,
                    onSelect = { onUpdateConfig(config.copy(clockStyle = it)) }
                )
                VoidSwitchRow("Glowing Fingerprint Sensor", config.showFingerprint) { onUpdateConfig(config.copy(showFingerprint = it)) }
            }

            // Home Grid & App Drawer
            VoidSettingsCard("Home Grid & All Apps Drawer") {
                Text("Columns", color = Color.White.copy(0.84f), fontSize = 12.sp)
                VoidChipRow(
                    items = listOf(3, 4, 5, 6).map { it to "$it Cols" },
                    selected = config.gridCols,
                    onSelect = { onUpdateConfig(config.copy(gridCols = it)) }
                )
                Text("Rows", color = Color.White.copy(0.84f), fontSize = 12.sp)
                VoidChipRow(
                    items = listOf(4, 5, 6, 7).map { it to "$it Rows" },
                    selected = config.gridRows,
                    onSelect = { onUpdateConfig(config.copy(gridRows = it)) }
                )
                VoidSwitchRow("Dark Drawer Background", config.darkDrawer) { onUpdateConfig(config.copy(darkDrawer = it)) }
                VoidSwitchRow("A-Z Fast Scroller Rail", config.fastScroller) { onUpdateConfig(config.copy(fastScroller = it)) }
            }

            // Reset Defaults
            VoidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                onClick = { onUpdateConfig(VoidConfig()) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset to Default Void Settings", color = Color(0xFFFACC15), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VoidSettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    VoidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Color(0xFF38BDF8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun <T> VoidChipRow(items: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (value, label) ->
            val isSel = value == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSel) Color(0xFF0EA5E9) else Color.White.copy(0.12f))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 13.dp, vertical = 8.dp)
            ) {
                Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun VoidSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White.copy(0.92f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
