package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Where each tile of a grid last stood, measured from the grid, so scrolling counts for nothing. */
class GlideStore {
    var anchor: LayoutCoordinates? = null
    val at = HashMap<String, Offset>()
}

/** A tile that changes place in its grid slides there, as Safari's favourites do when the page narrows. */
@Composable
fun Modifier.glide(key: String, store: GlideStore): Modifier {
    val scope = rememberCoroutineScope()
    val shift = remember(key) { Animatable(Offset.Zero, Offset.VectorConverter) }
    return onPlaced { placed ->
        val grid = store.anchor?.takeIf { it.isAttached } ?: return@onPlaced
        val now = grid.localPositionOf(placed, Offset.Zero)
        val was = store.at.put(key, now) ?: return@onPlaced
        if ((was - now).getDistance() > 1f) scope.launch(start = CoroutineStart.UNDISPATCHED) {
            shift.snapTo(shift.value + was - now)
            shift.animateTo(Offset.Zero, spring(0.86f, 260f, Offset(0.5f, 0.5f)))
        }
    }.graphicsLayer {
        translationX = shift.value.x
        translationY = shift.value.y
    }
}
