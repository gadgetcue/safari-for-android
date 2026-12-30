package com.ios.safari.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.sign

/**
 * The bounce of [iosBounce] as the overscroll of every list, row and pager in the app, in place of
 * Android's stretch.
 */
data class RubberBandFactory(private val density: Density) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = RubberBandEffect(with(density) { 220.dp.toPx() })
}

private class RubberBandEffect(private val limit: Float) : OverscrollEffect {
    /** How far the finger has gone past the end. */
    private var past by mutableStateOf(Offset.Zero)

    override val isInProgress: Boolean get() = past != Offset.Zero

    override val node: DelegatableNode = object : androidx.compose.ui.Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placed = measurable.measure(constraints)
            return layout(placed.width, placed.height) {
                placed.placeWithLayer(0, 0) {
                    translationX = rubberBand(past.x, limit)
                    translationY = rubberBand(past.y, limit)
                }
            }
        }
    }

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        // Coming back, the list stays put until the pull is used up
        fun unwind(have: Float, move: Float): Float {
            if (have == 0f || move == 0f || move.sign == have.sign) return 0f
            val after = have + move
            return if (after.sign != have.sign) -have else move
        }
        val back = Offset(unwind(past.x, delta.x), unwind(past.y, delta.y))
        past += back
        val rest = delta - back
        val used = performScroll(rest)
        val over = rest - used
        if (source == NestedScrollSource.UserInput) past += over
        return back + used + if (source == NestedScrollSource.UserInput) over else Offset.Zero
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val left = if (past == Offset.Zero) velocity - performFling(velocity) else velocity
        // Pulled past the end, or flung into it: spring back without bouncing over
        val across = kotlin.math.abs(past.x) > kotlin.math.abs(past.y) || (past == Offset.Zero && kotlin.math.abs(left.x) > kotlin.math.abs(left.y))
        val from = if (across) past.x else past.y
        val speed = (if (across) left.x else left.y) * 0.3f
        if (from == 0f && speed == 0f) return
        animate(from, 0f, speed, spring(dampingRatio = 1f, stiffness = 200f)) { value, _ ->
            past = if (across) Offset(value, 0f) else Offset(0f, value)
        }
        past = Offset.Zero
    }
}
