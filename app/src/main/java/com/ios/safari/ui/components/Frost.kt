package com.ios.safari.ui.components

import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import android.os.Build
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

/** The screen under the pop-ups, kept as a layer so each pop-up can blur the part it covers. */
class Backdrop(val layer: GraphicsLayer) {
    var active by mutableStateOf(false)
    var origin by mutableStateOf(Offset.Zero)
}

val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/** What lies under the bars and buttons. Only handed to chrome drawn outside that content. */
val LocalChromeBackdrop = compositionLocalOf<Backdrop?> { null }

/** Null below Android 12 or when the person turned pop-up blur off. */
@Composable
fun rememberBackdrop(enabled: Boolean, popupOpen: Boolean): Backdrop? {
    val layer = rememberGraphicsLayer()
    val backdrop = remember(layer) { Backdrop(layer) }
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    SideEffect { backdrop.active = popupOpen }
    return backdrop
}

/** Marks what pop-ups look through. It is only copied into the layer while a pop-up is open. */
fun Modifier.backdropSource(backdrop: Backdrop?): Modifier {
    if (backdrop == null) return this
    return onGloballyPositioned { backdrop.origin = it.positionOnScreen() }
        .drawWithContent {
            if (backdrop.active && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                backdrop.layer.record { this@drawWithContent.drawContent() }
                drawLayer(backdrop.layer)
            } else {
                drawContent()
            }
        }
}

/** Blurs what lies behind this shape, inside its own shape only. Put it after clip(). */
@Composable
fun Modifier.backdropBlur(source: Backdrop? = LocalBackdrop.current): Modifier {
    val backdrop = source ?: return this
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { origin = it.positionOnScreen() }
        .drawBehind {
            if (backdrop.active && backdrop.layer.size.width > 0 && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                val shift = backdrop.origin - origin
                blurred.record {
                    translate(shift.x, shift.y) { drawLayer(backdrop.layer) }
                }
                val radius = 30.dp.toPx()
                blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                // Colours behind the glass come through richer, as they do on iOS
                blurred.colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                    androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(1.6f) }
                )
                drawLayer(blurred)
            }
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
