package com.ios.safari.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Subtle Contour Glow rim overlay drawn around floating liquid glass cards.
 */
@Composable
fun ContourGlowOverlay(
    glowColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    touchPoint: Offset = Offset.Unspecified
) {
    Canvas(modifier = modifier) {
        if (touchPoint != Offset.Unspecified) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (isDark) 0.24f else 0.34f),
                        Color.Transparent
                    ),
                    center = touchPoint,
                    radius = size.maxDimension * 0.65f
                ),
                radius = size.maxDimension * 0.65f,
                center = touchPoint
            )
        }
    }
}
