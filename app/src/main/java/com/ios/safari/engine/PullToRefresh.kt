package com.ios.safari.engine

import android.animation.ValueAnimator
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.Interpolator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.exp

/**
 * Safari's pull to refresh. The page follows the finger with a rubber band, a spinner fills in the
 * gap, and the reload starts the moment the spinner is full. The page then rests below the spinner
 * until it has loaded and springs back.
 *
 * Only [View.setTranslationY] changes, so the page is never resized or redrawn while it moves.
 */
class PullToRefresh(private val view: View, private val onRefresh: () -> Unit) {

    /** How far the page sits below its place, in pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** True from the moment the reload starts until the page has sprung back. */
    var refreshing by mutableStateOf(false)
        private set

    private val density = view.resources.displayMetrics.density
    private val triggerOffset = TRIGGER_DP * density
    private val restOffset = REST_DP * density

    private var animator: ValueAnimator? = null
    private var dragging = false
    private var loadDone = false
    private var holdUntil = 0L
    private val release = Runnable { finish() }
    private val giveUp = Runnable { finish() }

    /** 0 to 1 as the pull approaches the point where it reloads. */
    val progress: Float get() = (offset / triggerOffset).coerceIn(0f, 1f)

    /** A finger takes hold of the page. Returns the finger travel that matches where the page sits now. */
    fun grab(): Float {
        animator?.cancel()
        dragging = true
        return travelFor(offset)
    }

    /** [travel] is how far the finger has moved since the page was at rest. */
    fun drag(travel: Float) {
        moveTo(offsetFor(travel))
        if (!refreshing && offset >= triggerOffset) start()
    }

    fun letGo() {
        if (!dragging) return
        dragging = false
        if (refreshing && loadDone && now() >= holdUntil) finish()
        else animateTo(if (refreshing) restOffset else 0f)
    }

    /** The page has loaded, or stopped trying. */
    fun loadFinished() {
        if (!refreshing || loadDone) return
        loadDone = true
        view.removeCallbacks(release)
        view.postDelayed(release, (holdUntil - now()).coerceAtLeast(0L))
    }

    /** Springs the page back while it carries on loading. */
    fun dismiss() {
        loadDone = true
        finish()
    }

    /** Puts the page straight back, for when the view leaves the screen. */
    fun reset() {
        animator?.cancel()
        view.removeCallbacks(release)
        view.removeCallbacks(giveUp)
        dragging = false
        refreshing = false
        moveTo(0f)
    }

    private fun start() {
        refreshing = true
        loadDone = false
        holdUntil = now() + MIN_SPIN_MS
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        view.postDelayed(giveUp, MAX_SPIN_MS)
        onRefresh()
    }

    private fun finish() {
        // While a finger holds the page, letting go finishes it instead
        if (!refreshing || dragging) return
        view.removeCallbacks(release)
        view.removeCallbacks(giveUp)
        animateTo(0f) { refreshing = false }
    }

    private fun moveTo(value: Float) {
        offset = value
        view.translationY = value
    }

    private fun animateTo(target: Float, done: () -> Unit = {}) {
        animator?.cancel()
        if (offset == target) return done()
        animator = ValueAnimator.ofFloat(offset, target).apply {
            duration = SETTLE_MS
            interpolator = SPRING
            addUpdateListener { moveTo(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) { cancelled = true }
                override fun onAnimationEnd(animation: android.animation.Animator) { if (!cancelled) done() }
            })
            start()
        }
    }

    private fun limit(): Float = view.height.takeIf { it > 0 }?.toFloat() ?: (800f * density)

    private fun offsetFor(travel: Float): Float = rubberBand(travel, limit())

    private fun travelFor(offset: Float): Float = rubberBandTravel(offset, limit())

    private fun now() = android.os.SystemClock.uptimeMillis()

    companion object {
        private const val BAND = 0.55f

        /** The rubber band UIScrollView uses past its edge: [travel] of the finger on a view [height] tall. */
        internal fun rubberBand(travel: Float, height: Float): Float =
            if (travel <= 0f) 0f else (1f - 1f / (travel * BAND / height + 1f)) * height

        /** The finger travel that puts the page [offset] below its place. */
        internal fun rubberBandTravel(offset: Float, height: Float): Float =
            if (offset <= 0f) 0f else offset * height / (BAND * (height - offset).coerceAtLeast(1f))
        const val TRIGGER_DP = 76f
        const val REST_DP = 56f
        private const val SETTLE_MS = 480L
        private const val MIN_SPIN_MS = 700L
        private const val MAX_SPIN_MS = 8_000L

        /** A critically damped spring, which settles without bouncing. */
        private val SPRING = Interpolator { t -> if (t >= 1f) 1f else (1.0 - (1.0 + 9.0 * t) * exp(-9.0 * t)).toFloat() }
    }
}
