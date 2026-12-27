package com.ios.safari.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ios.safari.engine.PullToRefresh

private const val SPOKES = 8
private const val DEGREES_PER_SECOND = 300f

/** How far the page is down, in dp, when the first spoke shows, and the step to each one after. */
private const val FIRST_SPOKE_DP = 52f
private const val SPOKE_STEP_DP = 14f
private const val SPOKE_FADE_DP = 22f

/**
 * The iOS activity spinner above a pulled page. It stays in one place while the page slides down off
 * it. Its spokes fade in one by one, clockwise; it swells once as the reload starts and then turns.
 */
@Composable
fun PullSpinner(pull: PullToRefresh, onDark: Boolean, modifier: Modifier = Modifier) {
    val turned = remember { mutableFloatStateOf(0f) }
    val swell = remember { Animatable(1f) }
    LaunchedEffect(pull.refreshing) {
        turned.floatValue = 0f
        if (!pull.refreshing) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { turned.floatValue = (it - start) / 1e9f * DEGREES_PER_SECOND }
    }
    LaunchedEffect(pull.refreshing) {
        if (!pull.refreshing) return@LaunchedEffect
        swell.animateTo(1.2f, tween(90))
        swell.animateTo(1f, tween(140))
    }
    val color = if (onDark) Color(0xFF7A808B) else Color(0xFF85858B)

    // The offset is read only while drawing, so following the finger recomposes nothing
    Canvas(modifier.width(40.dp).height(56.dp).testTag("pull-spinner")) {
        val offset = pull.offset / density
        if (offset <= 0f) return@Canvas
        val refreshing = pull.refreshing
        val angle = turned.floatValue
        // While reloading a fading tail grows in behind the leading spoke
        val tail = (angle / 150f).coerceIn(0f, 1f) * 0.65f
        // The page covering it again takes it away
        val leaving = if (refreshing) (offset / PullToRefresh.REST_DP).coerceIn(0f, 1f) else 1f
        val scale = if (refreshing) swell.value else 1f
        val inner = 6.8.dp.toPx() * scale
        val outer = 13.2.dp.toPx() * scale
        for (i in 0 until SPOKES) {
            val alpha = if (refreshing) {
                (1f - tail * ((SPOKES - i) % SPOKES) / (SPOKES - 1)) * leaving
            } else {
                val shown = ((offset - FIRST_SPOKE_DP - i * SPOKE_STEP_DP) / SPOKE_FADE_DP).coerceIn(0f, 1f)
                val strength = (offset / PullToRefresh.TRIGGER_DP).coerceIn(0f, 1f)
                shown * (0.4f + 0.6f * strength)
            }
            if (alpha <= 0f) continue
            rotate(i * 360f / SPOKES + angle, center) {
                drawLine(
                    color.copy(alpha = alpha),
                    Offset(center.x, center.y - inner),
                    Offset(center.x, center.y - outer),
                    strokeWidth = 3.7.dp.toPx() * scale,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
