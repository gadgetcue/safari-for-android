package com.ios.safari.ui.components

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import com.ios.safari.ui.components.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import com.ios.safari.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** What the tabs menu needs to know, and what it can ask for. */
class TabsMenuModel(
    val groups: List<TabGroup>,
    val activeGroupId: String,
    val isPrivate: Boolean,
    val tabCount: Int,
    val defaultTabCount: Int,
    val onSelectGroup: (String) -> Unit,
    val onPrivate: () -> Unit,
    val onCloseAll: () -> Unit,
    val onCloseThis: () -> Unit,
    val onMoveToGroup: (String) -> Unit,
    val onNewGroup: (String) -> Unit,
    val onNewPrivateTab: () -> Unit,
    val onNewTab: () -> Unit
)

@Composable
private fun MenuRow(label: String, icon: SafariIcon, color: Color = SafariTheme.colors.label, checked: Boolean = false, trailing: SafariIcon? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(20.dp)) { if (checked) SafariGlyph(SafariIcon.Check, color, size = 14.dp, strokeWidth = 2.4f) }
                SafariGlyph(icon, color, size = 18.dp)
                Spacer(Modifier.width(12.dp))
                Text(label, color = color, style = SafariTypography.body, maxLines = 1, modifier = Modifier.weight(1f))
                if (trailing != null) SafariGlyph(trailing, color, size = 13.dp)
            }
        },
        onClick = onClick
    )
}

/**
 * The menu under a long press on the address bar: the assistant, what can be done with the
 * address, then "Switch Tab Groups" and "Move to Tab Group", which unfold in place.
 */
@Composable
fun AddressMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    model: TabsMenuModel?,
    pageActions: List<Pair<String, () -> Unit>>,
    onVoiceSearch: () -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    var open by remember(expanded) { mutableStateOf("") }
    var naming by remember { mutableStateOf(false) }
    fun act(action: () -> Unit) = { onDismiss(); action() }

    IosDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
            val custom = model?.groups?.filter { it.id != TabItem.DEFAULT_GROUP_ID }.orEmpty()
            val onDefault = model != null && !model.isPrivate && model.activeGroupId == TabItem.DEFAULT_GROUP_ID
            val plain = if ((model?.defaultTabCount ?: 0) <= 1) "Start Page" else "${model?.defaultTabCount} Tabs"
            if (model != null && open == "switch") {
                MenuRow("Switch Tab Groups", SafariIcon.TabGroups, trailing = SafariIcon.ChevronDown) { open = "" }
                HorizontalDivider(color = colors.separator)
                MenuRow(plain, SafariIcon.Mobile, checked = onDefault) { act { model.onSelectGroup(TabItem.DEFAULT_GROUP_ID) }() }
                MenuRow("Private", SafariIcon.PrivateMask, checked = model.isPrivate) { act { if (!model.isPrivate) model.onPrivate() }() }
                if (custom.isNotEmpty()) HorizontalDivider(color = colors.separator)
                custom.forEach { group ->
                    MenuRow(group.name, SafariIcon.TabGroups, checked = group.id == model.activeGroupId && !model.isPrivate) {
                        act { model.onSelectGroup(group.id) }()
                    }
                }
            } else if (model != null && open == "move") {
                MenuRow("Move to Tab Group", SafariIcon.ExternalLink, trailing = SafariIcon.ChevronDown) { open = "" }
                HorizontalDivider(color = colors.separator)
                MenuRow("New Tab Group", SafariIcon.Plus) { onDismiss(); naming = true }
                HorizontalDivider(color = colors.separator)
                MenuRow(plain, SafariIcon.Mobile, checked = onDefault) { act { model.onMoveToGroup(TabItem.DEFAULT_GROUP_ID) }() }
                if (custom.isNotEmpty()) HorizontalDivider(color = colors.separator)
                custom.forEach { group ->
                    MenuRow(group.name, SafariIcon.TabGroups, checked = group.id == model.activeGroupId && !model.isPrivate) {
                        act { model.onMoveToGroup(group.id) }()
                    }
                }
            } else {
                // Siri's place is taken by whichever assistant the phone uses
                MenuRow("Ask Assistant", SafariIcon.Sparkles) {
                    onDismiss()
                    runCatching { context.startActivity(Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                HorizontalDivider(color = colors.separator)
                pageActions.forEach { (label, action) ->
                    MenuRow(label, if (label == "Share") SafariIcon.Share else SafariIcon.Copy) { act(action)() }
                }
                MenuRow("Voice Search", SafariIcon.Mic) { act(onVoiceSearch)() }
                if (model != null) {
                    HorizontalDivider(color = colors.separator)
                    MenuRow("Switch Tab Groups", SafariIcon.TabGroups, trailing = SafariIcon.ChevronRight) { open = "switch" }
                    if (!model.isPrivate) {
                        MenuRow("Move to Tab Group", SafariIcon.ExternalLink, trailing = SafariIcon.ChevronRight) { open = "move" }
                    }
                    HorizontalDivider(color = colors.separator)
                    if (model.tabCount > 1) MenuRow("Close All ${model.tabCount} Tabs", SafariIcon.Close, colors.destructive) { act(model.onCloseAll)() }
                    MenuRow("Close Tab", SafariIcon.Close, colors.destructive) { act(model.onCloseThis)() }
                }
            }
        }
    }

    if (naming && model != null) NewTabGroupDialog(onSave = model.onNewGroup, onDismiss = { naming = false })
}

@Composable
private fun NewTabGroupDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = SafariTheme.colors
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.groupedBackground,
        title = { Text("New Tab Group", color = colors.label) },
        text = {
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = SafariTypography.body.copy(color = colors.label),
                cursorBrush = SolidColor(colors.accent),
                decorationBox = { inner ->
                    if (name.isEmpty()) Text("Name", color = colors.tertiaryLabel)
                    inner()
                }
            )
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onSave(name) }) { Text("Save", color = colors.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = colors.accent) } }
    )
}

/**
 * The menu under a long press on the tabs button, in Safari's order: the Tab Groups, Private and
 * the plain tabs, then closing, moving and opening. "Move to Tab Group" unfolds in place.
 */
@Composable
fun TabsMenu(expanded: Boolean, onDismiss: () -> Unit, model: TabsMenuModel) {
    val colors = SafariTheme.colors
    var moving by remember(expanded) { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }

    fun act(action: () -> Unit) = { onDismiss(); action() }
    val custom = model.groups.filter { it.id != TabItem.DEFAULT_GROUP_ID }
    val onDefault = !model.isPrivate && model.activeGroupId == TabItem.DEFAULT_GROUP_ID
    val tabsLabel = "${model.defaultTabCount} ${if (model.defaultTabCount == 1) "Tab" else "Tabs"}"

    IosDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
            if (moving) {
                MenuRow("Move to Tab Group", SafariIcon.ExternalLink, trailing = SafariIcon.ChevronDown) { moving = false }
                HorizontalDivider(color = colors.separator)
                custom.forEach { group ->
                    MenuRow(group.name, SafariIcon.TabGroups, checked = group.id == model.activeGroupId && !model.isPrivate) {
                        act { model.onMoveToGroup(group.id) }()
                    }
                }
                HorizontalDivider(color = colors.separator)
                MenuRow(tabsLabel, SafariIcon.Mobile, checked = onDefault) { act { model.onMoveToGroup(TabItem.DEFAULT_GROUP_ID) }() }
                HorizontalDivider(color = colors.separator)
                MenuRow("New Tab Group", SafariIcon.Plus) { onDismiss(); naming = true }
            } else {
                custom.forEach { group ->
                    MenuRow(group.name, SafariIcon.TabGroups, checked = group.id == model.activeGroupId && !model.isPrivate) {
                        act { model.onSelectGroup(group.id) }()
                    }
                }
                if (custom.isNotEmpty()) HorizontalDivider(color = colors.separator)
                MenuRow("Private", SafariIcon.PrivateMask, checked = model.isPrivate) { act { if (!model.isPrivate) model.onPrivate() }() }
                MenuRow(tabsLabel, SafariIcon.Mobile, checked = onDefault) { act { model.onSelectGroup(TabItem.DEFAULT_GROUP_ID) }() }
                HorizontalDivider(color = colors.separator)
                MenuRow(if (model.tabCount == 1) "Close All Tabs" else "Close All ${model.tabCount} Tabs", SafariIcon.Close, colors.destructive) { act(model.onCloseAll)() }
                MenuRow("Close This Tab", SafariIcon.Close, colors.destructive) { act(model.onCloseThis)() }
                if (!model.isPrivate) {
                    MenuRow("Move to Tab Group", SafariIcon.ExternalLink, trailing = SafariIcon.ChevronRight) { moving = true }
                }
                MenuRow("New Private Tab", SafariIcon.PrivateMask) { act(model.onNewPrivateTab)() }
                MenuRow("New Tab", SafariIcon.Plus) { act(model.onNewTab)() }
            }
        }
    }

    if (naming) NewTabGroupDialog(onSave = model.onNewGroup, onDismiss = { naming = false })
}
