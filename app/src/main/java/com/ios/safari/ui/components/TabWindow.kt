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
    /** Where the window is while the finger holds it, or was when the finger let go. Null is the whole screen. */
    var held by mutableStateOf<Rect?>(null)
    /** The finger is still down. */
    var holding by mutableStateOf(false)
    /** The status bar's height on a phone held upright: cards start below it. */
    var inset = 0f
}

private fun between(a: Float, b: Float, t: Float) = a + (b - a) * t

fun Modifier.tabWindow(window: TabWindow, active: Boolean): Modifier = graphicsLayer {
    val id = window.tab
    if (!active || id == null || size.width <= 0f) return@graphicsLayer
    val t = window.zoom.value.coerceIn(0f, 1f)
    val held = window.held
    if (t >= 1f && held == null) return@graphicsLayer
    val from = held ?: Rect(0f, 0f, size.width, size.height)
    // Under the finger the window needs no card yet
    val card = window.card(id) ?: if (t >= 1f) from else return@graphicsLayer
    val width = between(card.width, from.width, t)
    val scale = width / size.width
    val cut = window.inset * (1f - t)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = between(card.left, from.left, t)
    translationY = between(card.top, from.top, t) - cut * scale
    // The window is cut to the card's shape as it gets there, and its corners round
    val tall = between(card.height / (card.width / size.width), from.height / (from.width / size.width), t)
    val round = between(18.dp.toPx(), 40.dp.toPx() * from.width / size.width, t) / scale
    shape = object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
            Outline.Rounded(RoundRect(0f, cut, size.width, (cut + tall).coerceAtMost(size.height), CornerRadius(round)))
    }
    // Solid all the way into its card, as on iPhone: the grid keeps that place empty until it lands
    clip = true
}
