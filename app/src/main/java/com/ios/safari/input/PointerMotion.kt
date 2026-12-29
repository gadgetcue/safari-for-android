package com.ios.safari.input

/**
 * Where the remote's pointer goes. A press moves it a short step and holding the key speeds it up.
 * Pushing on past an edge scrolls what is under it instead.
 */
object PointerMotion {
    data class Step(val x: Float, val y: Float, val scrollX: Int = 0, val scrollY: Int = 0)

    /** Step length in dp for the [repeat]th repeat of a held key. */
    fun stepDp(repeat: Int): Float = (14f + repeat * 4f).coerceAtMost(64f)

    /** [dx] and [dy] are -1, 0 or 1. Scroll is in wheel notches, positive towards the right and down. */
    fun move(x: Float, y: Float, dx: Int, dy: Int, step: Float, width: Float, height: Float): Step {
        val nextX = x + dx * step
        val nextY = y + dy * step
        return Step(
            x = nextX.coerceIn(0f, (width - 1f).coerceAtLeast(0f)),
            y = nextY.coerceIn(0f, (height - 1f).coerceAtLeast(0f)),
            scrollX = if (nextX < 0f) -1 else if (nextX > width - 1f) 1 else 0,
            scrollY = if (nextY < 0f) -1 else if (nextY > height - 1f) 1 else 0
        )
    }
}
