package com.ios.safari.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ios.safari.engine.PullToRefresh

private const val SPOKES = 8
private const val TURN_MS = 800L

/**
 * The iOS activity spinner above a pulled page. Its spokes appear one by one, clockwise, as the page
 * comes down, and it steps round while the page reloads.
 */
@Composable
fun PullSpinner(pull: PullToRefresh, onDark: Boolean, modifier: Modifier = Modifier) {
    val step = remember { mutableIntStateOf(0) }
    LaunchedEffect(pull.refreshing) {
        step.intValue = 0
        if (!pull.refreshing) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (true) withFrameMillis { step.intValue = ((it - start) % TURN_MS * SPOKES / TURN_MS).toInt() }
    }
    val color = if (onDark) Color(0xFFEBEBF5) else Color(0xFF3C3C43)

    // The offset is read only while drawing, so following the finger recomposes nothing
    Canvas(modifier.width(40.dp).height(PullToRefresh.REST_DP.dp).testTag("pull-spinner")) {
        val offset = pull.offset
        if (offset <= 0f) return@Canvas
        val refreshing = pull.refreshing
        val progress = pull.progress
        // Sits in the middle of the gap, then stays put once the gap is taller than its resting height
        val centre = Offset(size.width / 2f, minOf(offset, size.height) / 2f)
        val shown = (offset / size.height).coerceIn(0f, 1f)
        val scale = if (refreshing) shown else 0.6f + 0.4f * progress
        val inner = 5.dp.toPx() * scale
        val outer = 11.dp.toPx() * scale
        for (i in 0 until SPOKES) {
            val alpha = if (refreshing) {
                // The brightest spoke leads and the ones behind it fade
                0.75f - 0.55f * ((step.intValue - i + SPOKES) % SPOKES) / (SPOKES - 1)
            } else {
                // The first eighth of the pull is too small a gap to draw in
                0.6f * ((progress * (SPOKES + 1) - 1f) - i).coerceIn(0f, 1f)
            }
            if (alpha <= 0f) continue
            rotate(i * 360f / SPOKES, centre) {
                drawLine(
                    color.copy(alpha = alpha),
                    Offset(centre.x, centre.y - inner),
                    Offset(centre.x, centre.y - outer),
                    strokeWidth = 2.5.dp.toPx() * scale,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
