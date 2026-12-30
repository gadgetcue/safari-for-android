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
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.IntSize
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
data class IosIndication(
    private val capsule: Boolean = false,
    private val menu: Boolean = false,
    // Only the light, with no shading: for what already lifts when pressed
    private val lightOnly: Boolean = false,
    // For controls over video, which are dark whatever the theme is
    private val onDark: Boolean = false,
    // For rows that are capsules from end to end, as in a sidebar
    private val pill: Boolean = false,
    // The corner of a card, in dp, so that the ring follows its edge instead of being cut by it
    private val card: Float = 0f
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        IosIndicationNode(interactionSource, capsule, menu, lightOnly, onDark, pill, card)

    companion object {
        /** For wide pills, such as the address bar, that would otherwise read as rows. */
        val Capsule = IosIndication(capsule = true)
        val MenuRow = IosIndication(menu = true)
        val Glow = IosIndication(lightOnly = true)
        val OnVideo = IosIndication(onDark = true)
        val SidebarRow = IosIndication(pill = true)
        /** The Start Page cards. */
        val Card = IosIndication(card = 22f)
    }
}

private class IosIndicationNode(
    private val source: InteractionSource,
    private val capsule: Boolean,
    private val menu: Boolean,
    private val lightOnly: Boolean,
    private val onDark: Boolean,
    private val pill: Boolean,
    private val card: Float
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode, PointerInputModifierNode {

    private val press = Animatable(0f)
    private val focus = Animatable(0f)
    private val hover = Animatable(0f)
    private var touch = Offset.Unspecified

    // The light goes where the finger goes. Watched only, never consumed.
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial) return
        val finger = pointerEvent.changes.firstOrNull { it.pressed } ?: return
        if (finger.position != touch) {
            touch = finger.position
            if (press.value > 0f) invalidateDraw()
        }
    }

    override fun onCancelPointerInput() {}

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
        val dark = onDark || colors.isDark
        val shape = if (menu) menuHighlight(size.width / density, size.height / density)
            else if (pill) HighlightShape(Rect(0f, 0f, size.width / density, size.height / density), minOf(size.width, size.height) / density / 2f)
            else if (card > 0f) HighlightShape(Rect(0f, 0f, size.width / density, size.height / density), card)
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
            val control = !menu && !lightOnly && !pill && (capsule || (size.height / density <= 64f && size.width / density <= 200f))
            val centre = if (touch != Offset.Unspecified) touch else Offset(size.width / 2f, size.height / 2f)
            if (control) {
                // Glass lights up from the finger. Measured on iOS: a round button turns white all over,
                // a long bar mostly round the touch, with a little blue at the edge of the light.
                // Dodging and adding leave black and white symbols as they were.
                val wide = area.width > area.height * 1.6f
                val mode = if (dark) BlendMode.Plus else BlendMode.ColorDodge
                val all = if (dark) (if (wide) 0.07f else 0.16f) else (if (wide) 0.3f else 0.75f)
                drawRoundRect(Color.White.copy(alpha = all * amount), topLeft, area, corner, blendMode = mode)
                val strength = amount * if (dark) 0.24f else 0.9f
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
                    lightOnly -> Color.Transparent
                    !menu -> colors.label.copy(alpha = 0.08f * amount)
                    dark -> Color.White.copy(alpha = 0.14f * amount)
                    else -> Color.White.copy(alpha = 0.3f * amount)
                }
                drawRoundRect(wash, topLeft, area, corner)
                // The same light as on the address bar, round the finger. Laid over rather than
                // dodged, so that it also shows on a white row.
                val reach = minOf(area.height.coerceAtLeast(56.dp.toPx()) * 1.6f, maxOf(area.width, area.height))
                val light = Brush.radialGradient(
                    0f to Color.White.copy(alpha = (if (dark) 0.22f else 0.5f) * amount),
                    0.4f to Color.White.copy(alpha = (if (dark) 0.14f else 0.32f) * amount),
                    0.7f to Color(0xFF6FD6FF).copy(alpha = (if (dark) 0.10f else 0.22f) * amount),
                    1f to Color.Transparent,
                    center = centre,
                    radius = (reach * (0.85f + 0.15f * pressed)).coerceAtLeast(1f)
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
