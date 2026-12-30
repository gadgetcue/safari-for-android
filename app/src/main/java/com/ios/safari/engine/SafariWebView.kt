package com.ios.safari.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.webkit.WebView

/** A WebView that reports its scroll size and can be pulled down past the top to reload. */
@SuppressLint("ViewConstructor")
class SafariWebView(context: Context) : PlayingWebView(context) {

    /** Called on every scroll; set by the on-screen scroll indicator. */
    var onScrollMetrics: (() -> Unit)? = null

    private var touchedAt = -10_000L
    private val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        touchedAt = android.os.SystemClock.uptimeMillis()
        return super.dispatchTouchEvent(event)
    }

    private var downX = 0f
    private var downY = 0f
    private var overScrolledTop = false
    private var multiTouch = false

    val pull = PullToRefresh(this) { reload() }
    private var pulling = false
    private var pullStartY = 0f
    private var lastRawY = 0f

    val history = HistorySwipe(this)

    /** True while something is drawn over the page. */
    var covered = false
        set(value) {
            if (field == value) return
            field = value
            claimEdges()
        }
    /** -1 or 1 when this touch began at a side that has a page to turn to. */
    private var edge = 0
    private var swiping = false
    private var velocity: android.view.VelocityTracker? = null
    private val edgeWidth = (48 * context.resources.displayMetrics.density).toInt()

    val scrollRangeY: Int get() = computeVerticalScrollRange()
    val scrollExtentY: Int get() = computeVerticalScrollExtent()

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        // Only the finger brings the scroll bar up, never a page that moves by itself
        if (t != oldt && android.os.SystemClock.uptimeMillis() - touchedAt < 2500) onScrollMetrics?.invoke()
    }

    // Only the page itself calls this; a scrolling box inside the page does not reach the top edge here.
    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
        super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
        if (clampedY && scrollY <= 0) overScrolledTop = true
    }

    override fun onDetachedFromWindow() {
        endPull()
        pull.reset()
        endSwipe()
        history.reset()
        super.onDetachedFromWindow()
    }

    // Raw positions, because the view itself moves under the finger while it is pulled
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastRawY = event.rawY
                overScrolledTop = false
                multiTouch = false
                endSwipe()
                edge = when {
                    history.busy -> 0
                    event.x <= edgeWidth && canGoBack() -> -1
                    event.x >= width - edgeWidth && canGoForward() -> 1
                    else -> 0
                }
                if (edge != 0) velocity = android.view.VelocityTracker.obtain()
                track(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouch = true
                if (swiping) {
                    history.release(-1e9f)
                    swiping = false
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = event.rawY - downY
                track(event)
                // How far towards the middle: rightwards to go back, leftwards to go forward
                val inward = (downX - event.rawX) * edge
                if (!swiping && !pulling && !multiTouch && edge != 0 && inward > touchSlop &&
                    inward > 1.5f * kotlin.math.abs(dy) && !canScrollHorizontally(edge)
                ) {
                    cancelPage(event)
                    swiping = true
                    history.start(edge)
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (swiping) {
                    history.drag(inward)
                    return true
                }
                // A page still springing back or reloading can be caught and pulled again
                if (!pulling && !multiTouch && (overScrolledTop || pull.offset > 0f) && scrollY == 0 && event.rawY > lastRawY &&
                    dy > touchSlop && dy > 2 * kotlin.math.abs(event.rawX - downX)
                ) {
                    // The page gives up the gesture, so it neither scrolls nor takes it as a tap
                    cancelPage(event)
                    startPull(lastRawY)
                } else if (!pulling && !multiTouch && dy < -touchSlop && pull.refreshing) {
                    // Scrolling on while it reloads puts the spinner away; taps meanwhile reach the page
                    pull.dismiss()
                }
                lastRawY = event.rawY
                if (pulling) {
                    if (!multiTouch) pull.drag(event.rawY - pullStartY)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (swiping) {
                    track(event)
                    val speed = velocity?.run { computeCurrentVelocity(1000); -xVelocity * edge } ?: 0f
                    history.release(if (event.actionMasked == MotionEvent.ACTION_CANCEL) -1e9f else speed)
                    endSwipe()
                    return true
                }
                endSwipe()
                if (pulling) {
                    endPull()
                    return true
                }
            }
        }
        if (pulling || swiping) return true
        return super.onTouchEvent(event)
    }

    /** The page gives up the gesture, so it neither scrolls nor takes it as a tap. */
    private fun cancelPage(event: MotionEvent) {
        val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
        super.onTouchEvent(cancel)
        cancel.recycle()
    }

    // Raw movement, because the view moves under the finger
    private fun track(event: MotionEvent) {
        val raw = MotionEvent.obtain(event).apply { setLocation(event.rawX, event.rawY) }
        velocity?.addMovement(raw)
        raw.recycle()
    }

    private fun endSwipe() {
        swiping = false
        velocity?.recycle()
        velocity = null
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        claimEdges()
    }

    /**
     * With Android's gesture navigation the sides of the screen mean Back. A band in the middle of each
     * side that has a page to turn to is taken for the page instead; Android allows 200dp of it.
     */
    fun claimEdges() {
        if (android.os.Build.VERSION.SDK_INT < 29) return
        // Under Settings or anything else there is no page to turn, so the sides mean Back again
        if (covered) {
            systemGestureExclusionRects = emptyList()
            return
        }
        val band = (200 * resources.displayMetrics.density).toInt().coerceAtMost(height)
        val top = (height - band) / 2
        systemGestureExclusionRects = listOfNotNull(
            android.graphics.Rect(0, top, edgeWidth, top + band).takeIf { canGoBack() },
            android.graphics.Rect(width - edgeWidth, top, width, top + band).takeIf { canGoForward() }
        )
    }

    private fun startPull(fromRawY: Float) {
        pulling = true
        pullStartY = fromRawY - pull.grab()
        // Android's own edge stretch would double the movement
        overScrollMode = OVER_SCROLL_NEVER
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    private fun endPull() {
        if (!pulling) return
        pulling = false
        overScrollMode = OVER_SCROLL_ALWAYS
        pull.letGo()
    }
}
