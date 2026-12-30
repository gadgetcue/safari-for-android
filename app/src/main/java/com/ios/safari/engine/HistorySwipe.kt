package com.ios.safari.engine

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.view.animation.DecelerateInterpolator
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether letting go here should turn the page: far enough, or flicked the right way. */
fun historySwipeCommits(distance: Float, velocity: Float, width: Float, flick: Float): Boolean =
    if (velocity < -flick) false else distance > width * 0.4f || (velocity > flick && distance > width * 0.05f)

/**
 * Swiping from a side of the page goes back or forward, with the other page following the finger as
 * in Safari. The page itself is moved as a view; the picture of the other page is drawn by the UI.
 */
class HistorySwipe(private val view: WebView) {
    /** A picture of the page [steps] away in history, if one was taken. */
    var picture: (steps: Int) -> Bitmap? = { null }
    var turn: (steps: Int) -> Unit = {}

    /** -1 while going back, 1 while going forward, 0 when nothing is happening. */
    var direction by mutableIntStateOf(0)
        private set
    /** How far the finger has brought the other page in, in pixels. */
    var distance by mutableFloatStateOf(0f)
        private set
    var other by mutableStateOf<Bitmap?>(null)
        private set
    /** The turn has been made and the picture hides the page until it has drawn. */
    var covering by mutableStateOf(false)
        private set

    private var animator: ValueAnimator? = null
    private val uncover = Runnable { reset() }

    val busy: Boolean get() = direction != 0

    fun start(steps: Int) {
        reset()
        other = picture(steps)
        direction = steps
    }

    fun drag(by: Float) = moveTo(by.coerceIn(0f, view.width.toFloat()))

    fun release(velocity: Float) {
        if (direction == 0) return
        val width = view.width.toFloat()
        // Velocity is given towards the middle of the screen
        val commit = historySwipeCommits(distance, velocity, width, 700f * view.resources.displayMetrics.density / 2f)
        val target = if (commit) width else 0f
        animator = ValueAnimator.ofFloat(distance, target).apply {
            duration = (120 + 200 * kotlin.math.abs(target - distance) / width.coerceAtLeast(1f)).toLong()
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { moveTo(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) { cancelled = true }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (cancelled) return
                    if (commit) finish() else reset()
                }
            })
            start()
        }
    }

    private fun finish() {
        val steps = direction
        covering = true
        view.translationX = 0f
        turn(steps)
        view.postDelayed(uncover, COVER_MS)
    }

    private fun moveTo(value: Float) {
        distance = value
        // Going back the page slides away; going forward it gives way a little under the new one
        view.translationX = if (direction < 0) value else -value * 0.3f
    }

    fun reset() {
        animator?.cancel()
        animator = null
        view.removeCallbacks(uncover)
        view.translationX = 0f
        direction = 0
        distance = 0f
        other = null
        covering = false
    }

    private companion object {
        const val COVER_MS = 450L
    }
}
