package com.ios.safari.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.ios.safari.engine.HistorySwipe

/** The page being swiped to. Going back it lies under the live page, going forward it slides over it. */
@Composable
fun HistorySwipeLayer(swipe: HistorySwipe, over: Boolean, background: Color, modifier: Modifier = Modifier) {
    val direction = swipe.direction
    if (direction == 0 || over != (direction > 0 || swipe.covering)) return
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = when {
                    swipe.covering -> 0f
                    direction < 0 -> -(size.width - swipe.distance) * 0.3f
                    else -> size.width - swipe.distance
                }
                shadowElevation = if (direction > 0 && !swipe.covering) 24f else 0f
            }
            .background(background)
    ) {
        swipe.other?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize()) }
    }
}
