package com.vanraj.voidlauncher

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
    val radius = (size.value * cornerPct.coerceIn(0.14f, 0.50f)).dp
    val shape = RoundedCornerShape(radius)
    val vividDarkFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.18f) })
    }
    val softLightFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.06f) })
    }

    when (style) {
        VoidIconStyle.DARK -> {
            Box(
                modifier = modifier
                    .size(size)
                    .shadow(6.dp, shape, ambientColor = Color.Black.copy(0.60f), spotColor = Color.Black.copy(0.70f))
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(Color(0xFF202532), Color(0xFF11141C), Color(0xFF090B10))))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(Color.White.copy(0.28f), Color.White.copy(0.05f), Color.White.copy(0.14f))),
                        shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = vividDarkFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((size.value * 0.11f).dp)
                        .clip(RoundedCornerShape((radius.value * 0.72f).dp))
                )
            }
        }

        VoidIconStyle.LIGHT -> {
            Box(
                modifier = modifier
                    .size(size)
                    .shadow(4.dp, shape, ambientColor = Color.Black.copy(0.24f), spotColor = Color.Black.copy(0.30f))
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEEF2F8), Color(0xFFDFE6F0))))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(Color.White.copy(0.95f), Color.White.copy(0.35f))),
                        shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = softLightFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((size.value * 0.10f).dp)
                        .clip(RoundedCornerShape((radius.value * 0.72f).dp))
                )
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
