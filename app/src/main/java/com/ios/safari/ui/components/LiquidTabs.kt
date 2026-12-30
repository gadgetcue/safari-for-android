package com.ios.safari.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ios.safari.ui.theme.SafariTheme
import kotlinx.coroutines.channels.Channel

/** [TabBarMotion] run on the screen's frames. */
@Stable
class LiquidTabsState(count: Int, selected: Int, pad: Float) {
    val motion = TabBarMotion(count, selected, pad)
    var frame by mutableStateOf(TabFrame())
        private set
    private val wake = Channel<Unit>(Channel.CONFLATED)

    fun kick() {
        wake.trySend(Unit)
    }

    /** Draws where things are now, without waiting for a frame. */
    fun show() {
        frame = motion.step(0f)
        kick()
    }

    suspend fun run() {
        for (ignored in wake) {
            var last = withFrameNanos { it }
            do {
                withFrameNanos { now ->
                    frame = motion.step(((now - last) / 1e9f).coerceIn(0f, 0.05f))
                    last = now
                }
            } while (frame.moving)
        }
    }
}

@Composable
fun rememberLiquidTabs(count: Int, selected: Int, pad: Float = 3f): LiquidTabsState {
    val state = remember(count) { LiquidTabsState(count, selected, pad) }
    LaunchedEffect(state) { state.run() }
    LaunchedEffect(state, selected) {
        state.motion.select(selected)
        state.kick()
    }
    return state
}

/** The whole bar swells under the finger and stretches after it. */
fun Modifier.liquidBar(state: LiquidTabsState): Modifier = graphicsLayer {
    val f = state.frame
    translationX = f.barX.dp.toPx()
    translationY = f.barY.dp.toPx()
    scaleX = f.barScaleX
    scaleY = f.barScaleY
}

/** Press, drag and let go along the bar. Goes on the box that is as wide as the bar. */
fun Modifier.liquidTabGestures(state: LiquidTabsState, onSelect: (Int) -> Unit): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val densityOf = LocalDensity.current.density
    val select by rememberUpdatedState(onSelect)
    onSizeChanged { size ->
        state.motion.layout(size.width / densityOf, size.height / densityOf)
        state.show()
    }.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown()
            state.motion.press(down.position.x.toDp().value, down.position.y.toDp().value)
            state.kick()
            var chosen = false
            var dragging = false
            var over = state.motion.over
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                // A list above took the gesture, or the finger is scrolling it
                if (change.isConsumed || (!dragging && isScrolling(change.position, down.position))) break
                if (!change.pressed) {
                    change.consume()
                    chosen = true
                    break
                }
                if (!dragging && kotlin.math.abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) dragging = true
                if (dragging) {
                    state.motion.move(change.position.x.toDp().value, change.position.y.toDp().value)
                    change.consume()
                    if (state.motion.over != over) {
                        over = state.motion.over
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
            val before = state.motion.selected
            val after = state.motion.release(chosen)
            state.kick()
            if (chosen) {
                if (after != before && !dragging) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                select(after)
            }
        }
    }
}

/** The selection: a solid pill at rest, a clear lens a little larger than the bar while held. */
@Composable
fun LiquidTabLens(state: LiquidTabsState, resting: Color, pad: Float = 3f, behind: LensSource? = null) {
    val dark = SafariTheme.colors.isDark
    val f = state.frame
    if (f.lensWidth <= 0f) return
    Box(
        Modifier
            // Under the labels at rest, over them once it is a lens
            .zIndex(if (behind != null && f.up > 0.05f) 1f else -1f)
            // Larger than the bar while lifted, so it takes its own size and is centred by hand
            .layout { measurable, constraints ->
                val width = f.lensWidth.dp.roundToPx().coerceAtLeast(0)
                val height = ((constraints.maxHeight - 2 * pad.dp.toPx() + f.lensGrow.dp.toPx()) * f.lensScaleY).toInt().coerceAtLeast(0)
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(f.lensX.dp.roundToPx() - width / 2, (constraints.maxHeight - height) / 2)
                }
            }
            .shadow((8f * f.up).dp, CircleShape)
            .clip(CircleShape)
            .background(resting.copy(alpha = resting.alpha * (1f - 0.8f * f.up)))
            .then(
                if (behind != null) Modifier.lensGlass(behind, { state.frame.up }, if (dark) Color(0xFF3A3A3E) else Color(0xFFF4F4F6))
                else Modifier
            )
            .border(
                (0.6f + 0.6f * f.up).dp,
                Color.White.copy(alpha = ((if (dark) 0.2f else 0.55f) + 0.35f * f.up).coerceAtMost(1f)),
                CircleShape
            )
    )
}
