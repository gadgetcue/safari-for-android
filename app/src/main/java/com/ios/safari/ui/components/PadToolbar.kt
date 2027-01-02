package com.ios.safari.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import com.ios.safari.util.BrowserUtils
import kotlin.math.max
import com.ios.safari.data.TabItem
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The height of the landscape toolbar, and of the row of tabs a tablet shows under it. */
val PAD_BAR = 60.dp
val PAD_TABS = 44.dp

/** A round button of the landscape toolbar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PadButton(icon: SafariIcon, enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.size(width = 44.dp, height = 44.dp).clip(CircleShape).combinedClickable(
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick?.let { held -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); held() } }
        ),
        contentAlignment = Alignment.Center
    ) {
        SafariGlyph(icon, if (enabled) colors.toolbarIcon else colors.toolbarIconDisabled, size = 20.dp)
    }
}

/**
 * Landscape, as Safari on iPhone: one bar on top with back (and forward) and bookmarks, the
 * address in the middle of the screen, then share, new tab and tabs.
 */
@Composable
fun PadToolbar(
    tab: TabItem,
    canGoBack: Boolean,
    canGoForward: Boolean,
    address: @Composable (Modifier) -> Unit,
    onBack: () -> Unit,
    onBackLongPress: () -> Unit,
    onForward: () -> Unit,
    onForwardLongPress: () -> Unit,
    onBookmarks: () -> Unit,
    onBookmarksLongPress: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onTabs: () -> Unit,
    tabsMenu: TabsMenuModel?,
    sidebarShown: Boolean = false,
    onSidebar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showTabsMenu by remember { mutableStateOf(false) }
    val phone = LocalConfiguration.current.smallestScreenWidthDp < 600
    val side = landscapeSideInset()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(PAD_BAR)
            .padding(start = (if (sidebarShown) 0.dp else side) + 12.dp, end = side + 12.dp, top = 10.dp, bottom = 6.dp)
    ) {
        // The address sits in the middle of the screen, clear of the wider of the two groups
        val history = if (canGoForward) 88.dp else 44.dp
        // With the sidebar showing, its own button and the bookmarks button leave the bar, as on iPad
        val leftWidth = when {
            sidebarShown -> history
            onSidebar == null -> history + 56.dp
            else -> history + 104.dp
        }
        val centred = maxWidth - (if (leftWidth > 144.dp) leftWidth else 144.dp) * 2 - 24.dp
        // With both sidebars out there is no room in the middle, so it takes what is between the groups
        val squeezed = centred < 160.dp
        val addressWidth = if (squeezed) (maxWidth - leftWidth - 144.dp - 16.dp).coerceAtLeast(80.dp)
            else centred.coerceAtMost(if (phone) 368.dp else 620.dp)
        Row(
            Modifier.align(Alignment.CenterStart),
            horizontalArrangement = Arrangement.spacedBy(if (sidebarShown) 12.dp else 8.dp)
        ) {
            if (!sidebarShown && onSidebar != null) {
                LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                    PadButton(SafariIcon.VerticalTabs, onClick = onSidebar)
                }
            }
            LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                Row {
                    PadButton(SafariIcon.Back, canGoBack, onBackLongPress, onBack)
                    // Forward only takes room once there is somewhere to go, as on iPhone
                    if (canGoForward) PadButton(SafariIcon.Forward, true, onForwardLongPress, onForward)
                }
            }
            if (!sidebarShown) {
                LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                    PadButton(SafariIcon.Book, onLongClick = onBookmarksLongPress, onClick = onBookmarks)
                }
            }
        }
        address(
            if (squeezed) Modifier.align(Alignment.CenterStart).padding(start = leftWidth + 8.dp).width(addressWidth)
            else Modifier.align(Alignment.Center).width(addressWidth)
        )
        LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.align(Alignment.CenterEnd).liquidPress()) {
            Row {
                PadButton(SafariIcon.Share, !tab.isStartPage, onClick = onShare)
                PadButton(SafariIcon.Plus, onClick = onNewTab)
                Box {
                    tabsMenu?.let { TabsMenu(showTabsMenu, { showTabsMenu = false }, it) }
                    PadButton(SafariIcon.Tabs, onLongClick = { showTabsMenu = true }, onClick = onTabs)
                }
            }
        }
    }
}

/** How far both sides stay clear of a camera cut-out or navigation buttons: the same on each, so the bars stay centred. */
@Composable
fun landscapeSideInset(): Dp {
    val insets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return with(density) { max(insets.getLeft(density, direction), insets.getRight(density, direction)).toDp() }
}

/** The row of open tabs under the landscape toolbar. */
@Composable
fun PadTabStrip(
    tabs: List<TabItem>,
    activeId: String,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    faviconsByTab: Map<String, Bitmap>,
    faviconsByHost: Map<String, Bitmap>,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    Box(modifier.fillMaxWidth().height(PAD_TABS).padding(start = landscapeSideInset() + 2.dp, end = landscapeSideInset() + 2.dp, top = 2.dp, bottom = 6.dp)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Every tab gets an equal share; only as many as can still be read, around the open one
            val room = (maxWidth / 112.dp).toInt().coerceIn(3, 8)
            val at = tabs.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
            val start = (at - room / 2).coerceIn(0, (tabs.size - room).coerceAtLeast(0))
            val shown = tabs.drop(start).take(room)
            val lens = rememberLiquidTabs(shown.size, at - start)
            val select: (Int) -> Unit = { index -> shown.getOrNull(index)?.let { onSelect(it.id) } }
            Box(Modifier.fillMaxSize().liquidBar(lens)) {
                LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.matchParentSize()) {}
                Box(Modifier.matchParentSize().liquidTabGestures(lens, select)) {
                    val labels = rememberLensSource()
                    LiquidTabLens(lens, resting = if (colors.isDark) Color(0x42FFFFFF) else Color(0xCCFFFFFF), behind = labels)
                    Row(Modifier.fillMaxSize().lensSource(labels).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        shown.forEachIndexed { index, tab ->
                            val active = tab.id == activeId
                            // A hairline between two tabs, neither of them the open one
                            if (index > 0) Box(
                                Modifier.width(1.dp).height(18.dp)
                                    .background(if (active || shown[index - 1].id == activeId) Color.Transparent else colors.label.copy(alpha = 0.14f))
                            )
                            Row(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics {
                                        role = Role.Tab
                                        selected = active
                                        onClick { onSelect(tab.id); true }
                                    }
                                    // What the lens is over is magnified by it
                                    .graphicsLayer {
                                        val swell = if (index == lens.motion.over) 1f + TAB_MAGNIFY * lens.frame.lift else 1f
                                        scaleX = swell
                                        scaleY = swell
                                    }
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(24.dp).clip(CircleShape).then(if (active) Modifier.clickable { onClose(tab.id) } else Modifier),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        active -> SafariGlyph(SafariIcon.CloseCircle, colors.label, size = 16.dp)
                                        tab.isStartPage -> SafariGlyph(SafariIcon.Grid3x3, colors.label, size = 14.dp)
                                        else -> SiteMonogramAvatar(
                                            title = tab.title, url = tab.url, size = 16.dp, cornerRadius = 4.dp,
                                            favicon = faviconsByTab[tab.id] ?: faviconsByHost[BrowserUtils.extractHost(tab.url)]
                                        )
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (tab.isStartPage) "Start Page" else tab.title.ifBlank { tab.url },
                                    modifier = Modifier.weight(1f, fill = false),
                                    style = SafariTypography.caption.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.sp),
                                    color = if (active) colors.label else colors.secondaryLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
