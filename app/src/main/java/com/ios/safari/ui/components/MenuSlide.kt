package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * A finger sliding over an open menu, as on iOS: the row under it lights, lifting there chooses it,
 * and the whole glass leans and stretches after the finger.
 */
class MenuSlide {
    /** Where the sliding finger is, in the pop-up's own root. Unspecified while nothing slides. */
    var at by mutableStateOf(Offset.Unspecified)

    class Row(var bounds: Rect = Rect.Zero, var choose: (() -> Unit)? = null)

    val rows = LinkedHashSet<Row>()

    fun under(point: Offset): Row? = rows.firstOrNull { point != Offset.Unspecified && it.bounds.contains(point) }
}

val LocalMenuSlide = staticCompositionLocalOf<MenuSlide?> { null }

/** For the menu itself. [canSlide] is false where the finger is needed to scroll a long menu. */
@Composable
fun Modifier.menuSlide(slide: MenuSlide, canSlide: () -> Boolean): Modifier {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val give = with(LocalDensity.current) { 28.dp.toPx() }
    val own = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return graphicsLayer {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        val x = pull.value.x / w
        val y = pull.value.y / h
        scaleX = 1f + kotlin.math.abs(x) * 0.5f - kotlin.math.abs(y) * 0.2f
        scaleY = 1f + kotlin.math.abs(y) * 0.5f - kotlin.math.abs(x) * 0.2f
        translationX = pull.value.x * 0.6f
        translationY = pull.value.y * 0.6f
    }
        // Placed after the layer, so the finger is read in the menu as it is drawn
        .onGloballyPositioned { own[0] = it }
        .pointerInput(slide) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                fun root(p: Offset) = own[0]?.takeIf { it.isAttached }?.localToRoot(p) ?: p
                val start = root(down.position)
                var sliding = false
                var lit: MenuSlide.Row? = null
                try {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        val point = root(change.position)
                        if (!sliding && canSlide() && (point - start).getDistance() > viewConfiguration.touchSlop) sliding = true
                        if (!change.pressed) {
                            if (sliding) {
                                change.consume()
                                slide.under(point)?.choose?.invoke()
                            }
                            break
                        }
                        if (sliding) {
                            change.consume()
                            slide.at = point
                            val now = slide.under(point)
                            if (now != null && now !== lit) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lit = now
                            val moved = point - start
                            scope.launch { pull.snapTo(Offset(rubberBand(moved.x, give), rubberBand(moved.y, give))) }
                        }
                    }
                } finally {
                    slide.at = Offset.Unspecified
                    scope.launch { pull.animateTo(Offset.Zero, spring(dampingRatio = 0.6f, stiffness = 320f)) }
                }
            }
        }
}
