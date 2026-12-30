package com.ios.safari.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/** Where the screen was last pressed, in screen pixels: what a pop-up with no button grows out of. */
object LastTouch {
    var at = Offset.Unspecified

    /** A button-sized spot round the press. Empty before the first press. */
    fun spot(density: Float): Rect =
        if (at == Offset.Unspecified) Rect.Zero else Rect(at, 22f * density)
}

/** The search bar menu's springs, for every other pop-up: 0 is what was pressed, 1 the open menu. */
@Composable
fun rememberDrop(visible: Boolean, quickClose: Boolean = false): Animatable<Float, *> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.animateTo(
            if (visible) 1f else 0f,
            if (visible) spring(MenuMorph.OPEN_DAMPING, MenuMorph.OPEN_STIFFNESS, 0.001f)
            // A dismissed long-press menu gets out of the way quicker than the search bar's menu folds up
            else if (quickClose) spring(1f, 900f, 0.001f)
            else spring(MenuMorph.CLOSE_DAMPING, MenuMorph.CLOSE_STIFFNESS, 0.001f)
        )
    }
    return progress
}

/**
 * The pop-up pours out of [source] (screen pixels) and goes back into it: a round drop that widens
 * into the panel, its edge catching the light while it is loose. [shadow] is the strength of the
 * shadow that follows the drop; the panel itself must then draw none, or the clip would cut it off
 * until the spring came to rest.
 */
@Composable
fun Modifier.dropFrom(source: Rect, progress: () -> Float, corner: Dp = 26.dp, shadow: Float = 0f): Modifier {
    var panel by remember { mutableStateOf(Rect.Zero) }
    return onGloballyPositioned { panel = Rect(it.positionOnScreen(), it.size.toSize()) }
        .drawWithContent {
            val p = progress()
            if (kotlin.math.abs(p - 1f) < 0.002f) {
                if (shadow > 0f) {
                    val rest = RoundRect(size.toRect(), CornerRadius(corner.toPx()))
                    drawGlassShadow(Path().apply { addRoundRect(rest) }, shadow)
                }
                return@drawWithContent drawContent()
            }
            if (panel.isEmpty || p <= 0.004f) return@drawWithContent
            val from = if (source.isEmpty) Rect(panel.center, 22.dp.toPx()) else source
            // A long row pressed still starts as a drop, not as a bar
            val drop = Rect(from.center, minOf(from.width, from.height, 56.dp.toPx()) / 2f)
            val now = lerp(drop, panel, p).translate(-panel.topLeft.x, -panel.topLeft.y)
            if (now.width <= 1f || now.height <= 1f) return@drawWithContent
            val round = minOf(now.width, now.height) / 2f
            val radius = round + (minOf(corner.toPx(), round) - round) * MenuMorph.smooth(0.7f, 1f, p)
            val outline = Path().apply { addRoundRect(RoundRect(now, CornerRadius(radius))) }
            if (shadow > 0f) drawGlassShadow(outline, shadow * MenuMorph.smooth(0f, 0.6f, p))
            clipPath(outline) {
                withTransform({
                    translate(now.left, now.top)
                    scale(now.width / size.width, now.height / size.height, Offset.Zero)
                }) { this@drawWithContent.drawContent() }
            }
            val edge = 1f - MenuMorph.smooth(0.85f, 1f, p)
            drawPath(outline, Color.Black.copy(alpha = 0.14f * edge), style = Stroke(1.4.dp.toPx()))
            drawPath(outline, Color.White.copy(alpha = 0.75f * edge), style = Stroke(0.7.dp.toPx()))
        }
}

/** Rows sharpen as the drop fills, and are gone soon after it starts back. */
fun Modifier.dropRows(progress: () -> Float, closing: () -> Boolean): Modifier = graphicsLayer {
    val p = progress()
    alpha = MenuMorph.smooth(if (closing()) 0.55f else 0.3f, 0.95f, p)
    val soft = (1f - MenuMorph.smooth(0.6f, 1f, p)) * 12.dp.toPx()
    renderEffect = if (soft > 0.5f && Build.VERSION.SDK_INT >= 31) BlurEffect(soft, soft, TileMode.Decal) else null
}
