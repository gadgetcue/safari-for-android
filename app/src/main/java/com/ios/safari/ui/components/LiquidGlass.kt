package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.liquiddroid.portable.RuneBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * The web page as LiquidDroid records it, for the glass drawn beside it, never inside it.
 * Null means there is nothing to sample, and surfaces fall back to a tinted fill.
 */
val LocalGlassSource = staticCompositionLocalOf<RuneBackdrop?> { null }

/** True where the bars float over a live web page, which shows through them. */
val LocalOverWebPage = staticCompositionLocalOf { false }

/** Resistance that grows with distance, so a pull never travels further than [limit]. */
fun rubberBand(distance: Float, limit: Float): Float =
    if (limit <= 0f) 0f else distance.sign * limit * (1f - 1f / (abs(distance) * 0.55f / limit + 1f))

/**
 * Interactive glass: swells under the finger, leans and stretches towards it, then springs back.
 * Only watches the pointer, so clicks and drags underneath keep working.
 */
@Composable
fun Modifier.liquidPress(enabled: Boolean = true): Modifier {
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val limit = with(LocalDensity.current) { 14.dp.toPx() }
    // Measured on iOS: a control gains about the same few points however big it is, so a round
    // button swells by a third and a long bar hardly at all
    val gain = with(LocalDensity.current) { 16.dp.toPx() }
    if (!enabled) return this
    return this
        .pointerInput(limit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                scope.launch { press.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 520f)) }
                do {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                        .firstOrNull { it.id == down.id } ?: break
                    val moved = change.position - down.position
                    scope.launch { pull.snapTo(Offset(rubberBand(moved.x, limit), rubberBand(moved.y, limit))) }
                } while (change.pressed)
                scope.launch { press.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 380f)) }
                scope.launch { pull.animateTo(Offset.Zero, spring(dampingRatio = 0.82f, stiffness = 360f)) }
            }
        }
        .graphicsLayer {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val swell = 1f + (gain / maxOf(w, h)).coerceAtMost(0.34f) * press.value
            val x = abs(pull.value.x) / w
            val y = abs(pull.value.y) / h
            scaleX = swell + x * 0.6f - y * 0.3f
            scaleY = swell + y * 0.6f - x * 0.3f
            translationX = pull.value.x * 0.5f
            translationY = pull.value.y * 0.5f
        }
}
