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

    private var downX = 0f
    private var downY = 0f
    private var overScrolledTop = false
    private var multiTouch = false

    val scrollRangeY: Int get() = computeVerticalScrollRange()
    val scrollExtentY: Int get() = computeVerticalScrollExtent()

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onScrollMetrics?.invoke()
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
