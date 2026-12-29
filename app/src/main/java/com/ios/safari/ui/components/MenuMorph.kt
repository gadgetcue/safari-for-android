package com.ios.safari.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * The page menu's liquid drop, measured frame by frame from Safari on iPhone (60 frames a second).
 * One number drives it all: 0 is the address bar, 1 is the open menu. Lengths are in dp,
 * heights are measured up from the menu's bottom edge, across from the menu's middle.
 */
object MenuMorph {
    /** Opening overshoots by about 5% and settles; closing barely bounces. */
    const val OPEN_DAMPING = 0.7f
    const val OPEN_STIFFNESS = 529f
    const val CLOSE_DAMPING = 0.87f
    const val CLOSE_STIFFNESS = 342f

    /** How far the menu is open, read by the menu and by the toolbar that gives way to it. */
    var progress by mutableFloatStateOf(0f)

    /** Where the page menu button is, in window pixels. NaN until the toolbar has been laid out. */
    var buttonX = Float.NaN
    var buttonBounds = androidx.compose.ui.geometry.Rect.Zero

    fun smooth(from: Float, to: Float, x: Float): Float {
        val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** The address pill is drunk into the drop, and comes back out of it. */
    fun pillAlpha(p: Float): Float = 1f - smooth(0.12f, 0.42f, p)

    /** The round buttons beside it fade over a longer stretch. */
    fun sideAlpha(p: Float): Float = 1f - smooth(0f, 0.6f, p)

    /**
     * The drop at [p]: [width] and [centre] across, from [bottom] to [top] up, its corners [corner] round.
     * [tip] is how far the underside is drawn into a point, [neck] how thick the tie to the bar still is.
     */
    data class Drop(
        val width: Float, val centre: Float, val bottom: Float, val top: Float,
        val corner: Float, val tip: Float, val neck: Float
    )

    fun drop(p: Float, width: Float, height: Float, pill: Float, button: Float, closing: Boolean): Drop {
        val q = p.coerceIn(0f, 1f)
        val w = 30f + (width - 30f) * max(p, 0f)
        val top = pill + (height - pill) * p
        // It leaves the bar as it rises and lands again as it fills; on the way back it lets go sooner
        val arc = sin(PI.toFloat() * q).coerceAtLeast(0f)
        val bottom = min((pill + 18f) * if (closing) arc.pow(0.35f) else arc, max(0f, top - 24f))
        val centre = button * (1f - q)
        val round = min(w, top - bottom) / 2f
        val corner = round + (min(34f, round) - round) * smooth(0.7f, 1f, q)
        val tip = if (q <= 0f) 0f else 1f - smooth(0.4f, 0.8f, q)
        val neck = smooth(0f, 0.08f, q) * (1f - smooth(0.28f, 0.5f, q))
        return Drop(w, centre, bottom, top, corner, tip, neck)
    }
}
