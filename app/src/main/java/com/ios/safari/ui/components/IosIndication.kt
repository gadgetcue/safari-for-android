package com.ios.safari.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.theme.LocalSafariColors
import kotlinx.coroutines.launch

/** Where a highlight sits inside a control, and how round it is. All values share one unit. */
data class HighlightShape(val bounds: Rect, val corner: Float)

/**
 * The shape follows the control: a circle for round buttons, a capsule for pills, an inset rounded
 * rectangle for full-width rows and a softer rounded rectangle for tiles. Sizes are in dp.
 */
fun highlightShape(width: Float, height: Float, capsule: Boolean = false): HighlightShape {
    val all = Rect(0f, 0f, width, height)
    return when {
        capsule || (height <= 64f && width <= 200f) -> HighlightShape(all, minOf(width, height) / 2f)
        height <= 72f -> HighlightShape(Rect(6f, 2f, width - 6f, height - 2f), 14f)
        else -> HighlightShape(all, 18f)
    }
}

/** The capsule under a pressed menu row, held in from the menu's sides. */
fun menuHighlight(width: Float, height: Float): HighlightShape {
    val side = minOf(8f, width / 8f)
    return HighlightShape(Rect(side, 0f, width - side, height), minOf(height / 2f, 22f))
}

/** iOS-style press dimming and keyboard focus ring, used by every clickable control. */
data class IosIndication(private val capsule: Boolean = false, private val menu: Boolean = false) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        IosIndicationNode(interactionSource, capsule, menu)

    companion object {
        /** For wide pills, such as the address bar, that would otherwise read as rows. */
        val Capsule = IosIndication(capsule = true)
        val MenuRow = IosIndication(menu = true)
    }
}

private class IosIndicationNode(
    private val source: InteractionSource,
    private val capsule: Boolean,
    private val menu: Boolean
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val press = Animatable(0f)
    private val focus = Animatable(0f)
    private val hover = Animatable(0f)
    private var touch = Offset.Unspecified

    override fun onAttach() {
        coroutineScope.launch {
            var presses = 0
            var focused = 0
            var hovers = 0
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> { presses++; touch = interaction.pressPosition }
                    is HoverInteraction.Enter -> hovers++
                    is HoverInteraction.Exit -> hovers--
                    is PressInteraction.Release, is PressInteraction.Cancel -> presses--
                    is FocusInteraction.Focus -> focused++
                    is FocusInteraction.Unfocus -> focused--
                }
                val down = presses > 0
                val ring = focused > 0
                // In fast and out slowly, so even a quick tap is seen
                launch {
                    if (down) press.animateTo(1f, tween(60))
                    else {
                        if (press.value > 0f) press.animateTo(1f, tween(40))
                        press.animateTo(0f, tween(280))
                    }
                }
                val over = hovers > 0
                launch { hover.animateTo(if (over) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 380f)) }
                launch { focus.animateTo(if (ring) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val pressed = press.value
        val ringed = focus.value
        val over = hover.value.coerceIn(0f, 1f)
        if (pressed <= 0f && ringed <= 0f && over <= 0f) return
        val colors = currentValueOf(LocalSafariColors)
        val shape = if (menu) menuHighlight(size.width / density, size.height / density)
            else highlightShape(size.width / density, size.height / density, capsule)
        val topLeft = Offset(shape.bounds.left, shape.bounds.top) * density
        val area = Size(shape.bounds.width, shape.bounds.height) * density
        val corner = CornerRadius(shape.corner * density)
        // A pointer resting on a control lifts a soft pane under it, as on iPadOS
        if (over > 0f) {
            drawRoundRect(colors.label.copy(alpha = 0.07f * over), topLeft, area, corner)
        }
        if (pressed > 0f) {
            val amount = pressed.coerceAtMost(1f)
            val control = !menu && (capsule || (size.height / density <= 64f && size.width / density <= 200f))
            val centre = if (touch != Offset.Unspecified) touch else Offset(size.width / 2f, size.height / 2f)
            if (control) {
                // Glass lights up from the finger. Measured on iOS: a round button turns white all over,
                // a long bar mostly round the touch, with a little blue at the edge of the light.
                // Dodging and adding leave black and white symbols as they were.
                val wide = area.width > area.height * 1.6f
                val mode = if (colors.isDark) BlendMode.Plus else BlendMode.ColorDodge
                val all = if (colors.isDark) (if (wide) 0.07f else 0.16f) else (if (wide) 0.3f else 0.75f)
                drawRoundRect(Color.White.copy(alpha = all * amount), topLeft, area, corner, blendMode = mode)
                val strength = amount * if (colors.isDark) 0.24f else 0.9f
                val light = Brush.radialGradient(
                    0f to Color.White.copy(alpha = strength),
                    0.45f to Color.White.copy(alpha = strength * 0.8f),
                    0.7f to Color(0xFF8FE3FF).copy(alpha = strength * 0.45f),
                    1f to Color.Transparent,
                    center = centre,
                    radius = (area.height * (1.5f + 0.3f * pressed)).coerceAtLeast(1f)
                )
                drawRoundRect(light, topLeft, area, corner, blendMode = mode)
            } else {
                // A row of a menu gets a pale capsule, any other row is shaded
                val wash = when {
                    !menu -> colors.label.copy(alpha = 0.10f * amount)
                    colors.isDark -> Color.White.copy(alpha = 0.14f * amount)
                    else -> Color.White.copy(alpha = 0.3f * amount)
                }
                drawRoundRect(wash, topLeft, area, corner)
                val light = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.22f * amount), Color.Transparent),
                    center = centre,
                    radius = (maxOf(area.width, area.height) * (0.55f + 0.35f * pressed)).coerceAtLeast(1f)
                )
                drawRoundRect(light, topLeft, area, corner)
            }
        }
        if (ringed > 0f) {
            // Drawn inside the edge so that clipping parents never cut it off; settles inwards as it appears
            val stroke = 3.dp.toPx()
            val inset = stroke / 2f - (1f - ringed) * 4.dp.toPx()
            drawRoundRect(
                color = colors.accent.copy(alpha = ringed.coerceIn(0f, 1f)),
                topLeft = topLeft + Offset(inset, inset),
                size = Size(area.width - inset * 2, area.height - inset * 2),
                cornerRadius = CornerRadius((shape.corner * density - inset).coerceAtLeast(0f)),
                style = Stroke(stroke)
            )
        }
    }
}
