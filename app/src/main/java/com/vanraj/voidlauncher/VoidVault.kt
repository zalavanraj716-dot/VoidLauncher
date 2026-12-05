package com.vanraj.voidlauncher

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest

enum class VoidPinMode { UNLOCK_APP, OPEN_VAULT, SET_PIN }

object VoidVaultStorage {
    private const val PREF = "void_vault_store"
    private const val KEY_HIDDEN = "hidden_pkgs"
    private const val KEY_LOCKED = "locked_pkgs"
    private const val KEY_PIN = "pin_sha256"

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(("void_salt_" + pin).toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hasPin(context: Context): Boolean =
        !context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_PIN, "").isNullOrBlank()

    fun setPin(context: Context, pin: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_PIN, hashPin(pin)).apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val saved = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_PIN, "") ?: ""
        return saved.isNotEmpty() && saved == hashPin(pin)
    }

    fun loadHidden(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_HIDDEN, "") ?: ""
        return raw.split(",").filter { it.isNotBlank() }.toSet()
    }

    fun saveHidden(context: Context, pkgs: Set<String>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_HIDDEN, pkgs.joinToString(",")).apply()
    }

    fun loadLocked(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_LOCKED, "") ?: ""
        return raw.split(",").filter { it.isNotBlank() }.toSet()
    }

    fun saveLocked(context: Context, pkgs: Set<String>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_LOCKED, pkgs.joinToString(",")).apply()
    }
}

@Composable
fun VoidPinDialog(
    visible: Boolean,
    mode: VoidPinMode,
    subtitle: String = "",
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.90f),
        exit = fadeOut() + scaleOut(targetScale = 0.90f)
    ) {
        var digits by remember(visible, mode) { mutableStateOf("") }
        var firstPin by remember(visible, mode) { mutableStateOf<String?>(null) }
        var errorMsg by remember(visible, mode) { mutableStateOf("") }

        val title = when (mode) {
            VoidPinMode.SET_PIN -> if (firstPin == null) "4-ank no navo PIN set karo" else "PIN fari nakho (Confirm)"
            VoidPinMode.OPEN_VAULT -> "Hidden & App Lock kholo"
            VoidPinMode.UNLOCK_APP -> "App Lock PIN nakho"
        }

        fun onDigit(d: String) {
            if (digits.length >= 4) return
            errorMsg = ""
            val next = digits + d
            digits = next
            if (next.length == 4) {
                if (mode == VoidPinMode.SET_PIN) {
                    if (firstPin == null) {
                        firstPin = next
                        digits = ""
                    } else if (firstPin == next) {
                        VoidVaultStorage.setPin(context, next)
                        onSuccess()
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        errorMsg = "PIN match thato nathi, fari try karo"
                        firstPin = null
                        digits = ""
                    }
                } else {
                    if (VoidVaultStorage.verifyPin(context, next)) {
                        onSuccess()
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        errorMsg = "Khoto PIN"
                        digits = ""
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(0.74f))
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
                    .fillMaxWidth(0.86f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(30.dp))
                    Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, color = Color.White.copy(0.70f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(4) { i ->
                            val filled = i < digits.length
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) Color(0xFF38BDF8) else Color.White.copy(0.18f))
                                    .border(1.dp, Color.White.copy(0.45f), CircleShape)
                            )
                        }
                    }
                    if (errorMsg.isNotEmpty()) {
                        Text(errorMsg, color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("C", "0", "⌫")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                row.forEach { key ->
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(0.12f))
                                            .border(0.9.dp, Color.White.copy(0.24f), CircleShape)
                                            .clickable {
                                                when (key) {
                                                    "C" -> onDismiss()
                                                    "⌫" -> if (digits.isNotEmpty()) digits = digits.dropLast(1)
                                                    else -> onDigit(key)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = key,
                                            color = if (key == "C") Color(0xFFF87171) else Color.White,
                                            fontSize = if (key == "C") 16.sp else 22.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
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
fun VoidVaultManagerScreen(
    apps: List<VoidAppItem>,
    config: VoidConfig,
    hiddenPkgs: Set<String>,
    lockedPkgs: Set<String>,
    onHiddenChange: (Set<String>) -> Unit,
    onLockedChange: (Set<String>) -> Unit,
    onRequestChangePin: () -> Unit,
    onLaunchApp: (VoidAppItem) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEB060912))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Void Vault", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Hidden (${hiddenPkgs.size}) • Locked (${lockedPkgs.size})", color = Color.White.copy(0.68f), fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    VoidGlassCard(cornerRadius = 16.dp, onClick = onRequestChangePin) {
                        Text("Change PIN", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp).clip(CircleShape)
                            .background(Color.White.copy(0.14f))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Hidden Apps", "App Lock").forEachIndexed { idx, label ->
                    val selected = tab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Color(0xFF0EA5E9).copy(0.32f) else Color.White.copy(0.08f))
                            .border(1.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(0.18f), RoundedCornerShape(16.dp))
                            .clickable { tab = idx }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (idx == 0) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                                null,
                                tint = if (selected) Color(0xFF38BDF8) else Color.White.copy(0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            val sortedApps = remember(apps, tab, hiddenPkgs, lockedPkgs) {
                val activeSet = if (tab == 0) hiddenPkgs else lockedPkgs
                apps.sortedWith(compareByDescending<VoidAppItem> { it.pkg in activeSet }.thenBy { it.name.lowercase() })
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedApps, key = { it.pkg }) { app ->
                    val checked = if (tab == 0) app.pkg in hiddenPkgs else app.pkg in lockedPkgs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(if (checked) 0.14f else 0.07f))
                            .border(0.8.dp, Color.White.copy(if (checked) 0.28f else 0.12f), RoundedCornerShape(18.dp))
                            .clickable {
                                if (tab == 0 && checked) onLaunchApp(app)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoidIconView(app = app, size = 40.dp, style = config.iconStyle, cornerPct = config.iconCornerPct)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = when {
                                    tab == 0 && checked -> "Hidden app • Tap to open"
                                    tab == 1 && checked -> "Locked with PIN"
                                    else -> app.pkg
                                },
                                color = if (checked) Color(0xFF38BDF8) else Color.White.copy(0.55f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = checked,
                            onCheckedChange = { on ->
                                if (tab == 0) {
                                    onHiddenChange(if (on) hiddenPkgs + app.pkg else hiddenPkgs - app.pkg)
                                } else {
                                    onLockedChange(if (on) lockedPkgs + app.pkg else lockedPkgs - app.pkg)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
