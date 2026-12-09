package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * iPhone-inspired soft ambient mesh/bokeh background so frosted glass panels
 * naturally reveal depth, color tint, and specular highlights without muddying text.
 */
@Composable
fun AmbientGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val baseBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF070C10),
                Color(0xFF0B1418),
                Color(0xFF091015)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFEAF2F6),
                Color(0xFFF3F6FA),
                Color(0xFFEBF3F0)
            )
        )
    }

    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
    ) {
        // Ambient luminous orbs behind frosted glass surfaces
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(blurMod)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-70).dp, y = (-50).dp)
                    .size(280.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = if (darkTheme) 0.34f else 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 80.dp, y = 70.dp)
                    .size(260.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = if (darkTheme) 0.22f else 0.22f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-80).dp, y = 110.dp)
                    .size(240.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                secondary.copy(alpha = if (darkTheme) 0.20f else 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 60.dp, y = 50.dp)
                    .size(300.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                tertiary.copy(alpha = if (darkTheme) 0.18f else 0.15f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        content()
    }
}

@Composable
fun glassContainerColor(alphaOverride: Float? = null): Color {
    val darkTheme = isSystemInDarkTheme()
    return if (darkTheme) {
        Color(0xFF172227).copy(alpha = alphaOverride ?: 0.68f)
    } else {
        Color.White.copy(alpha = alphaOverride ?: 0.72f)
    }
}

@Composable
fun glassInnerContainerColor(): Color {
    val darkTheme = isSystemInDarkTheme()
    return if (darkTheme) {
        Color.White.copy(alpha = 0.07f)
    } else {
        Color.White.copy(alpha = 0.56f)
    }
}

@Composable
fun glassBorderBrush(accentColor: Color? = null): Brush {
    val darkTheme = isSystemInDarkTheme()
    return if (darkTheme) {
        Brush.linearGradient(
            colors = listOf(
                (accentColor ?: Color.White).copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.07f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                (accentColor ?: Color.White).copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.65f)
            )
        )
    }
}

/**
 * Reusable iPhone-style frosted glass card with translucent fill, specular sheen,
 * and crisp hairline highlight border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tintColor: Color? = null,
    accentBorderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val darkTheme = isSystemInDarkTheme()
    val baseFill = tintColor ?: glassContainerColor()
    val sheenBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.20f)
            )
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = baseFill,
        shadowElevation = if (darkTheme) 6.dp else 4.dp,
        border = BorderStroke(1.dp, glassBorderBrush(accentBorderColor))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(sheenBrush)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Lighter glass container for clickable rows, pill switchers, and nested sub-cards.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    tintColor: Color? = null,
    shadowElevation: Dp = 2.dp,
    content: @Composable () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val fill = tintColor ?: glassContainerColor(alphaOverride = if (darkTheme) 0.60f else 0.66f)
    Surface(
        modifier = modifier,
        shape = shape,
        color = fill,
        shadowElevation = shadowElevation,
        border = BorderStroke(0.9.dp, glassBorderBrush()),
        content = content
    )
}

/**
 * Modifier adding a subtle specular glass rim highlight on custom gradient hero panels.
 */
fun Modifier.glassSpecularBorder(
    cornerRadius: Dp = 26.dp,
    topAlpha: Float = 0.48f,
    bottomAlpha: Float = 0.14f
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = topAlpha),
                Color.White.copy(alpha = bottomAlpha),
                Color.White.copy(alpha = topAlpha * 0.55f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(width = 1.2.dp.toPx())
    )
}
