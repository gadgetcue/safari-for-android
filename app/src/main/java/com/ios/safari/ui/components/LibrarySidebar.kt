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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ios.safari.data.TabGroup
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The spring both sidebars slide on, and the page beside them. */
fun <T> sidebarSpring(threshold: T? = null) = spring(dampingRatio = 0.9f, stiffness = 420f, visibilityThreshold = threshold)

/**
 * The library sidebar of Safari on iPad: the open tabs, Private, the tab groups and what is saved,
 * in sections that fold. [width] is what it shows of itself as it slides in from the left; [full] is its
 * width when open, inset included.
 */
@Composable
fun LibrarySidebar(
    width: Dp,
    full: Dp,
    inset: Dp,
    tabCount: Int,
    groups: List<TabGroup>,
    activeGroupId: String,
    isPrivate: Boolean,
    onTabs: () -> Unit,
    onPrivate: () -> Unit,
    onGroup: (String) -> Unit,
    onNewGroup: () -> Unit,
    onBookmarks: () -> Unit,
    onReadingList: () -> Unit,
    onHistory: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (width < 1.dp) return
    val colors = SafariTheme.colors
    var groupsOpen by rememberSaveable { mutableStateOf(true) }
    var savedOpen by rememberSaveable { mutableStateOf(true) }
    val ground = if (colors.isDark) Color(0xFF161618) else Color(0xFFF4F4F6)

    Box(modifier.width(width).fillMaxHeight().clipToBounds()) {
        Column(
            Modifier.offset(x = width - full).width(full).fillMaxHeight().background(ground)
                .statusBarsPadding().navigationBarsPadding()
                .padding(start = inset + 8.dp, end = 8.dp, top = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                SidebarButton(SafariIcon.PlusSquare, "New Tab Group", onClick = onNewGroup)
                SidebarButton(SafariIcon.Sidebar, "Close Sidebar", onClick = onClose)
            }
            val private = groups.filter { it.id != DEFAULT_GROUP }
            val scroll = rememberScrollState()
            WithFadedTop(Modifier.weight(1f).padding(top = 8.dp), ground, { scroll.value }) {
                Column(Modifier.fillMaxSize().iosBounce().verticalScroll(scroll, overscrollEffect = null).padding(bottom = 16.dp)) {
                    LibraryRow(SafariIcon.Tabs, if (tabCount == 1) "1 Tab" else "$tabCount Tabs", !isPrivate && activeGroupId == DEFAULT_GROUP, onClick = onTabs)
                    LibraryRow(SafariIcon.PrivateMask, "Private", isPrivate, onClick = onPrivate)
                    Section("Tab Groups", groupsOpen, { groupsOpen = !groupsOpen }) {
                        private.forEach { group ->
                            LibraryRow(SafariIcon.TabGroups, group.name, !isPrivate && group.id == activeGroupId) { onGroup(group.id) }
                        }
                    }
                    Section("Saved", savedOpen, { savedOpen = !savedOpen }) {
                        LibraryRow(SafariIcon.Book, "Bookmarks", false, onClick = onBookmarks)
                        LibraryRow(SafariIcon.Glasses, "Reading List", false, onClick = onReadingList)
                        LibraryRow(SafariIcon.History, "History", false, onClick = onHistory)
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.CenterEnd).width(1.dp).fillMaxHeight().background(colors.label.copy(alpha = 0.12f)))
    }
}

private const val DEFAULT_GROUP = com.ios.safari.data.TabItem.DEFAULT_GROUP_ID

/** Rows scrolled under the buttons fade out instead of being cut off. */
@Composable
private fun WithFadedTop(modifier: Modifier, ground: Color, scrolled: () -> Int, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clipToBounds()) {
        content()
        Box(
            Modifier.fillMaxWidth().height(18.dp)
                .graphicsLayerAlpha { (scrolled() / 40f).coerceIn(0f, 1f) }
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f))))
        )
    }
}

private fun Modifier.graphicsLayerAlpha(alpha: () -> Float) =
    this.then(Modifier.graphicsLayer { this.alpha = alpha() })

/** A heading that folds its rows away: they fade where they are while what is below slides up. */
@Composable
private fun Section(title: String, open: Boolean, onToggle: () -> Unit, rows: @Composable () -> Unit) {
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
