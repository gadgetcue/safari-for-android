package com.ios.safari.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalWindowInfo
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.ios.safari.ui.theme.SafariColors
import com.ios.safari.ui.theme.popupTint

/** Android 8 ignores this for shapes, so those phones draw no shadow. */
private fun DrawScope.shadowPaint(blur: Dp, alpha: Float, drop: Dp) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = android.graphics.Color.BLACK
    setShadowLayer(blur.toPx(), 0f, drop.toPx(), Color.Black.copy(alpha = alpha).toArgb())
}

private fun DrawScope.drawOutside(path: Path, paint: Paint) = clipPath(path, ClipOp.Difference) {
    drawIntoCanvas { it.nativeCanvas.drawPath((path as androidx.compose.ui.graphics.AndroidPath).internalPath, paint) }
}

/** A soft shadow round [path], for a shape that changes from frame to frame. */
internal fun DrawScope.drawGlassShadow(path: Path, alpha: Float, blur: Dp = POPUP_SHADOW) =
    drawOutside(path, shadowPaint(blur, alpha, blur / 3))

internal val POPUP_SHADOW = 24.dp

internal fun popupShadowAlpha(dark: Boolean) = if (dark) 0.5f else 0.2f

/**
 * A soft shadow drawn only outside [shape]. The platform's elevation shadow also shows through a
 * translucent fill, as a darker box inside the card.
 */
fun Modifier.glassShadow(shape: Shape, blur: Dp, alpha: Float, drop: Dp = blur / 3): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    var paint: Paint? = null
    onDrawBehind { drawOutside(path, paint ?: shadowPaint(blur, alpha, drop).also { paint = it }) }
}

/** Light caught on the edge of a piece of glass: bright above and below, a faint line down the sides. */
fun Modifier.glassRim(shape: Shape, dark: Boolean): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val side = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.07f)
    val brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (dark) 0.28f else 1f),
        0.3f to side,
        0.7f to side,
        1f to Color.White.copy(alpha = if (dark) 0.14f else 0.9f)
    )
    // Half of the stroke falls outside the clipped shape
    val width = Stroke(1.6.dp.toPx())
    onDrawWithContent {
        drawContent()
        drawPath(path, brush, style = width)
    }
}

/** True where a pop-up has something behind it that it can blur. */
@Composable
fun popupBlurs(): Boolean = LocalBackdrop.current.let { it != null && it !== LocalEnclosingBackdrop.current }

/**
 * Liquid Glass for menus and pop-up cards: the screen behind, blurred and bent at the edge, a thin
 * tint, a lit rim and a shadow that lifts it above the cards under it. A pop-up that pours open
 * passes lifted = false, and [dropFrom] draws the shadow round the drop.
 */
@Composable
fun Modifier.popupGlass(colors: SafariColors, corner: Dp, lifted: Boolean = true): Modifier {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(corner)
    val blurs = popupBlurs()
    val frosted = LocalFrostedGlass.current
    val fill = when {
        !blurs -> colors.glassElevated.copy(alpha = 0.98f)
        // The same dark glass whatever the style, so every menu and bar is one colour
        frosted || colors.isDark -> colors.popupTint
        // Thinner than a frosted menu, so the slider has to move it further to be seen
        else -> colors.popupTint.copy(
            alpha = (colors.popupTint.alpha * 0.62f + 0.35f * (colors.liquidGlassTint - 0.42f)).coerceIn(0.35f, 0.9f)
        )
    }
    val screen = LocalBackdrop.current?.takeIf { blurs }
    val shadow = if (lifted) glassShadow(shape, POPUP_SHADOW, popupShadowAlpha(colors.isDark)) else this
    if (screen != null && usesGlasmio() && android.os.Build.VERSION.SDK_INT >= 31) {
        return shadow
            .clip(shape)
            .glasmioOver(screen, shape, fill, colors.background, 16.dp)
    }
    return shadow
        .clip(shape)
        .backdropBlur(lensCornerDp = if (frosted) null else corner.value)
        .background(fill)
        .glassRim(shape, colors.isDark)
}

/** A card resting on a sheet: the same lit edge as a pop-up, with a much lower shadow. */
fun Modifier.glassCardShadow(shape: Shape, dark: Boolean): Modifier =
    glassShadow(shape, blur = 10.dp, alpha = if (dark) 0.35f else 0.09f)

fun Modifier.glassCard(shape: Shape, colors: SafariColors): Modifier {
    val base = colors.cardBackground
    val top = if (colors.isDark) lerp(base, Color.White, 0.06f) else base
    val bottom = if (colors.isDark) base else lerp(base, colors.groupedBackground, 0.35f)
    return clip(shape).background(Brush.verticalGradient(listOf(top, bottom))).glassRim(shape, colors.isDark)
}

/** The menu's window covers the screen, so the drop can travel from the button to the menu. */
private object WholeScreen : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

/**
 * The menu's own window. It pours out of [source] (the button or row, on screen) as the search bar's
 * menu does, and goes back into it.
 */
@Composable
internal fun GlassMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    colors: SafariColors,
    source: Rect,
    modifier: Modifier,
    /** Dims all but [source], as iOS does behind the menu of a long press. */
    dims: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val drop = rememberDrop(expanded, quickClose = true)
    val gone by remember { derivedStateOf { drop.value <= 0.004f } }
    if (!expanded && gone) return
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val tallest = (com.ios.safari.ui.theme.screenConfiguration().screenHeightDp - 96).dp
    val closing by rememberUpdatedState(!expanded)
    CompositionLocalProvider(LocalEnclosingBackdrop provides null) {
        Popup(
            popupPositionProvider = WholeScreen,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = expanded, clippingEnabled = false)
        ) {
            var origin by remember { mutableStateOf(Offset.Zero) }
            val slide = remember { MenuSlide() }
            val scroll = rememberScrollState()
            Layout(
                content = {
                    Column(
                        modifier = modifier
                            .menuSlide(slide) { scroll.maxValue == 0 }
                            .dropFrom(source, { drop.value }, shadow = popupShadowAlpha(colors.isDark))
                            .popupGlass(colors, 26.dp, lifted = false)
                            // Taps between rows stay in the menu
                            .pointerInput(Unit) { detectTapGestures { } }
                            .dropRows({ drop.value }, { closing })
                            .padding(vertical = 8.dp)
                            .widthIn(min = 230.dp, max = 286.dp)
                            .width(IntrinsicSize.Max)
                            .heightIn(max = tallest)
                            .iosBounce()
                            .verticalScroll(scroll, overscrollEffect = null)
                    ) {
                        CountAsOpenMenu()
                        CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides IosIndication.MenuRow, LocalMenuSlide provides slide) {
                            content()
                        }
                    }
                },
                modifier = Modifier
                    .size(with(density) { window.width.toDp() }, with(density) { window.height.toDp() })
                    .onGloballyPositioned { origin = it.positionOnScreen() }
                    .drawBehind {
                        if (!dims || source.isEmpty) return@drawBehind
                        val bar = source.translate(-origin.x, -origin.y)
                        val hole = Path().apply { addRoundRect(RoundRect(bar, CornerRadius(bar.height / 2f))) }
                        clipPath(hole, ClipOp.Difference) {
                            drawRect(Color.Black.copy(alpha = 0.42f * drop.value.coerceIn(0f, 1f)))
                        }
                    }
                    .pointerInput(onDismissRequest) { detectTapGestures { onDismissRequest() } }
            ) { measurables, constraints ->
                val menu = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
                val anchor = source.translate(-origin.x, -origin.y)
                val margin = 48.dp.roundToPx()
                val side = 8.dp.roundToPx()
                val wide = constraints.maxWidth
                val high = constraints.maxHeight
                // Under the button and left edges together, else right edges; above it where there is no room
                val x = listOf(anchor.left.toInt(), anchor.right.toInt() - menu.width)
                    .firstOrNull { it >= side && it + menu.width <= wide - side }
                    ?: (wide - menu.width - side).coerceAtLeast(0)
                val y = listOf(anchor.bottom.toInt(), anchor.top.toInt() - menu.height)
                    .firstOrNull { it >= margin && it + menu.height <= high - margin }
                    ?: (high - margin - menu.height).coerceAtLeast(margin)
                layout(wide, high) { menu.place(x, y) }
            }
        }
    }
}
