package com.ios.safari.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/*
 * The motion of a tab bar's selection, ported to Kotlin from Liquid Glass UI's
 * glass-tab-bar-motion.ts (https://github.com/bilalgursen/liquid-glass), whose laws and numbers are
 * those of moerat's Liquid Glass (https://github.com/unzoid/liquid-glass). Both MIT, see
 * THIRD_PARTY_NOTICES.md. Lengths are in dp. No drawing here: numbers in, numbers out.
 */

/** A spring as its period in seconds and its damping (1 = no bounce). */
data class Period(val response: Float, val damping: Float)

/** The same spring as Compose wants it. */
val Period.stiffness: Float get() = (2f * PI.toFloat() / response).let { it * it }

class MotionSpring(var x: Float = 0f, var v: Float = 0f) {
    /** Moves towards [target] by [dt] seconds. False once it rests. `unit`: dp per unit of the spring. */
    fun step(target: Float, by: Period, dt: Float, unit: Float = 1f): Boolean {
        val omega = 2f * PI.toFloat() / by.response
        val zeta = by.damping
        val d = x - target
        if (zeta > 0.9995f) {
            val b = v + omega * d
            val e = exp(-omega * dt)
            x = target + (d + b * dt) * e
            v = (v - omega * b * dt) * e
        } else {
            val wd = omega * sqrt(1f - zeta * zeta)
            val b = (v + zeta * omega * d) / wd
            val e = exp(-zeta * omega * dt)
            val c = cos(wd * dt)
            val s = sin(wd * dt)
            val moved = (d * c + b * s) * e
            x = target + moved
            v = e * wd * (b * c - d * s) - zeta * omega * moved
        }
        // Within a hundredth of a dp, and nearly still, it rests
        if (abs(x - target) * unit >= 0.01f || abs(v) * unit >= 0.2f) return true
        x = target
        v = 0f
        return false
    }
}

private object TabBar {
    val settle = Period(0.4f, 0.85f)
    val follow = Period(0.2f, 0.85f)
    val size = Period(0.25f, 1f)
    /** Lifted, the lens is this much wider and taller than the resting pill, and magnifies by this much. */
    const val LIFT = 16f
    val rise = Period(0.25f, 1f)
    val fade = Period(0.4f, 1f)
    /** Up for this long at the least, however short the press. */
    const val HANG = 0.22f
    /** Let go, the lens stays up until it is this near its tab. */
    const val NEAR = 8f
    /** The furthest a pull takes the bar. */
    const val PULL = 32f
}

const val TAB_MAGNIFY = 0.16f

/** The bar's swell and pull, by its size: longer bars swell less, taller ones are heavier. */
private class Weight(w: Float, h: Float) {
    private val long = max(w, h)
    private val small = long < 120f
    private val t = if (small) 0f else ((min(w, h) - 44f) / 116f).coerceIn(0f, 1f)
    private val s = if (small) 0f else ((long - 44f) / 116f).coerceIn(0f, 1f)
    val scale = if (long > 0f) 1f + (16f - 12f * t) / long else 1f
    val threshold = if (small) 2000f else 6000f + 18000f * t
    val hold = Period(0.262f + 0.052f * s, 0.625f)
    val release = Period(0.4f - 0.04f * s, 0.375f + 0.225f * s)
}

/** Past [low] and [high] a value goes on only a little further, and ever less. */
private fun soft(x: Float, low: Float, high: Float): Float {
    val edge = x.coerceIn(low, high)
    val tail = (high - low) / 3f
    return if (tail > 0f) edge + tail * tanh(0.55f * (x - edge) / tail) else edge
}

/** The lens gives way to its own speed: speeding up it lengthens and thins, slowing down it gathers. */
private class Flex {
    val width = MotionSpring(1f)
    val height = MotionSpring(1f)
    val drift = MotionSpring()
    private var at: Float? = null
    private var speed = 0f
    private var change = 0f
    private var sampled = false
    private var since = 0f
    private var toW = 1f
    private var toH = 1f
    private var toX = 0f
    private var by = Period(0.444f, 0.56f)

    fun reset() {
        at = null
        sampled = false
        speed = 0f; change = 0f; since = 0f
        width.x = 1f; height.x = 1f; drift.x = 0f
        width.v = 0f; height.v = 0f; drift.v = 0f
        toW = 1f; toH = 1f; toX = 0f
    }

    fun step(dt: Float, x: Float, w: Float, h: Float): Boolean {
        since += dt
        val drawn = x + drift.x * width.x
        val before = at
        if (before == null || since > 0.05f + 1e-6f) {
            sampled = false
            at = drawn
            speed = 0f; change = 0f; since = 0f
        } else if (since >= 0.4f / 120f) {
            val next = before + 0.3f * (drawn - before)
            val weight = if (sampled) 0.3f else 1f
            val now = speed + weight * ((next - before) / since - speed)
            change += weight * ((abs(now) - abs(speed)) / since - change)
            speed = now
            at = next
            sampled = true
            since = 0f
        }
        val a = width.step(toW, by, dt, w)
        val b = height.step(toH, by, dt, h)
        val c = drift.step(toX, by, dt)
        val t = ((min(w, h) - 37f) / 33f).coerceIn(0f, 1f)
        val room = 10f + 90f * t
        val low = 0.9f - 0.15f * t
        val high = 1.1f + 0.05f * t
        val push = if (abs(change) < 0.001f) 0f else change / (2000f + 500f * t)
        val widest = min(high, 1f + room / w)
        val thinnest = max(low, 1f - room / h)
        val sx = soft(1f + push * (widest - 1f), max(low, 1f - room / w), widest)
        val sy = soft(1f + push * (thinnest - 1f), thinnest, min(high, 1f + room / h))
        toW = sx
        toH = sy
        toX = (1f - sx) * w / 2f * if (speed < -0.001f) -1f else 1f
        by = Period(0.444f + 0.056f * t, 0.56f + 0.34f * t)
        return a || b || c || abs(sx - width.x) > 1e-4f || abs(sy - height.x) > 1e-4f
    }
}

/** What to draw this frame. */
data class TabFrame(
    /** The bar: how far it has been pulled and its scale each way. */
    val barX: Float = 0f,
    val barY: Float = 0f,
    val barScaleX: Float = 1f,
    val barScaleY: Float = 1f,
    /** The selection: its centre along the bar, its width, how much taller than the resting pill, and × that. */
    val lensX: Float = 0f,
    val lensWidth: Float = 0f,
    val lensGrow: Float = 0f,
    val lensScaleY: Float = 1f,
    /** How clear the glass is (0 = the resting pill), and how far it is lifted. */
    val up: Float = 0f,
    val lift: Float = 0f,
    val moving: Boolean = false
)

/** The selection of a bar of [count] equal tabs, [pad] in from each end. */
class TabBarMotion(private val count: Int, private var index: Int, private val pad: Float) {
    private var width = 0f
    private var height = 0f
    private val x = MotionSpring()
    private val w = MotionSpring()
    private var goal = 0f
    private var wide = 0f
    private var how = TabBar.settle
    private val lift = MotionSpring()
    private val clear = MotionSpring()
    private var raised = false
    private var raisedFor = 0f
    private var lowering = false
    private var arriving = false
    private val flex = Flex()
    private var bending = false
    private var weight = Weight(0f, 0f)
    private val grow = MotionSpring(1f)
    private val pullX = MotionSpring()
    private val pullY = MotionSpring()
    private val strain = MotionSpring()
    private var toGrow = 1f
    private var toX = 0f
    private var toY = 0f
    private var toStrain = 0f

    private var held = false
    private var from = 0f to 0f
    private var holdIndex = 0
    private var dragged = false

    /** The tab under the finger, or the chosen one. */
    var over = index
        private set
    val selected: Int get() = index

    private val slot: Float get() = if (count > 0) (width - 2f * pad) / count else 0f
    private fun centre(i: Int) = pad + slot * (i + 0.5f)
    private fun tabAt(px: Float) = if (slot <= 0f) 0 else ((px - pad) / slot).toInt().coerceIn(0, count - 1)

    private fun travel(target: Float, by: Period) {
        goal = target
        wide = slot
        how = by
    }

    /** New measurements: the selection is simply there. */
    fun layout(barWidth: Float, barHeight: Float) {
        if (barWidth == width && barHeight == height) return
        width = barWidth
        height = barHeight
        weight = Weight(width, height)
        travel(centre(index), TabBar.settle)
        x.x = goal; w.x = wide
        x.v = 0f; w.v = 0f
    }

    private fun pullTo(px: Float, py: Float) {
        // Within the bar only a quarter of the way counts; past its edge, all of it
        fun along(now: Float, start: Float, length: Float): Float {
            val way = now - start
            val inside = now.coerceIn(0f, length) - start.coerceIn(0f, length)
            return way.sign * min(TabBar.PULL / max(1f, length), (abs(way) - 0.75f * abs(inside)) / weight.threshold)
        }
        val dx = along(px, from.first, width)
        val dy = along(py, from.second, height)
        toGrow = weight.scale
        toX = dx * width
        toY = dy * height
        toStrain = abs(dx) - abs(dy)
    }

    fun press(px: Float, py: Float) {
        val i = tabAt(px)
        arriving = false
        lowering = false
        held = true
        dragged = false
        from = px to py
        holdIndex = i
        over = i
        pullTo(px, py)
        travel(centre(i), TabBar.settle)
        raised = true
        raisedFor = 0f
    }

    fun move(px: Float, py: Float) {
        if (!held) return
        val way = px - from.first
        over = tabAt(px)
        pullTo(px, py)
        if (way == 0f && !dragged) return
        dragged = true
        val half = slot / 2f
        travel((centre(holdIndex) + way).coerceIn(half, max(half, width - half)), TabBar.follow)
    }

    /** Let go: the selection lands on the tab under the finger, or ([choose] false) goes back. */
    fun release(choose: Boolean): Int {
        if (!held) return index
        held = false
        toGrow = 1f; toX = 0f; toY = 0f; toStrain = 0f
        if (choose) index = over
        over = index
        travel(centre(index), TabBar.settle)
        arriving = abs(x.x - goal) >= TabBar.NEAR
        lowering = !arriving
        return index
    }

    /** Chosen from outside: the pill slides there, and stays a pill. */
    fun select(i: Int) {
        if (held || i == index) return
        index = i
        over = i
        travel(centre(i), TabBar.settle)
    }

    fun step(dt: Float): TabFrame {
        val a = x.step(goal, how, dt)
        val b = w.step(wide, TabBar.size, dt)
        if (arriving && abs(x.x - goal) < TabBar.NEAR) {
            arriving = false
            lowering = true
        }
        raisedFor += dt
        if (lowering && raisedFor >= TabBar.HANG) { raised = false; lowering = false }
        val up = if (raised) 1f else 0f
        val c = lift.step(up, TabBar.rise, dt, TabBar.LIFT)
        val d = clear.step(up, if (raised) TabBar.rise else TabBar.fade, dt, 2f)
        val by = if (held) weight.hold else weight.release
        val e = grow.step(toGrow, by, dt, width)
        val f = pullX.step(toX, by, dt)
        val g = pullY.step(toY, by, dt)
        val h = strain.step(toStrain, by, dt, width)
        val sx = max(0.01f, grow.x + strain.x)
        val sy = max(0.01f, grow.x - strain.x)
        // On until the lens has its own shape back, or it would snap to it
        if (raised || c || d || bending) {
            val extra = if (raised) TabBar.LIFT else 0f
            bending = flex.step(dt, width / 2f + pullX.x * sx + (x.x - width / 2f) * sx, wide + extra, height - 2f * pad + extra)
        } else flex.reset()
        return TabFrame(
            barX = pullX.x * sx, barY = pullY.x * sy, barScaleX = sx, barScaleY = sy,
            lensX = x.x + flex.drift.x * flex.width.x,
            lensWidth = (w.x + TabBar.LIFT * lift.x) * flex.width.x,
            lensGrow = TabBar.LIFT * lift.x,
            lensScaleY = flex.height.x,
            up = clear.x.coerceIn(0f, 1f), lift = lift.x,
            moving = a || b || c || d || e || f || g || h || bending || arriving || lowering || held
        )
    }
}
