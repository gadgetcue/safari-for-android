package com.ios.safari.ui.components

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.launch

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

// The recording this part of the screen is inside. Nothing may blur it from there: it would draw itself,
// over and over, until the render thread overflowed and the app closed.
val LocalEnclosingBackdrop = compositionLocalOf<Backdrop?> { null }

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
fun Modifier.backdropBlur(source: Backdrop? = LocalBackdrop.current, lensCornerDp: Float? = null): Modifier {
    val enclosing = LocalEnclosingBackdrop.current
    val backdrop = source?.takeIf { it !== enclosing } ?: return this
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
                blurred.renderEffect = if (lensCornerDp != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // Blur first, then bend the blurred page at the edge
                    android.graphics.RenderEffect.createChainEffect(
                        glassOptics(size.width, size.height, lensCornerDp.dp.toPx(), density, 0f),
                        android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.CLAMP)
                    ).asComposeRenderEffect()
                } else {
                    BlurEffect(radius, radius, TileMode.Clamp)
                }
                // Kept at the page's own strength; the tint above keeps pop-ups neutral
                blurred.colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                    androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(1.0f) }
                )
                drawLayer(blurred)
            }
        }
}

/** The growing menu of Liquid Glass UI: a spring's period and damping for each way it grows. */
object MenuGrow {
    val across = Period(0.33f, 1f)
    val along = Period(0.43f, 0.65f)
}

/**
 * A pop-up is thrown open: its width arrives first and its height follows, a little past itself and
 * back. With an [anchor] (the button, on screen) it grows from the corner nearest to it.
 */
@Composable
fun Modifier.liquidPopup(from: Float = 0.9f, anchor: Offset? = null): Modifier {
    val across = remember { Animatable(from) }
    val along = remember { Animatable(from) }
    var place by remember { mutableStateOf<Pair<Offset, IntSize>?>(null) }
    LaunchedEffect(Unit) {
        // A popup's window takes a few frames to appear; growing before then is never seen
        snapshotFlow { place }.filterNotNull().first()
        withFrameNanos { }
        launch { across.animateTo(1f, spring(MenuGrow.across.damping, MenuGrow.across.stiffness)) }
        along.animateTo(1f, spring(MenuGrow.along.damping, MenuGrow.along.stiffness))
    }
    return this
        .onGloballyPositioned { place = it.positionOnScreen() to it.size }
        .graphicsLayer {
            val (at, size) = place ?: (Offset.Zero to IntSize.Zero)
            if (anchor != null && size.width > 0 && size.height > 0) {
                transformOrigin = TransformOrigin(
                    ((anchor.x - at.x) / size.width).coerceIn(0f, 1f),
                    if (anchor.y > at.y + size.height / 2f) 1f else 0f
                )
            }
            scaleX = across.value
            scaleY = along.value
        }
}
