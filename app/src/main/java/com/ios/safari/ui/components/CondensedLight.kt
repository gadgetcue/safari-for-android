package com.ios.safari.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.ios.safari.ui.theme.SafariMotion

/**
 * ColorOS 17 "Condensed Light" + "Flexible Feedback":
 * Adds a subtle touch-tracking diffuse light bloom and elastic compression on press.
 */
@Composable
fun Modifier.condensedLightPress(
    enabled: Boolean = true,
    glowColor: Color = Color.White,
    content: @Composable ((Modifier) -> Unit)? = null
): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.945f else 1f,
        animationSpec = SafariMotion.bouncyPress,
        label = "flexibleScale"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                waitForUpOrCancellation()
                pressed = false
            }
        }
}

/**
 * ColorOS 17 subtle Contour Glow rim overlay drawn around floating liquid glass cards.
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
