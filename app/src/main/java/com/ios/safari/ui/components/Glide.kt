package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Where each tile of a grid is on its way to: how far across the row it is, as a part of the row,
 * and which row. A part of the row holds good while the grid's width and column count change.
 */
class GlideStore {
    internal val at = HashMap<String, Animatable<Offset, androidx.compose.animation.core.AnimationVector2D>>()
}

/**
 * A tile that changes place in its grid slides there, as Safari's favourites do when the sidebar
 * opens or closes. Its cell is followed directly while the grid changes width; only the change of
 * cell is animated, so the slide is never restarted part way.
 */
@Composable
fun Modifier.glide(key: String, store: GlideStore, column: Int, row: Int, columns: Int, gap: Dp): Modifier {
    val cell = Offset(column.toFloat() / columns, row.toFloat())
    // Kept by the store: a tile that moves to another row is composed afresh
    val at = remember(key) { store.at.getOrPut(key) { Animatable(cell, Offset.VectorConverter) } }
    LaunchedEffect(at, cell) { at.animateTo(cell, spring(1f, 500f, Offset(0.0005f, 0.005f))) }
    return graphicsLayer {
        // Every row is the same height and every cell the same width, so one tile gives both
        translationX = (at.value.x - cell.x) * (size.width + gap.toPx()) * columns
        translationY = (at.value.y - cell.y) * (size.height + ROW_GAP.toPx())
    }
}

/**
 * A grid that gains or loses a row when its column count changes gives up or takes the room over the
 * same slide, so what is below it moves with the tiles and does not jump. Nothing is clipped.
 */
@Composable
fun Modifier.glideHeight(columns: Int): Modifier {
    val scope = rememberCoroutineScope()
    val extra = remember { Animatable(0f) }
    val last = remember { intArrayOf(0, 0) } // columns and height, as last measured
    return layout { measurable, constraints ->
        val placed = measurable.measure(constraints)
        if (last[0] != 0 && last[0] != columns) {
            val held = extra.value + (last[1] - placed.height)
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                extra.snapTo(held)
                extra.animateTo(0f, spring(1f, 500f))
            }
        }
        last[0] = columns
        last[1] = placed.height
        layout(placed.width, (placed.height + extra.value.toInt()).coerceAtLeast(0)) { placed.place(0, 0) }
    }
}

/** The space between the rows of a grid of favourites. */
val ROW_GAP = Dp(18f)
