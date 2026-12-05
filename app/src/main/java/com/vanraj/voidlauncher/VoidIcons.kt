package com.vanraj.voidlauncher
import androidx.compose.ui.platform.LocalContext

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun VoidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    dark: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (dark) {
        Brush.linearGradient(listOf(Color(0xAA171B26), Color(0x990D1018)))
    } else {
        Brush.linearGradient(listOf(Color(0x52FFFFFF), Color(0x28FFFFFF)))
    }
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.30f else 0.62f),
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = if (dark) 0.18f else 0.40f)
        )
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderBrush, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        content = content
    )
}

@Composable
fun VoidIconView(
    app: VoidAppItem,
    size: Dp,
    style: VoidIconStyle,
    cornerPct: Float = 0.27f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val radius = (size.value * cornerPct.coerceIn(0.08f, 0.50f)).dp
    val shape = RoundedCornerShape(radius)

    when (style) {
        VoidIconStyle.DARK -> {
            val customIcon = remember(app.pkg, app.name) {
                VoidAssets.loadVoidAppIcon(context, app.pkg, app.name, dark = true)
            }
            if (customIcon != null) {
                Box(
                    modifier = modifier
                        .size(size)
                        .clip(shape)
                        .border(0.75.dp, Color.White.copy(0.20f), shape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = customIcon,
                        contentDescription = app.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                val darkMatrix = remember { ColorMatrix().apply { setToSaturation(0.85f) } }
                Box(
                    modifier = modifier
                        .size(size)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(Color(0xFF202430), Color(0xFF10131C))))
                        .border(0.85.dp, Color.White.copy(0.22f), shape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.name,
                        contentScale = ContentScale.Crop,
                        colorFilter = ColorFilter.colorMatrix(darkMatrix),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((size.value * 0.11f).dp)
                            .clip(RoundedCornerShape((radius.value * 0.72f).dp))
                    )
                }
            }
        }

        VoidIconStyle.LIGHT -> {
            val customIcon = remember(app.pkg, app.name) {
                VoidAssets.loadVoidAppIcon(context, app.pkg, app.name, dark = false)
            }
            if (customIcon != null) {
                Box(
                    modifier = modifier
                        .size(size)
                        .clip(shape)
                        .border(0.75.dp, Color.White.copy(0.55f), shape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = customIcon,
                        contentDescription = app.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Box(
                    modifier = modifier
                        .size(size)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(Color(0xFFF4F6FA), Color(0xFFDDE3EE))))
                        .border(0.85.dp, Color.White.copy(0.80f), shape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((size.value * 0.11f).dp)
                            .clip(RoundedCornerShape((radius.value * 0.72f).dp))
                    )
                }
            }
        }

        VoidIconStyle.GLASS -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(Color.White.copy(0.30f), Color.White.copy(0.10f), Color.White.copy(0.22f))))
                    .border(
                        1.15.dp,
                        Brush.linearGradient(listOf(Color.White.copy(0.76f), Color.White.copy(0.18f), Color.White.copy(0.50f))),
                        shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((size.value * 0.08f).dp)
                        .clip(RoundedCornerShape((radius.value * 0.76f).dp))
                )
            }
        }

        VoidIconStyle.ORIGINAL -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .border(0.7.dp, Color.White.copy(0.20f), shape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
