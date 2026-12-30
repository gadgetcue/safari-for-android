package com.ios.safari.ui.components

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.foundation.layout.navigationBarsPadding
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

/** What the open tab puts at the start of the address field. */
val LocalAddressLeading = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** The open tabs, where the Compact layout puts them in the landscape toolbar itself. */
class CompactTabs(
    val tabs: List<TabItem>,
    val faviconsByTab: Map<String, Bitmap>,
    val faviconsByHost: Map<String, Bitmap>,
    val onSelect: (String) -> Unit,
    val onClose: (String) -> Unit
)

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
    compact: CompactTabs? = null,
    atBottom: Boolean = false,
    /** The open tab group's name and what tapping it does, or null outside a group. */
    group: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier
) {
    var showTabsMenu by remember { mutableStateOf(false) }
    val phone = LocalConfiguration.current.smallestScreenWidthDp < 600
    val side = landscapeSideInset()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .then(if (atBottom) Modifier.navigationBarsPadding() else Modifier.statusBarsPadding())
            .height(PAD_BAR)
            .padding(start = (if (sidebarShown) 0.dp else side) + 12.dp, end = side + 12.dp, top = 10.dp, bottom = 6.dp)
    ) {
        // As on iPad, bookmarks live in the sidebar in the compact bar, and on a phone held upright
        val bookmarksButton = onSidebar == null
        // As on iPad the group is named beside the sidebar button, where there is room for it
        val named = group.takeIf { !sidebarShown && this@BoxWithConstraints.maxWidth >= 600.dp }
        // A phone upright has no room for Share beside the address; it stays in the page menu
        val shareButton = this@BoxWithConstraints.maxWidth >= 500.dp
        val trailingWidth = if (shareButton) 144.dp else 96.dp
        val leading: @Composable () -> Unit = {
            Row(
                Modifier.align(Alignment.CenterStart),
                horizontalArrangement = Arrangement.spacedBy(if (sidebarShown) 12.dp else 8.dp)
            ) {
                if (!sidebarShown && onSidebar != null) {
                    LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                        PadButton(SafariIcon.VerticalTabs, onClick = onSidebar)
                    }
                }
                if (named != null) LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                    Box(
                        Modifier.height(44.dp).clip(CircleShape).iosBounceClick { named.second() }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            named.first, modifier = Modifier.widthIn(max = 100.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = SafariTheme.colors.label
                        )
                    }
                }
                // The compact bar has no Back until there is somewhere to go back to
                if (compact == null || canGoBack || canGoForward) LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                    Row {
                        PadButton(SafariIcon.Back, canGoBack, onBackLongPress, onBack)
                        // Forward only takes room once there is somewhere to go, as on iPhone
                        if (canGoForward) PadButton(SafariIcon.Forward, true, onForwardLongPress, onForward)
                    }
                }
                // In the compact bar bookmarks are in the sidebar, as on iPad
                if (!sidebarShown && bookmarksButton) {
                    LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.liquidPress()) {
                        PadButton(SafariIcon.Book, onLongClick = onBookmarksLongPress, onClick = onBookmarks)
                    }
                }
            }
        }
        val trailing: @Composable (Modifier) -> Unit = { place ->
            LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = place.liquidPress()) {
                Row {
                    if (shareButton) PadButton(SafariIcon.Share, !tab.isStartPage, onClick = onShare)
                    PadButton(SafariIcon.Plus, onClick = onNewTab)
                    Box {
                        tabsMenu?.let { TabsMenu(showTabsMenu, { showTabsMenu = false }, it) }
                        PadButton(SafariIcon.Tabs, onLongClick = { showTabsMenu = true }, onClick = onTabs)
                    }
                }
            }
        }
        if (compact != null) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                leading()
                CompactTabRow(compact, tab.id, address, Modifier.weight(1f).padding(horizontal = 8.dp))
                trailing(Modifier)
            }
            return@BoxWithConstraints
        }
        // The address sits in the middle of the screen, clear of the wider of the two groups
        val history = if (canGoForward) 88.dp else 44.dp
        // With the sidebar showing, its own button and the bookmarks button leave the bar, as on iPad
        val leftWidth = when {
            sidebarShown -> history
            onSidebar == null || !bookmarksButton -> history + 56.dp
            else -> history + 104.dp
        }
        val leftSide = leftWidth + if (named != null) 136.dp else 0.dp
        val centred = maxWidth - (if (leftSide > trailingWidth) leftSide else trailingWidth) * 2 - 24.dp
        // With both sidebars out there is no room in the middle, so it takes what is between the groups
        val squeezed = centred < 160.dp
        val addressWidth = if (squeezed) (maxWidth - leftSide - trailingWidth - 16.dp).coerceAtLeast(80.dp)
            else centred.coerceAtMost(if (phone) 368.dp else 620.dp)
        leading()
        address(
            if (squeezed) Modifier.align(Alignment.CenterStart).padding(start = leftSide + 8.dp).width(addressWidth)
            else Modifier.align(Alignment.Center).width(addressWidth)
        )
        trailing(Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * The Compact Tab Bar of iPad: one long capsule of tabs, in which the open one is the address field.
 * The others keep to their icon and title, and the row slides when they no longer all fit.
 */
@Composable
private fun CompactTabRow(model: CompactTabs, activeId: String, address: @Composable (Modifier) -> Unit, modifier: Modifier) {
    val colors = SafariTheme.colors
    val tabs = model.tabs
    val at = tabs.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val room = maxWidth
        val others = (tabs.size - 1).coerceAtLeast(1)
        // Measured from the iPad: half the bar with two tabs, about a third with more
        val active = (room / tabs.size.coerceIn(1, 3)).coerceAtLeast(220.dp.coerceAtMost(room))
        val other = ((room - active) / others).coerceAtLeast(112.dp)
        val scroll = rememberScrollState()
        val step = with(LocalDensity.current) { (other + 1.dp).roundToPx() }
        // The open tab is kept in sight, with its neighbour before it
        LaunchedEffect(at, step, tabs.size) { scroll.animateScrollTo(((at - 1) * step).coerceAtLeast(0)) }
        LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.matchParentSize()) {}
        if (!colors.isDark) Box(Modifier.matchParentSize().background(Color(0x14000000), CircleShape))
        Row(Modifier.matchParentSize().clip(CircleShape).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { index, item ->
                key(item.id) {
                    val open = item.id == activeId
                    val width by animateDpAsState(if (open) active else other, spring(dampingRatio = 0.9f, stiffness = 420f), label = "compactTab")
                    // A hairline between two tabs, neither of them the open one
                    if (index > 0) Box(
                        Modifier.width(1.dp).height(18.dp)
                            .background(if (open || tabs[index - 1].id == activeId) Color.Transparent else colors.label.copy(alpha = 0.14f))
                    )
                    if (open) Box(Modifier.width(width).fillMaxHeight()) {
                        CompositionLocalProvider(
                            LocalAddressLeading provides {
                                Box(
                                    Modifier.size(32.dp).clip(CircleShape)
                                        .semantics { contentDescription = "Close Tab" }
                                        .iosBounceClick { model.onClose(item.id) },
                                    contentAlignment = Alignment.Center
                                ) { SafariGlyph(SafariIcon.CloseCircle, colors.label, size = 17.dp) }
                            }
                        ) { address(Modifier.fillMaxWidth().align(Alignment.Center)) }
                    } else Row(
                        Modifier.width(width.coerceAtLeast(0.dp)).fillMaxHeight().clip(CircleShape)
                            .semantics {
                                role = Role.Tab
                                selected = false
                            }
                            .iosBounceClick { model.onSelect(item.id) }
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.isStartPage) SafariGlyph(SafariIcon.Grid3x3, colors.label, size = 14.dp)
                        else SiteMonogramAvatar(
                            title = item.title, url = item.url, size = 16.dp, cornerRadius = 4.dp,
                            favicon = model.faviconsByTab[item.id] ?: model.faviconsByHost[BrowserUtils.extractHost(item.url)]
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (item.isStartPage) "Start Page" else item.title.ifBlank { item.url },
                            modifier = Modifier.weight(1f, fill = false),
                            style = SafariTypography.caption.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
                            color = colors.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                // On light glass a white selection cannot be seen without a grey track under it
                if (!colors.isDark) Box(Modifier.matchParentSize().background(Color(0x14000000), CircleShape))
                Box(Modifier.matchParentSize().liquidTabGestures(lens, select)) {
                    val labels = rememberLensSource()
                    LiquidTabLens(lens, resting = if (colors.isDark) Color(0x42FFFFFF) else Color.White, behind = labels)
                    Row(Modifier.fillMaxSize().lensSource(labels).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        shown.forEachIndexed { index, tab ->
                            val active = tab.id == activeId
                            // A hairline between two tabs, neither of them the open one
                            if (index > 0) Box(
                                Modifier.width(1.dp).height(18.dp)
                                    .background(if (active || shown[index - 1].id == activeId) Color.Transparent else colors.label.copy(alpha = 0.14f))
                            )
                            // The close button stays at the left edge; icon and title sit in the middle, as on iPad
                            Box(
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
                                    .padding(horizontal = 4.dp)
                            ) {
                                if (active) Box(
                                    Modifier.align(Alignment.CenterStart).size(24.dp).clip(CircleShape).clickable { onClose(tab.id) },
                                    contentAlignment = Alignment.Center
                                ) { SafariGlyph(SafariIcon.CloseCircle, colors.label, size = 16.dp) }
                                Row(
                                    Modifier.fillMaxSize().padding(horizontal = if (active) 24.dp else 0.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (tab.isStartPage) SafariGlyph(SafariIcon.Grid3x3, colors.label, size = 14.dp)
                                    else SiteMonogramAvatar(
                                        title = tab.title, url = tab.url, size = 16.dp, cornerRadius = 4.dp,
                                        favicon = faviconsByTab[tab.id] ?: faviconsByHost[BrowserUtils.extractHost(tab.url)]
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (tab.isStartPage) "Start Page" else tab.title.ifBlank { tab.url },
                                        modifier = Modifier.weight(1f, fill = false),
                                        style = SafariTypography.caption.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.sp),
                                        // As on iPad every title is in full ink; the open tab is marked by its pill and weight
                                        color = colors.label,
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
}
