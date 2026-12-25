package com.ios.safari.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.liquidglass.LiquidGlassView
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.sign

/**
 * The view the glass refracts: the page or the start page, never anything that contains the glass.
 * Null means there is nothing safe to sample, and surfaces fall back to a tinted fill.
 */
val LocalGlassSource = staticCompositionLocalOf<WeakReference<View>?> { null }

/** The library ships its native blur for ARM only, and crashes without it on other processors. */
val liquidGlassSupported: Boolean by lazy { Build.SUPPORTED_ABIS.firstOrNull()?.startsWith("arm") == true }

/** Glass that draws only. Touches belong to the Compose content on top of it. */
private class PassiveGlassView(context: Context) : LiquidGlassView(context) {
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = false
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = false

    private var corner: Float? = null
    private var shine = 0f
    private var applied: List<Any?>? = null

    /** [cornerRadius] in pixels, or null for flat glass with no refraction. */
    fun optics(cornerRadius: Float?, shine: Float) {
        corner = cornerRadius
        this.shine = shine
        applyOptics()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyOptics()
    }

    // Rebuilt only when the size or the look changes
    private fun applyOptics() {
        if (!glassOpticsSupported) return
        val look = listOf(width, height, corner, shine)
        if (look == applied) return
        applied = look
        val radius = corner
        setRenderEffect(
            if (radius == null || width == 0 || height == 0) null
            else glassOptics(width.toFloat(), height.toFloat(), radius, resources.displayMetrics.density, shine)
        )
    }
}

@Composable
fun GlassPlate(source: View, tint: Color, cornerRadiusDp: Float, modifier: Modifier = Modifier, shine: Float = 1f) {
    val density = LocalDensity.current.density
    val frosted = LocalFrostedGlass.current
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PassiveGlassView(context).apply {
                enablePressEffect = false
                collectFrameStats = false
                // The app draws its own even rim; a highlight that leans with the phone made circles look lopsided
                enableSensorHighlight = false
                // The pre-lens fallback for colour fringing fails to compile on some renderers and throws while drawing
                enableChromaticAberration = false
                enableDynamicBackground = true
            }
        },
        update = { glass ->
            glass.backdropSource = source
            glass.cornerRadius = cornerRadiusDp * density
            glass.glassTint = tint.toArgb()
            // Frosted: heavy blur and no lensing. Liquid: Liquid Glass UI's edge optics over the library's blur,
            // or the library's own lens where AGSL is missing
            glass.blurAmount = if (frosted) 0.6f else 0.46f
            glass.refractionHeight = if (frosted || glassOpticsSupported) 0f else 160f
            glass.optics(if (frosted) null else cornerRadiusDp * density, shine)
        }
    )
}

/** Resistance that grows with distance, so a pull never travels further than [limit]. */
fun rubberBand(distance: Float, limit: Float): Float =
    if (limit <= 0f) 0f else distance.sign * limit * (1f - 1f / (abs(distance) * 0.55f / limit + 1f))

/**
 * Interactive glass: swells under the finger, leans and stretches towards it, then springs back.
 * Only watches the pointer, so clicks and drags underneath keep working.
 */
@Composable
fun Modifier.liquidPress(enabled: Boolean = true, grow: Float = 1.07f): Modifier {
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val limit = with(LocalDensity.current) { 14.dp.toPx() }
    if (!enabled) return this
    return this
        .pointerInput(limit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                scope.launch { press.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 520f)) }
                do {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                        .firstOrNull { it.id == down.id } ?: break
                    val moved = change.position - down.position
                    scope.launch { pull.snapTo(Offset(rubberBand(moved.x, limit), rubberBand(moved.y, limit))) }
                } while (change.pressed)
                scope.launch { press.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 380f)) }
                scope.launch { pull.animateTo(Offset.Zero, spring(dampingRatio = 0.82f, stiffness = 360f)) }
            }
        }
        .graphicsLayer {
            val swell = 1f + (grow - 1f) * press.value
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val x = abs(pull.value.x) / w
            val y = abs(pull.value.y) / h
            scaleX = swell + x * 0.6f - y * 0.3f
            scaleY = swell + y * 0.6f - x * 0.3f
            translationX = pull.value.x * 0.5f
            translationY = pull.value.y * 0.5f
        }
}
