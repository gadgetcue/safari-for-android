package com.ios.safari.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.sign


/**
 * The bounce of iOS: past either end the list follows the finger with growing resistance and
 * springs back, and a flick that reaches an end carries over it. Goes before the scroll modifier,
 * whose own stretch is then turned off.
 */
@Composable
fun Modifier.iosBounce(): Modifier {
    val density = LocalDensity.current
    val limit = with(density) { 220.dp.toPx() }
    // How far the finger has gone past the end
    val past = remember { mutableFloatStateOf(0f) }
    val connection = remember(limit) {
        object : NestedScrollConnection {
            var distance by past

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Coming back, the list stays put until the pull is used up
                if (distance == 0f || available.y == 0f || available.y.sign == distance.sign) return Offset.Zero
                val before = distance
                val after = before + available.y
                distance = if (after.sign != before.sign) 0f else after
                return Offset(0f, distance - before)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                distance += available.y
                return Offset(0f, available.y)
            }

            private suspend fun settle(velocity: Float) {
                animate(distance, 0f, velocity, spring(dampingRatio = 1f, stiffness = 220f)) { value, _ -> distance = value }
                distance = 0f
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (distance == 0f) return Velocity.Zero
                settle(available.y * 0.3f)
                return available
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y != 0f) settle(available.y * 0.3f)
                return available
            }
        }
    }
    return nestedScroll(connection).graphicsLayer { translationY = rubberBand(past.floatValue, limit) }
}
