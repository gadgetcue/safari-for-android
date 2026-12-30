package com.ios.safari.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ios.safari.data.TabGroup
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The spring both sidebars slide on, and the page beside them. */
fun <T> sidebarSpring(threshold: T? = null) = spring(dampingRatio = 0.9f, stiffness = 420f, visibilityThreshold = threshold)

/** What Safari's sidebar holds besides the open tabs. */
class SidebarLibrary(
    val tabCount: Int,
    val groups: List<TabGroup>,
    val activeGroupId: String,
    val isPrivate: Boolean,
    val onTabs: () -> Unit,
    val onPrivate: () -> Unit,
    val onGroup: (String) -> Unit,
    val onNewGroup: () -> Unit,
    val onBookmarks: () -> Unit,
    val onReadingList: () -> Unit,
    val onHistory: () -> Unit
)

/** The other places to go, under the open tabs: Private, the tab groups and what is saved. */
@Composable
fun LibrarySections(library: SidebarLibrary) {
    var groupsOpen by rememberSaveable { mutableStateOf(true) }
    var savedOpen by rememberSaveable { mutableStateOf(true) }
    // The open group heads the sidebar with its tabs, so only the others are listed
    val elsewhere = library.isPrivate || library.activeGroupId != DEFAULT_GROUP
    if (elsewhere) LibraryRow(SafariIcon.Tabs, if (library.tabCount == 1) "1 Tab" else "${library.tabCount} Tabs", false, onClick = library.onTabs)
    if (!library.isPrivate) LibraryRow(SafariIcon.PrivateMask, "Private", false, onClick = library.onPrivate)
    Section("Tab Groups", groupsOpen, { groupsOpen = !groupsOpen }) {
        library.groups.filter { it.id != DEFAULT_GROUP && (library.isPrivate || it.id != library.activeGroupId) }.forEach { group ->
            LibraryRow(SafariIcon.TabGroups, group.name, false) { library.onGroup(group.id) }
        }
        LibraryRow(SafariIcon.PlusSquare, "New Tab Group", false, onClick = library.onNewGroup)
    }
    Section("Saved", savedOpen, { savedOpen = !savedOpen }) {
        LibraryRow(SafariIcon.Book, "Bookmarks", false, onClick = library.onBookmarks)
        LibraryRow(SafariIcon.Glasses, "Reading List", false, onClick = library.onReadingList)
        LibraryRow(SafariIcon.History, "History", false, onClick = library.onHistory)
    }
}

private const val DEFAULT_GROUP = com.ios.safari.data.TabItem.DEFAULT_GROUP_ID

/** A heading that folds its rows away: they fade where they are while what is below slides up. */
@Composable
internal fun Section(title: String, open: Boolean, onToggle: () -> Unit, rows: @Composable () -> Unit) {
    val colors = SafariTheme.colors
    val turn by animateFloatAsState(if (open) 90f else 0f, sidebarSpring(), label = "sectionChevron")
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).height(34.dp).iosBounceClick(scalePressed = 1f, onClick = onToggle).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = SafariTypography.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryLabel)
        SafariGlyph(SafariIcon.ChevronRight, colors.secondaryLabel, Modifier.rotate(turn), size = 12.dp)
    }
    AnimatedVisibility(
        open,
        enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 320f), expandFrom = Alignment.Top) + fadeIn(spring(stiffness = 300f)),
        exit = shrinkVertically(spring(dampingRatio = 1f, stiffness = 320f), shrinkTowards = Alignment.Top) + fadeOut(spring(stiffness = 500f))
    ) {
        Column { rows() }
    }
}

@Composable
private fun LibraryRow(icon: SafariIcon, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(CircleShape)
            .background(if (selected) colors.label.copy(alpha = 0.1f) else Color.Transparent)
            .semantics { contentDescription = label }
            .iosBounceClick(scalePressed = 1f, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SafariGlyph(icon, colors.accent, size = 18.dp)
        Text(label, style = SafariTypography.subheadline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
