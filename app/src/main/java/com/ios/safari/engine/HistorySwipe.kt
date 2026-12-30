package com.ios.safari.engine

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether letting go here should turn the page: far enough, or flicked the right way. */
fun historySwipeCommits(distance: Float, velocity: Float, width: Float, flick: Float): Boolean =
    if (velocity < -flick) false else distance > width * 0.4f || (velocity > flick && distance > width * 0.05f)

/** Stiffness of the spring a released page settles on; timed from Safari's, about 0.2 s. */
private const val SETTLE_OMEGA = 26f

/**
 * Where a critically damped spring is [seconds] after a release at [from], moving at [velocity]
 * towards [to]. It carries the finger's speed on and does not bounce.
 */
fun historySwipeSpring(from: Float, to: Float, velocity: Float, seconds: Float): Float {
    val a = from - to
    val b = velocity + SETTLE_OMEGA * a
    return to + (a + b * seconds) * kotlin.math.exp(-SETTLE_OMEGA * seconds)
}

/** How long until the page is within a pixel of where it is going, or has reached it. */
fun historySwipeSettleMillis(from: Float, to: Float, velocity: Float): Long {
    val side = if (to >= from) 1f else -1f
    var millis = 16L
    while (millis < 450L && (to - historySwipeSpring(from, to, velocity, millis / 1000f)) * side > 0.5f) millis += 8L
    return millis
}

const val HISTORY_CORNER_DP = 38f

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
        // Going back it is the live page that travels, with rounded corners as on iPhone
        if (steps < 0) {
            view.outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: android.view.View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, HISTORY_CORNER_DP * v.resources.displayMetrics.density)
                }
            }
            view.clipToOutline = true
        }
    }

    fun drag(by: Float) = moveTo(by.coerceIn(0f, view.width.toFloat()))

    fun release(velocity: Float) {
        if (direction == 0) return
        val width = view.width.toFloat()
        // Velocity is given towards the middle of the screen
        val commit = historySwipeCommits(distance, velocity, width, 700f * view.resources.displayMetrics.density / 2f)
        val target = if (commit) width else 0f
        // A cancelled touch carries no speed
        val from = distance
        val speed = if (velocity <= -1e8f) 0f else velocity
        val millis = historySwipeSettleMillis(from, target, speed)
        animator = ValueAnimator.ofFloat(0f, millis / 1000f).apply {
            duration = millis
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { moveTo(historySwipeSpring(from, target, speed, it.animatedValue as Float).coerceIn(0f, width)) }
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
        view.clipToOutline = false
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
        view.clipToOutline = false
        direction = 0
        distance = 0f
        other = null
        covering = false
    }

    private companion object {
        const val COVER_MS = 450L
    }
}
