package com.vanraj.ios26

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun VoidCustomizationCard() {
    val context = LocalContext.current
    val v = VoidThemeBus.state.value
    fun save(next: VoidDesignState) = VoidThemeBus.update(context, next)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.11f))
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Void Redesign (Ad-Free)", color = Color(0xFF38BDF8), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Dark/Light icons, Prism, Drawer & Fingerprint", color = Color.White.copy(0.70f), fontSize = 11.sp)
            }
            Switch(checked = v.enabled, onCheckedChange = { save(v.copy(enabled = it)) })
        }

        if (v.enabled) {
            Text("Icon Theme", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoidIconTheme.values().forEach { theme ->
                    val sel = v.iconTheme == theme
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Color(0xFF0EA5E9) else Color.White.copy(alpha = 0.13f))
                            .clickable { save(v.copy(iconTheme = theme)) }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text(theme.label, color = Color.White, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }

            Text("Wallpaper Mode", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoidWallpaperMode.values().forEach { mode ->
                    val sel = v.wallpaperMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Color(0xFF6366F1) else Color.White.copy(alpha = 0.13f))
                            .clickable { save(v.copy(wallpaperMode = mode)) }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text(mode.label, color = Color.White, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }

            Text("Icon Roundness: ${(v.iconCornerPercent * 100).toInt()}%", color = Color(0xFFE0F2FE), fontSize = 12.sp)
            Slider(
                value = v.iconCornerPercent,
                onValueChange = { save(v.copy(iconCornerPercent = it.coerceIn(0.14f, 0.50f))) },
                valueRange = 0.14f..0.50f
            )

            if (v.wallpaperMode != VoidWallpaperMode.SYSTEM) {
                Text("Spatial Tilt Strength: ${(v.spatialTiltStrength * 100).toInt()}%", color = Color(0xFFE0F2FE), fontSize = 12.sp)
                Slider(
                    value = v.spatialTiltStrength,
                    onValueChange = { save(v.copy(spatialTiltStrength = it.coerceIn(0f, 1.5f))) },
                    valueRange = 0f..1.5f
                )
            }

            VoidToggleRow("Swipe-Up App Drawer", v.appDrawerEnabled) { save(v.copy(appDrawerEnabled = it)) }
            VoidToggleRow("A-Z Fast Scroller", v.drawerFastScroller) { save(v.copy(drawerFastScroller = it)) }
            VoidToggleRow("Dark Drawer Background", v.drawerDarkSheet) { save(v.copy(drawerDarkSheet = it)) }
            VoidToggleRow("Lock Fingerprint Icon", v.showFingerprintIcon) { save(v.copy(showFingerprintIcon = it)) }
        }
    }
}

@Composable
private fun VoidToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
