package com.ios.safari.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/** Moves the item at [from] to [to]. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to.coerceIn(0, size - 1), removeAt(from)) }

/**
 * Equal height rows that are dragged into order by their handle. [row] gets the modifier to put
 * on the handle; the other rows slide out of the way while one is held.
 */
@Composable
fun <T : Any> ReorderColumn(
    items: List<T>,
    rowHeight: Dp,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (item: T, handle: Modifier) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val heightPx = with(LocalDensity.current) { rowHeight.toPx() }
    var held by remember { mutableStateOf<T?>(null) }
    var dragged by remember { mutableFloatStateOf(0f) }
    val current by rememberUpdatedState(items)
    val reorder by rememberUpdatedState(onReorder)

    val from = items.indexOf(held)
    val to = if (from < 0) -1 else (from + (dragged / heightPx).roundToInt()).coerceIn(0, items.size - 1)

    Column(modifier) {
        items.forEachIndexed { index, item ->
            key(item) {
                val isHeld = item == held
                val shift = when {
                    from < 0 || isHeld -> 0
                    index in (from + 1)..to -> -1
                    index in to until from -> 1
                    else -> 0
                }
                val slide by animateDpAsState(rowHeight * shift, spring(dampingRatio = 0.8f, stiffness = 500f), label = "reorder")
                val handle = Modifier.pointerInput(item) {
                    detectDragGestures(
                        onDragStart = {
                            held = item
                            dragged = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, amount -> change.consume(); dragged += amount.y },
                        onDragEnd = {
                            val start = current.indexOf(item)
                            val end = (start + (dragged / heightPx).roundToInt()).coerceIn(0, current.size - 1)
                            held = null
                            if (start >= 0 && end != start) reorder(current.moved(start, end))
                        },
                        onDragCancel = { held = null }
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .zIndex(if (isHeld) 1f else 0f)
                        // Rows that have just swapped places must not slide back from their old offset
                        .offset { IntOffset(0, if (isHeld) dragged.roundToInt() else if (from < 0) 0 else slide.roundToPx()) }
                ) { row(item, handle) }
            }
        }
    }
}
