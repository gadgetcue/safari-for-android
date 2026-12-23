package com.ios.safari.ui.components

import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.unit.dp

/** True when the person picked frosted glass instead of clear liquid glass. */
val LocalFrostedGlass = compositionLocalOf { false }

/** Counts open pop-up menus. They live in their own windows, so the screen behind is told this way. */
object OpenMenus {
    val count = mutableIntStateOf(0)
}

@Composable
fun CountAsOpenMenu() {
    DisposableEffect(Unit) {
        OpenMenus.count.intValue++
        onDispose { OpenMenus.count.intValue-- }
    }
}

/**
 * Frosts whatever sits behind a pop-up, so every menu, sheet and alert shares one look.
 * Android 12 and later; older versions keep the plain dimming.
 */
@Composable
fun Modifier.frostedBehind(popupOpen: Boolean, enabled: Boolean): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val amount by animateFloatAsState(if (popupOpen) 1f else 0f, tween(220), label = "frost")
    return graphicsLayer {
        val radius = 22.dp.toPx() * amount
        renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Clamp) else null
    }
}

/** A pop-up springs open and then gives and stretches towards the finger, like liquid glass. */
@Composable
fun Modifier.liquidPopup(): Modifier {
    val open = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f)) }
    return this
        .graphicsLayer {
            scaleX = open.value
            scaleY = open.value
        }
        .liquidPress(grow = 1.015f)
}
