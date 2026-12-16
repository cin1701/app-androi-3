package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.example.ui.theme.LocalAppDarkTheme

/**
 * iPhone-inspired soft ambient gradient backdrop using smooth radial gradients
 * (no offscreen RenderEffect blur so compositing remains crisp across all devices).
 */
@Composable
fun AmbientGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val darkTheme = LocalAppDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val baseBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF080D11),
                Color(0xFF0D161B),
                Color(0xFF091116)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE9F2F7),
                Color(0xFFF3F6FA),
                Color(0xFFEAF3F0)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-90).dp, y = (-70).dp)
                .size(320.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = if (darkTheme) 0.24f else 0.16f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 90.dp, y = 60.dp)
                .size(300.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = if (darkTheme) 0.16f else 0.15f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-100).dp, y = 120.dp)
                .size(280.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            secondary.copy(alpha = if (darkTheme) 0.14f else 0.11f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 80.dp, y = 70.dp)
                .size(320.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            tertiary.copy(alpha = if (darkTheme) 0.13f else 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )

        content()
    }
}

@Composable
fun glassContainerColor(alphaOverride: Float? = null): Color {
    val darkTheme = LocalAppDarkTheme.current
    return if (darkTheme) {
        Color(0xFF162026).copy(alpha = alphaOverride ?: 0.82f)
    } else {
        Color.White.copy(alpha = alphaOverride ?: 0.84f)
    }
}

@Composable
fun glassInnerContainerColor(): Color {
    val darkTheme = LocalAppDarkTheme.current
    return if (darkTheme) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color(0xFFF3F7FA).copy(alpha = 0.82f)
    }
}

@Composable
fun glassBorderBrush(accentColor: Color? = null): Brush {
    val darkTheme = LocalAppDarkTheme.current
    return if (darkTheme) {
        Brush.linearGradient(
            colors = listOf(
                (accentColor ?: Color.White).copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.09f),
                Color.White.copy(alpha = 0.15f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                (accentColor ?: Color(0xFFCBD5E1)).copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.78f)
            )
        )
    }
}

/**
 * Reusable iPhone-style frosted glass card without elevation shadow bleed.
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
    val darkTheme = LocalAppDarkTheme.current
    val baseFill = tintColor ?: glassContainerColor()
    val sheenBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.06f),
                Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.36f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = baseFill,
        shadowElevation = 0.dp,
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
 * Lighter glass container for clickable rows, pill switchers, and floating docks.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    tintColor: Color? = null,
    shadowElevation: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val darkTheme = LocalAppDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val fill = tintColor ?: glassContainerColor(alphaOverride = if (darkTheme) 0.78f else 0.82f)
    Surface(
        modifier = modifier.clip(shape),
        shape = shape,
        color = fill,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, glassBorderBrush()),
        content = content
    )
}

/**
 * Modifier adding a subtle specular glass rim highlight on custom gradient hero panels.
 */
fun Modifier.glassSpecularBorder(
    cornerRadius: Dp = 26.dp,
    topAlpha: Float = 0.45f,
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
