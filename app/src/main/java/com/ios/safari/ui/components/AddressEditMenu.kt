package com.ios.safari.ui.components

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** What the text field is offering to do with its text, and where that text is on screen. */
class EditOffer(
    val rect: Rect,
    val cut: (() -> Unit)?,
    val copy: (() -> Unit)?,
    val paste: (() -> Unit)?,
    val selectAll: (() -> Unit)?
)

/** Takes the place of Android's copy bar, so that Safari's own can be drawn. */
class SafariTextToolbar : TextToolbar {
    var offer by mutableStateOf<EditOffer?>(null)
        private set

    override val status: TextToolbarStatus
        get() = if (offer == null) TextToolbarStatus.Hidden else TextToolbarStatus.Shown

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        offer = EditOffer(rect, onCutRequested, onCopyRequested, onPasteRequested, onSelectAllRequested)
    }

    override fun hide() { offer = null }
}

private class Choice(val label: String, val icon: SafariIcon, val run: () -> Unit)

private class AboveText(private val text: Rect, private val gap: Int, private val edge: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (text.center.x - popupContentSize.width / 2f).toInt()
            .coerceIn(edge, (windowSize.width - popupContentSize.width - edge).coerceAtLeast(edge))
        val above = text.top.toInt() - gap - popupContentSize.height
        // A field at the top of the screen has its menu under it
        return IntOffset(x, if (above >= edge) above else text.bottom.toInt() + gap)
    }
}

/**
 * Safari's edit menu for the address field, as on iPhone: a small bar over the text, whose arrow
 * pours it out into a menu.
 */
@Composable
fun AddressEditMenu(
    toolbar: SafariTextToolbar,
    link: String?,
    onOpenLink: (String) -> Unit,
    onAddReadingList: (String) -> Unit,
    onShare: (String) -> Unit,
    onPasswords: () -> Unit
) {
    val offer = toolbar.offer ?: return
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    var open by remember(offer) { mutableStateOf(false) }
    var autoFill by remember(offer) { mutableStateOf(false) }

    fun act(action: () -> Unit) = { toolbar.hide(); action() }
    val assistant = act {
        runCatching { context.startActivity(Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val fill = if (colors.isDark) Color(0xF52C2C30) else Color(0xF7F7F7F9)
    val rim = if (colors.isDark) Color(0x30FFFFFF) else Color(0x14000000)

    fun Modifier.glass(corner: Int) = shadow(14.dp, RoundedCornerShape(corner.dp))
        .clip(RoundedCornerShape(corner.dp))
        .background(fill)
        .border(0.7.dp, rim, RoundedCornerShape(corner.dp))

    Popup(
        popupPositionProvider = with(density) { AboveText(offer.rect, 8.dp.roundToPx(), 8.dp.roundToPx()) },
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        var arrow by remember { mutableStateOf(Rect.Zero) }
        val drop = remember { Animatable(0f) }
        val turn = remember { Animatable(0f) }
        var asked by remember(offer) { mutableStateOf(false) }
        LaunchedEffect(asked) {
            if (asked) {
                // The arrow turns down, then the bar gives way to the drop
                turn.animateTo(90f, tween(100))
                open = true
                drop.animateTo(1f, spring(MenuMorph.OPEN_DAMPING, MenuMorph.OPEN_STIFFNESS, 0.001f))
            } else {
                turn.snapTo(0f)
                drop.snapTo(0f)
            }
        }

        if (!open) {
            Row(
                Modifier.glass(21).height(42.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                @Composable
                fun Word(label: String, onClick: () -> Unit) {
                    Box(
                        Modifier.fillMaxHeight().clip(CircleShape).iosBounceClick(onClick = onClick).padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = colors.label, style = SafariTypography.subheadline, maxLines = 1) }
                }
                offer.cut?.let { Word("Cut", act(it)) }
                offer.copy?.let { Word("Copy", act(it)) }
                offer.paste?.let { Word("Paste", act(it)) }
                // Selecting everything brings this bar straight back with the new choices
                if (offer.copy == null) offer.selectAll?.let { Word("Select All", it) }
                if (offer.copy != null && link != null) Word("Open Link", act { onOpenLink(link) })
                Box(
                    Modifier.size(36.dp).clip(CircleShape).iosBounceClick(onClick = assistant),
                    contentAlignment = Alignment.Center
                ) { SafariGlyph(SafariIcon.Sparkles, colors.label, size = 17.dp) }
                if (offer.copy != null) Box(
                    Modifier.size(36.dp).clip(CircleShape)
                        .onGloballyPositioned { arrow = Rect(it.positionOnScreen(), it.size.toSize()) }
                        .iosBounceClick { asked = true },
                    contentAlignment = Alignment.Center
                ) {
                    SafariGlyph(SafariIcon.ChevronRight, colors.label, Modifier.rotate(turn.value), size = 15.dp, strokeWidth = 2.4f)
                }
            }
        } else {
            val top = listOfNotNull(
                offer.cut?.let { Choice("Cut", SafariIcon.Scissors, act(it)) },
                offer.copy?.let { Choice("Copy", SafariIcon.Copy, act(it)) },
                offer.paste?.let { Choice("Paste", SafariIcon.PlusSquare, act(it)) }
            )
            val rows = buildList {
                add(Choice("AutoFill", SafariIcon.Key) { autoFill = !autoFill })
                if (autoFill) add(Choice("Passwords", SafariIcon.Lock, act(onPasswords)))
                else {
                    if (link != null) {
                        add(Choice("Open Link", SafariIcon.Compass, act { onOpenLink(link) }))
                        add(Choice("Add to Reading List", SafariIcon.Glasses, act { onAddReadingList(link) }))
                        add(Choice("Share…", SafariIcon.Share, act { onShare(link) }))
                    }
                    add(Choice("Ask Assistant", SafariIcon.Sparkles, assistant))
                }
            }
            // A finger may slide from row to row; the one it leaves from is chosen
            val places = remember { HashMap<String, Rect>() }
            var under by remember { mutableStateOf<String?>(null) }
            val choices by rememberUpdatedState(top + rows)
            fun Modifier.choice(label: String) = onGloballyPositioned { places[label] = it.boundsInParent() }
                .clip(RoundedCornerShape(14.dp))
                .background(if (under == label) colors.label.copy(alpha = 0.1f) else Color.Transparent)
            Column(
                Modifier
                    .width(240.dp)
                    .dropFrom(arrow, { drop.value }, shadow = 0.25f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(fill)
                    .border(0.7.dp, rim, RoundedCornerShape(26.dp))
                    .dropRows({ drop.value }, { false })
                    .animateContentSize(spring(dampingRatio = 1f, stiffness = 500f))
                    .padding(8.dp)
            ) {
                // Rows report where they are within this column
                Column(
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            fun at(y: androidx.compose.ui.geometry.Offset) =
                                choices.firstOrNull { places[it.label]?.contains(y) == true }
                            under = at(down.position)?.label
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) {
                                    at(change.position)?.run?.invoke()
                                    break
                                }
                                under = at(change.position)?.label
                            }
                            under = null
                        }
                    }
                ) {
                    Box {
                        // Cut and Copy side by side, then the rest
                        Column {
                            Spacer(Modifier.height(56.dp))
                            HorizontalDivider(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = colors.separator)
                            rows.forEach { row ->
                                Row(
                                    Modifier.fillMaxWidth().choice(row.label).height(44.dp).padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SafariGlyph(row.icon, colors.label, size = 18.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(row.label, color = colors.label, style = SafariTypography.body, maxLines = 1, modifier = Modifier.weight(1f))
                                    if (row.label == "AutoFill") SafariGlyph(
                                        if (autoFill) SafariIcon.ChevronDown else SafariIcon.ChevronRight,
                                        colors.label, size = 13.dp
                                    )
                                }
                            }
                        }
                        val half = 224.dp / top.size.coerceAtLeast(1)
                        top.forEachIndexed { index, choice ->
                            Column(
                                Modifier.offset(x = half * index).width(half).height(56.dp).choice(choice.label),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                SafariGlyph(choice.icon, colors.label, size = 19.dp)
                                Spacer(Modifier.height(4.dp))
                                Text(choice.label, color = colors.label, style = SafariTypography.caption, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
