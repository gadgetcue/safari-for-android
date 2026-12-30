package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The browser window on its way into or out of a card of the tab overview, as on iPad: the page,
 * the bar and the sidebar shrink and grow together, live, with no picture standing in for them.
 */
class TabWindow {
    val zoom = Animatable(1f) // 0 is the card, 1 is the whole screen
    /** The tab whose card the window is flying to or from. */
    var tab by mutableStateOf<String?>(null)
    /** The overview has arrived and nothing is flying. */
    var settled by mutableStateOf(false)
    var card: (String) -> Rect? = { null }
}

fun Modifier.tabWindow(window: TabWindow, active: Boolean): Modifier = graphicsLayer {
    val id = window.tab
    if (!active || id == null) return@graphicsLayer
    val card = window.card(id) ?: return@graphicsLayer
    if (size.width <= 0f) return@graphicsLayer
    val t = window.zoom.value.coerceIn(0f, 1f)
    if (t >= 1f) return@graphicsLayer
    val small = card.width / size.width
    val scale = small + (1f - small) * t
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = card.left * (1f - t)
    translationY = card.top * (1f - t)
    // The window is cut to the card's shape as it gets there, and its corners round
    val tall = card.height / small + (size.height - card.height / small) * t
    val round = 18.dp.toPx() * (1f - t) / scale
    shape = object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
            Outline.Rounded(RoundRect(0f, 0f, size.width, tall.coerceAtMost(size.height), CornerRadius(round)))
    }
    clip = true
    // The last stretch turns into the card's own picture
    alpha = (t / 0.25f).coerceIn(0f, 1f)
}
