package com.ios.safari.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.ios.safari.engine.HISTORY_CORNER_DP
import com.ios.safari.engine.HistorySwipe

/** How dark the page underneath is while it is still fully covered. */
private const val DIM = 0.14f

/** The page being swiped to. Going back it lies under the live page, going forward it slides over it. */
@Composable
fun HistorySwipeLayer(swipe: HistorySwipe, over: Boolean, background: Color, modifier: Modifier = Modifier) {
    val direction = swipe.direction
    if (direction == 0 || over != (direction > 0 || swipe.covering)) return
    val forward = direction > 0 && !swipe.covering
    val back = direction < 0 && !swipe.covering
    // Going forward the live page is the one underneath, so it is greyed from here
    if (forward) Box(
        modifier.fillMaxSize().drawWithContent {
            drawRect(Color.Black, alpha = DIM * (swipe.distance / size.width).coerceIn(0f, 1f))
        }
    )
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = when {
                    swipe.covering -> 0f
                    direction < 0 -> -(size.width - swipe.distance) * 0.3f
                    else -> size.width - swipe.distance
                }
                if (forward) {
                    shape = RoundedCornerShape(HISTORY_CORNER_DP.dp)
                    clip = true
                    shadowElevation = 16.dp.toPx()
                }
            }
            .background(background)
            .drawWithContent {
                drawContent()
                // Brightens as it is uncovered
                if (back) drawRect(Color.Black, alpha = DIM * (1f - swipe.distance / size.width).coerceIn(0f, 1f))
            }
    ) {
        swipe.other?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
    }
    // The soft shadow the leaving page casts on the one under it
    if (back) Box(
        modifier
            .fillMaxHeight()
            .width(28.dp)
            .graphicsLayer { translationX = swipe.distance - size.width }
            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f))))
    )
}
