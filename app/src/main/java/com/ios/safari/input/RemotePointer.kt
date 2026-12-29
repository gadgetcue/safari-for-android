package com.ios.safari.input

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup

/**
 * A pointer driven by a TV remote. It sends the window the same touches and wheel turns a finger or
 * mouse would, so pages, bars, sheets and the video player all answer to it. Holding OK is a long
 * press, and moving while holding drags.
 */
class RemotePointer(private val activity: Activity) {

    private val decor get() = activity.window.decorView as ViewGroup
    private val view = Cursor(activity)
    private var x = -1f
    private var y = -1f
    private var downAt = 0L
    private val hide = Runnable { view.visibility = View.GONE }

    val shown get() = view.parent != null && view.visibility == View.VISIBLE

    /** Takes a D-pad or OK key. Returns false for any other key. */
    fun onKey(event: KeyEvent): Boolean {
        var dx = 0
        var dy = 0
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> dx = -1
            KeyEvent.KEYCODE_DPAD_RIGHT -> dx = 1
            KeyEvent.KEYCODE_DPAD_UP -> dy = -1
            KeyEvent.KEYCODE_DPAD_DOWN -> dy = 1
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                press(event)
                return true
            }
            else -> return false
        }
        if (event.action != KeyEvent.ACTION_DOWN) return true
        // The first press only brings the pointer back, so it never jumps unseen
        if (!shown && downAt == 0L) {
            show()
            return true
        }
        val density = activity.resources.displayMetrics.density
        val step = PointerMotion.move(
            x, y, dx, dy, PointerMotion.stepDp(event.repeatCount) * density,
            decor.width.toFloat(), decor.height.toFloat()
        )
        x = step.x
        y = step.y
        show()
        if (downAt != 0L) touch(MotionEvent.ACTION_MOVE)
        else if (step.scrollX != 0 || step.scrollY != 0) wheel(step.scrollX, step.scrollY)
        return true
    }

    private fun press(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount > 0) return
            val wasShown = shown
            show()
            if (!wasShown) return
            downAt = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN)
        } else if (downAt != 0L) {
            touch(if (event.isCanceled) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP)
            downAt = 0L
            show()
        }
    }

    fun dismiss() {
        if (downAt != 0L) {
            touch(MotionEvent.ACTION_CANCEL)
            downAt = 0L
        }
        view.removeCallbacks(hide)
        view.visibility = View.GONE
    }

    private fun show() {
        if (x < 0f) {
            x = decor.width / 2f
            y = decor.height / 2f
        }
        if (view.parent == null) decor.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // Above the video player, which is added later
        view.bringToFront()
        view.visibility = View.VISIBLE
        view.at(x, y)
        view.removeCallbacks(hide)
        if (downAt == 0L) view.postDelayed(hide, 6000)
    }

    private fun touch(action: Int) {
        val event = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        activity.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun wheel(right: Int, down: Int) {
        val now = SystemClock.uptimeMillis()
        val pointer = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        })
        val at = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = this@RemotePointer.x
            this.y = this@RemotePointer.y
            // Android counts up and right as positive
            setAxisValue(MotionEvent.AXIS_VSCROLL, -down.toFloat())
            setAxisValue(MotionEvent.AXIS_HSCROLL, right.toFloat())
        })
        val event = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, pointer, at, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
        activity.dispatchGenericMotionEvent(event)
        event.recycle()
    }

    private class Cursor(context: Context) : View(context) {
        private var cx = 0f
        private var cy = 0f
        private val size = 22f * resources.displayMetrics.density
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(size * 0.2f, 0f, size * 0.08f, 0x66000000)
        }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = size * 0.07f
            strokeJoin = Paint.Join.ROUND
        }
        private val arrow = Path().apply {
            moveTo(0f, 0f)
            lineTo(0f, size)
            lineTo(size * 0.27f, size * 0.76f)
            lineTo(size * 0.45f, size * 1.15f)
            lineTo(size * 0.62f, size * 1.07f)
            lineTo(size * 0.45f, size * 0.69f)
            lineTo(size * 0.78f, size * 0.69f)
            close()
        }

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            // Shadows on shapes are only drawn by hardware from Android 9
            if (android.os.Build.VERSION.SDK_INT < 28) setLayerType(LAYER_TYPE_SOFTWARE, null)
        }

        fun at(x: Float, y: Float) {
            cx = x
            cy = y
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            canvas.translate(cx, cy)
            canvas.drawPath(arrow, fill)
            canvas.drawPath(arrow, edge)
        }
    }
}
