package com.ios.safari.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.webkit.WebView

/** A WebView that reports its scroll size and reloads when pulled down past the top. */
@SuppressLint("ViewConstructor")
class SafariWebView(context: Context) : WebView(context) {

    /** Called on every scroll; set by the on-screen scroll indicator. */
    var onScrollMetrics: (() -> Unit)? = null

    private var touchedAt = -10_000L

    /** Called whenever the page is moving under a finger or on its own. */
    var onMotion: (() -> Unit)? = null
    private val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        touchedAt = android.os.SystemClock.uptimeMillis()
        return super.dispatchTouchEvent(event)
    }

    private var downX = 0f
    private var downY = 0f
    private var overScrolledTop = false
    private var multiTouch = false

    val scrollRangeY: Int get() = computeVerticalScrollRange()
    val scrollExtentY: Int get() = computeVerticalScrollExtent()

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onMotion?.invoke()
        // Only the finger brings the scroll bar up, never a page that moves by itself
        if (t != oldt && android.os.SystemClock.uptimeMillis() - touchedAt < 2500) onScrollMetrics?.invoke()
    }

    // Only the page itself calls this; a scrolling box inside the page does not reach the top edge here.
    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
        super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
        if (clampedY && scrollY <= 0) overScrolledTop = true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                overScrolledTop = false
                multiTouch = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> multiTouch = true
            // A scrolling box inside the page does not move the WebView, so the finger is watched too
            MotionEvent.ACTION_MOVE -> if (kotlin.math.hypot(event.x - downX, event.y - downY) > touchSlop) onMotion?.invoke()
            MotionEvent.ACTION_UP -> {
                val dy = event.y - downY
                val threshold = 150f * resources.displayMetrics.density
                if (!multiTouch && overScrolledTop && scrollY == 0 && dy > threshold && dy > 2 * kotlin.math.abs(event.x - downX)) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    reload()
                }
            }
        }
        return super.onTouchEvent(event)
    }
}
