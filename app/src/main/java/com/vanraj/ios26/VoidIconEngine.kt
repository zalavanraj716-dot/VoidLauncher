package com.vanraj.ios26

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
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
fun VoidThemedAppIcon(
    app: HomeAppItem,
    size: Dp,
    theme: VoidIconTheme = LocalVoidDesign.current.iconTheme,
    cornerPercent: Float = LocalVoidDesign.current.iconCornerPercent,
    modifier: Modifier = Modifier
) {
    val radius = (size.value * cornerPercent.coerceIn(0.14f, 0.50f)).dp
    val shape = RoundedCornerShape(radius)

    val darkColorFilter = remember {
        val cm = ColorMatrix().apply { setToSaturation(1.16f) }
        ColorFilter.colorMatrix(cm)
    }
    val lightColorFilter = remember {
        val cm = ColorMatrix().apply { setToSaturation(1.06f) }
        ColorFilter.colorMatrix(cm)
    }

    when (theme) {
        VoidIconTheme.DARK -> {
            Box(
                modifier = modifier
                    .size(size)
                    .shadow(elevation = 6.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.55f), spotColor = Color.Black.copy(alpha = 0.65f))
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1F232E), Color(0xFF11131A), Color(0xFF0A0B10))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.14f))
                        ),
                        shape = shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = darkColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((size.value * 0.11f).dp)
                        .clip(RoundedCornerShape((radius.value * 0.72f).dp))
                )
            }
        }

        VoidIconTheme.LIGHT -> {
            Box(
                modifier = modifier
                    .size(size)
                    .shadow(elevation = 4.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.30f))
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFFDFEFF), Color(0xFFEEF2F8), Color(0xFFE0E6F0))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.35f))
                        ),
                        shape = shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = lightColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((size.value * 0.10f).dp)
                        .clip(RoundedCornerShape((radius.value * 0.72f).dp))
                )
            }
        }

        VoidIconTheme.GLASS -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.22f))
                        )
                    )
                    .border(
                        width = 1.15.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.52f))
                        ),
                        shape = shape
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
                        .clip(RoundedCornerShape((radius.value * 0.78f).dp))
                )
            }
        }

        VoidIconTheme.ORIGINAL -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .border(0.7.dp, Color.White.copy(alpha = 0.22f), shape),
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
