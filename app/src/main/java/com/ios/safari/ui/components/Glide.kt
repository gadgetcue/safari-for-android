package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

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

/** The space between the rows of a grid of favourites. */
val ROW_GAP = Dp(18f)
