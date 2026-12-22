package com.ios.safari.ui.components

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

/** iOS-style press dimming and keyboard focus ring, used by every clickable control. */
data class IosIndication(private val capsule: Boolean = false) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        IosIndicationNode(interactionSource, capsule)

    companion object {
        /** For wide pills, such as the address bar, that would otherwise read as rows. */
        val Capsule = IosIndication(capsule = true)
    }
}

private class IosIndicationNode(
    private val source: InteractionSource,
    private val capsule: Boolean
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val press = Animatable(0f)
    private val focus = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var presses = 0
            var focused = 0
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses++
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
                launch { focus.animateTo(if (ring) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val pressed = press.value
        val ringed = focus.value
        if (pressed <= 0f && ringed <= 0f) return
        val colors = currentValueOf(LocalSafariColors)
        val shape = highlightShape(size.width / density, size.height / density, capsule)
        val topLeft = Offset(shape.bounds.left, shape.bounds.top) * density
        val area = Size(shape.bounds.width, shape.bounds.height) * density
        val corner = CornerRadius(shape.corner * density)
        if (pressed > 0f) {
            drawRoundRect(colors.label.copy(alpha = 0.12f * pressed.coerceAtMost(1f)), topLeft, area, corner)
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
