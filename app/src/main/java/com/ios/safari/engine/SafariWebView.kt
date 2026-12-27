package com.ios.safari.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.webkit.WebView

/** A WebView that reports its scroll size and can be pulled down past the top to reload. */
@SuppressLint("ViewConstructor")
class SafariWebView(context: Context) : WebView(context) {

    /** Called on every scroll; set by the on-screen scroll indicator. */
    var onScrollMetrics: (() -> Unit)? = null

    private var touchedAt = -10_000L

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
            }
            MotionEvent.ACTION_POINTER_DOWN -> multiTouch = true
<<<<<<< HEAD
            MotionEvent.ACTION_MOVE -> {
                // A scrolling box inside the page does not move the WebView, so the finger is watched too
                if (kotlin.math.hypot(event.rawX - downX, event.rawY - downY) > touchSlop) onMotion?.invoke()
                val dy = event.rawY - downY
                // A page still springing back or reloading can be caught and pulled again
                if (!pulling && !multiTouch && (overScrolledTop || pull.offset > 0f) && scrollY == 0 && event.rawY > lastRawY &&
                    dy > touchSlop && dy > 2 * kotlin.math.abs(event.rawX - downX)
                ) {
                    // The page gives up the gesture, so it neither scrolls nor takes it as a tap
                    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                    super.onTouchEvent(cancel)
                    cancel.recycle()
                    startPull(lastRawY)
                } else if (!pulling && !multiTouch && dy < -touchSlop && pull.refreshing) {
                    // Scrolling on while it reloads puts the spinner away; taps meanwhile reach the page
                    pull.dismiss()
                }
                lastRawY = event.rawY
                if (pulling) {
                    if (!multiTouch) pull.drag(event.rawY - pullStartY)
                    return true
=======
            MotionEvent.ACTION_UP -> {
                val dy = event.y - downY
                val threshold = 150f * resources.displayMetrics.density
                if (!multiTouch && overScrolledTop && scrollY == 0 && dy > threshold && dy > 2 * kotlin.math.abs(event.x - downX)) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    reload()
>>>>>>> origin/main
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (pulling) {
                endPull()
                return true
            }
        }
        if (pulling) return true
        return super.onTouchEvent(event)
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
