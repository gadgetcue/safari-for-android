package com.ios.safari.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates

/** The tab card being dragged to a new place, and where every card's place is. */
class TabDrag {
    var id by mutableStateOf<String?>(null)
        private set
    private var finger by mutableStateOf(Offset.Zero)
    /** From the card's corner to where it was taken hold of. */
    private var grab = Offset.Zero
    val slots = HashMap<String, Rect>()

    fun start(tab: String, at: Offset) {
        val slot = slots[tab] ?: return
        id = tab
        finger = at
        grab = at - slot.topLeft
    }

    fun moveTo(at: Offset) { finger = at }

    fun end() { id = null }

    /** How far the dragged card is drawn from its place. */
    fun shift(tab: String): Offset = if (id != tab) Offset.Zero else slots[tab]?.let { finger - grab - it.topLeft } ?: Offset.Zero

    /** The card among [others] that the finger is over. */
    fun target(others: Collection<String>): String? = others.firstOrNull { it != id && slots[it]?.contains(finger) == true }

    val point: Offset get() = finger
}

/**
 * Holding a card lifts it. Moving then drags it; letting go without moving, or holding on a little
 * longer, opens its menu. A tap and a sideways swipe are left to the card.
 */
fun Modifier.holdToDrag(
    key: Any,
    coordinates: () -> LayoutCoordinates?,
    onLift: (Boolean) -> Unit,
    onDrag: (at: Offset) -> Unit,
    onMoved: (at: Offset) -> Unit,
    onDrop: () -> Unit,
    onMenu: () -> Unit
): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        fun root(at: Offset) = coordinates()?.takeIf { it.isAttached }?.localToRoot(at) ?: at
        // On the screen, not in the card: a scrolling grid carries the card along under the finger,
        // so inside the card the finger hardly moves and a slow scroll would pass for a long press
        val start = root(down.position)
        // Anything that moves or lifts first is a tap, a scroll or a swipe
        val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: break
                // The press itself comes round again here, already consumed by the card's own tap
                if (!change.previousPressed) continue
                if (!change.pressed || change.isConsumed || (root(change.position) - start).getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (early != null) return@awaitEachGesture
        onLift(true)
        var dragging = false
        var menu = false
        var last = down.position
        try {
            while (true) {
                // Held still long enough, the menu comes without waiting for the finger to lift
                val event = if (dragging || menu) awaitPointerEvent(PointerEventPass.Initial)
                else withTimeoutOrNull(MENU_AFTER_MS) { awaitPointerEvent(PointerEventPass.Initial) }
                if (event == null) {
                    menu = true
                    onMenu()
                    continue
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                last = change.position
                // Neither the grid behind nor the card's own tap may have this gesture now
                change.consume()
                if (!change.pressed) break
                if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    dragging = true
                    onDrag(root(down.position))
                }
                if (dragging) onMoved(root(last))
            }
            if (!dragging && !menu) {
                menu = true
                onMenu()
            }
        } finally {
            if (dragging) onDrop()
            if (!menu) onLift(false)
        }
    }
}

private const val MENU_AFTER_MS = 450L
