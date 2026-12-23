package com.ios.safari.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ios.safari.engine.SafariWebView
import com.ios.safari.ui.theme.SafariTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * iOS-style scroll indicator: a thin pill that shows while the page scrolls, and thickens
 * into a handle that can be dragged when it is held.
 */
@Composable
fun WebScrollIndicator(webView: SafariWebView, modifier: Modifier = Modifier) {
    val colors = SafariTheme.colors
    var scrollY by remember(webView) { mutableIntStateOf(webView.scrollY) }
    var range by remember(webView) { mutableIntStateOf(0) }
    var extent by remember(webView) { mutableIntStateOf(0) }
    var ticks by remember(webView) { mutableIntStateOf(0) }
    var held by remember { mutableStateOf(false) }
    var visible by remember(webView) { mutableStateOf(false) }

    DisposableEffect(webView) {
        webView.onScrollMetrics = {
            scrollY = webView.scrollY
            range = webView.scrollRangeY
            extent = webView.scrollExtentY
            ticks++
        }
        onDispose { webView.onScrollMetrics = null }
    }
    LaunchedEffect(ticks, held) {
        if (ticks > 0) visible = true
        if (!held) {
            delay(1200)
            visible = false
        }
    }

    // Short pages need no indicator
    if (extent <= 0 || range < extent * 3 / 2) return
    val alpha by animateFloatAsState(if (visible || held) 1f else 0f, tween(250), label = "scrollAlpha")
    val width by animateDpAsState(if (held) 9.dp else 3.dp, label = "scrollWidth")

    BoxWithConstraints(modifier.fillMaxHeight().width(22.dp)) {
        val density = LocalDensity.current
        val track = with(density) { maxHeight.toPx() }
        val thumb = (track * extent / range).coerceAtLeast(with(density) { 44.dp.toPx() })
        val travel = (track - thumb).coerceAtLeast(1f)
        val top = travel * (scrollY.toFloat() / (range - extent)).coerceIn(0f, 1f)
        val latest = rememberUpdatedState(Triple(range, extent, travel))
        if (visible || held) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, top.roundToInt()) }
                    .width(22.dp)
                    .height(with(density) { thumb.toDp() })
                    // Keyed on the page only: a page that grows mid-drag must not cancel the gesture
                    .pointerInput(webView) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val metrics by latest
                            down.consume()
                            held = true
                            try {
                            webView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            // Work from scroll positions, because the thumb moves under the finger
                            var position = webView.scrollY.toFloat()
                            var lastInTrack = down.position.y + metrics.third * position / (metrics.first - metrics.second)
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val inTrack = change.position.y + metrics.third * webView.scrollY / (metrics.first - metrics.second)
                                position = (position + (inTrack - lastInTrack) * (metrics.first - metrics.second) / metrics.third)
                                    .coerceIn(0f, (metrics.first - metrics.second).toFloat())
                                lastInTrack = change.position.y + metrics.third * position / (metrics.first - metrics.second)
                                change.consume()
                                webView.scrollTo(webView.scrollX, position.roundToInt())
                            }
                            } finally {
                                held = false
                            }
                        }
                    }
                    .alpha(alpha),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    Modifier
                        .padding(end = 3.dp)
                        .width(width)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.label.copy(alpha = if (held) 0.55f else 0.35f))
                )
            }
        }
    }
}
