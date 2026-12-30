package com.ios.safari.ui.screens

import androidx.compose.foundation.layout.ColumnScope
import com.ios.safari.data.DownloadItem
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.graphicsLayer
import com.ios.safari.ui.components.FavoriteTile
import com.ios.safari.ui.components.liquidPress
import com.ios.safari.ui.components.LiquidTabLens
import com.ios.safari.ui.components.lensSource
import androidx.compose.animation.core.tween
import com.ios.safari.ui.components.TAB_MAGNIFY
import com.ios.safari.ui.components.liquidBar
import com.ios.safari.ui.components.liquidTabGestures
import com.ios.safari.ui.components.rememberLiquidTabs
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.ios.safari.ui.components.glide
import com.ios.safari.ui.components.glideHeight
import androidx.compose.foundation.layout.requiredWidth
import com.ios.safari.ui.components.iosBounce
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ios.safari.ui.components.IosDropdownMenu
import com.ios.safari.ui.components.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.ClosedTabItem
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.ReadingListItem
import com.ios.safari.data.StartPageConfig
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.LiquidGlassCircleButton
import com.ios.safari.ui.components.LiquidGlassSurface
import com.ios.safari.ui.components.SafariWallpaperBackground
import com.ios.safari.ui.components.SiteMonogramAvatar
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils
import kotlin.math.roundToInt

/**
 * Pixel-faithful iOS 27.3 Safari Unified Home Hub matching reference screenshots:
 *  - photo-8.png: Start Page (Grid icon active) — Favorites + Recently Viewed Tab Group cards + Edit pill
 *  - photo-7.png: Bookmarks (Book icon active) — Topics fanned stacks + Recently Saved preview cards + Folders + Bookmarks
 *  - photo-6.png: Reading List (Glasses icon active) — Topics fanned stacks + Recently Saved rich cards
 *  - photo-5.png: History (Clock icon active) — Collapsible This Afternoon / This Morning / Earlier cards
 *
 * All 4 screens share the exact TOP full-width Liquid Glass 4-icon segmented pill!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SafariHomeHub(
    selectedSegment: Int, // 0=Grid, 1=Bookmarks, 2=Reading List, 3=History
    onSelectSegment: (Int) -> Unit,
    config: StartPageConfig,
    isPrivate: Boolean,
    groupName: String,
    tabGroups: List<TabGroup>,
    allTabs: List<TabItem>,
    bookmarks: List<BookmarkItem>,
    folders: List<BookmarkFolder>,
    readingList: List<ReadingListItem>,
    history: List<HistoryItem>,
    closedTabs: List<ClosedTabItem>,
    trackersBlocked: Int,
    faviconsByHost: Map<String, Bitmap>,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    statusBarTopPadding: Dp = 0.dp,
    showTopSegmentPill: Boolean = true,
    onOpenUrl: (String) -> Unit,
    onAddFavorite: () -> Unit,
    onEditFavorite: (BookmarkItem) -> Unit,
    onMoveFavorite: (String, Int) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onToggleReadingRead: (String) -> Unit,
    onDeleteReadingItem: (String) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onOpenClearHistory: () -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onSelectTabGroup: (String) -> Unit,
    onRestoreClosedTab: (ClosedTabItem) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenTabGroups: () -> Unit,
    modifier: Modifier = Modifier,
    /** How much wider the page will still get once the sidebar has finished moving. */
    sidebarToGo: Dp = 0.dp,
    onOpenTab: (String) -> Unit = {},
    onOpenInGroup: (List<String>, String) -> Unit = { _, _ -> },
    onHideTopic: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onDeleteFolder: (String) -> Unit = {},
    downloads: List<DownloadItem> = emptyList(),
    onOpenDownloads: () -> Unit = {},
    onHideDownloads: () -> Unit = {}
) {
    val colors = SafariTheme.colors
    val highContrastWallpaper = !isPrivate && com.ios.safari.ui.components.isDarkWallpaper(config.wallpaperId)
    val primaryText = if (highContrastWallpaper) Color.White else colors.label
    val contentTopPad = statusBarTopPadding + topContentPadding + 64.dp
    // The Recently Viewed card that has been opened
    var topic by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val topics = androidx.compose.runtime.remember(history, config.hiddenTopics) {
        com.ios.safari.util.RecentTopics.from(history, config.hiddenTopics)
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (selectedSegment == 0) {
            if (config.wallpaperId == "none" && !isPrivate) {
                Box(Modifier.fillMaxSize().background(colors.groupedBackground))
            } else {
                SafariWallpaperBackground(wallpaperId = config.wallpaperId, isPrivate = isPrivate)
            }
        } else {
            Box(Modifier.fillMaxSize().background(colors.groupedBackground))
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Animated content switching between the 4 screens
            AnimatedContent(
                targetState = selectedSegment,
                transitionSpec = {
                    // The page changes in place once the lens has settled, as on the iPhone
                    fadeIn(tween(170, delayMillis = 60)) togetherWith fadeOut(tween(150))
                },
                label = "homeHubSegment",
                modifier = Modifier.fillMaxSize()
            ) { seg ->
                when (seg) {
                    0 -> AnimatedContent(
                        targetState = topic.takeIf { id -> !isPrivate && topics.any { it.group.id == id } },
                        transitionSpec = {
                            val dir = if (targetState != null) 1 else -1
                            (slideInHorizontally(SafariMotion.iosSpring(0.9f, 380f)) { it * dir / if (dir > 0) 1 else 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally(SafariMotion.iosSpring(0.9f, 380f)) { -it * dir / if (dir > 0) 3 else 1 } + fadeOut())
                        },
                        label = "topic"
                    ) { open ->
                        val shown = topics.firstOrNull { it.group.id == open }
                        if (shown == null) {
                                                StartPageGridContent(
                        config = config,
                        isPrivate = isPrivate,
                        groupName = groupName,
                        tabGroups = tabGroups,
                        allTabs = allTabs,
                        // A tab group's own favorites follow the shared ones while it is open
                        favorites = com.ios.safari.data.startFavorites(bookmarks, com.ios.safari.ui.components.LocalFavoritesFolder.current) + bookmarks.filter { mark ->
                            !mark.isFavorite && tabGroups.any { it.name == groupName && mark.folderId == BookmarkItem.GROUP_PREFIX + it.id }
                        },
                        history = history,
                        topics = topics,
                        closedTabs = closedTabs,
                        trackersBlocked = trackersBlocked,
                        faviconsByHost = faviconsByHost,
                        topPad = contentTopPad,
                        bottomPad = bottomContentPadding,
                        primaryText = primaryText,
                        onOpenUrl = onOpenUrl,
                        onAddFavorite = onAddFavorite,
                        onEditFavorite = onEditFavorite,
                        onMoveFavorite = onMoveFavorite,
                        onDeleteFavorite = onDeleteBookmark,
                        onOpenInNewTab = onOpenInNewTab,
                        onShowAllBookmarks = { onSelectSegment(1) },
                        onOpenPrivacyReport = onOpenPrivacyReport,
                        onSelectTabGroup = { topic = it },
                        onHideTopic = onHideTopic,
                        onOpenInGroup = onOpenInGroup,
                        readingList = readingList,
                        onRestoreClosedTab = onRestoreClosedTab,
                        onOpenCustomize = onOpenCustomize,
                        onOpenTabGroups = onOpenTabGroups,
                        onOpenSettings = onOpenSettings,
                        sidebarToGo = sidebarToGo,
                        downloads = downloads,
                        onOpenDownloads = onOpenDownloads,
                        onHideDownloads = onHideDownloads
                    )
                        } else {
                            androidx.activity.compose.BackHandler { topic = null }
                            val group = shown.group
                            val pages = shown.pages
                            TopicPage(
                                group = group,
                                tabs = pages,
                                otherGroups = tabGroups,
                                faviconsByHost = faviconsByHost,
                                topPad = contentTopPad,
                                bottomPad = bottomContentPadding,
                                primaryText = primaryText,
                                onBack = { topic = null },
                                onOpenTab = { id -> topic = null; pages.firstOrNull { it.id == id }?.let { onOpenUrl(it.url) } },
                                onOpenAll = { topic = null; pages.forEach { onOpenInNewTab(it.url) } },
                                onOpenInGroup = { target -> topic = null; onOpenInGroup(pages.map { it.url }, target) },
                                onHide = { topic = null; onHideTopic(group.id) }
                            )
                        }
                    }
                    1 -> BookmarksReferenceContent(
                        bookmarks = bookmarks,
                        folders = folders,
                        faviconsByHost = faviconsByHost,
                        topPad = contentTopPad,
                        bottomPad = bottomContentPadding,
                        onOpenUrl = onOpenUrl,
                        onAddBookmark = onAddFavorite,
                        onDeleteBookmark = onDeleteBookmark,
                        onDeleteFolder = onDeleteFolder
                    )
                    2 -> ReadingListReferenceContent(
                        readingList = readingList,
                        bookmarks = bookmarks,
                        faviconsByHost = faviconsByHost,
                        topPad = contentTopPad,
                        bottomPad = bottomContentPadding,
                        onOpenUrl = onOpenUrl,
                        onToggleRead = onToggleReadingRead,
                        onDelete = onDeleteReadingItem
                    )
                    else -> HistoryReferenceContent(
                        history = history,
                        faviconsByHost = faviconsByHost,
                        topPad = contentTopPad,
                        bottomPad = bottomContentPadding,
                        onOpenUrl = onOpenUrl,
                        onDeleteItem = onDeleteHistoryItem,
                        onClearHistory = onOpenClearHistory
                    )
                }
            }
        }

        if (selectedSegment != 0) {
            val strip = statusBarTopPadding + topContentPadding
            Box(
                Modifier.fillMaxWidth().height(strip + 24.dp).background(
                    Brush.verticalGradient(
                        0f to colors.groupedBackground,
                        (strip / (strip + 24.dp)) to colors.groupedBackground,
                        1f to colors.groupedBackground.copy(alpha = 0f)
                    )
                )
            )
        }

        // Exact TOP full-width Liquid Glass 4-icon segmented pill (photo-5, photo-6, photo-7, photo-8)
        if (showTopSegmentPill) {
            TopHomeSegmentPill(
                selectedIndex = selectedSegment,
                onSelect = onSelectSegment,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 16.dp, end = 16.dp, top = statusBarTopPadding + topContentPadding + 8.dp)
            )
        }
    }
}

/**
 * Exact photo-5/6/7/8 top 4-icon Liquid Glass capsule with sliding inner pill indicator.
 */
@Composable
fun TopHomeSegmentPill(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    firstIcon: SafariIcon = SafariIcon.Grid3x3,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val icons = listOf(firstIcon, SafariIcon.Book, SafariIcon.Glasses, SafariIcon.Clock)
    val tabs = rememberLiquidTabs(icons.size, selectedIndex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .liquidBar(tabs)
    ) {
        LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.matchParentSize()) {}
        Box(Modifier.matchParentSize().liquidTabGestures(tabs, onSelect)) {
            val labels = com.ios.safari.ui.components.rememberLensSource()
            LiquidTabLens(tabs, resting = if (colors.isDark) Color(0x42FFFFFF) else Color(0xCCFFFFFF), behind = labels)
            Row(modifier = Modifier.fillMaxSize().lensSource(labels).padding(3.dp)) {
                icons.forEachIndexed { idx, icon ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .semantics {
                                role = Role.Tab
                                selected = idx == selectedIndex
                                onClick { onSelect(idx); true }
                            }
                            // What the lens is over is magnified by it
                            .graphicsLayer {
                                val swell = if (idx == tabs.motion.over) 1f + TAB_MAGNIFY * tabs.frame.lift else 1f
                                scaleX = swell
                                scaleY = swell
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(
                            icon = icon,
                            tint = if (idx == selectedIndex) colors.label else colors.secondaryLabel,
                            size = 20.dp,
                            strokeWidth = if (idx == selectedIndex) 2.1f else 1.75f
                        )
                    }
                }
            }
        }
    }
}

/**
 * photo-8.png — Favorites Grid + Recently Viewed Tab Group Cards + Edit Pill
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StartPageGridContent(
    config: StartPageConfig,
    isPrivate: Boolean,
    groupName: String,
    tabGroups: List<TabGroup>,
    allTabs: List<TabItem>,
    favorites: List<BookmarkItem>,
    history: List<HistoryItem>,
    topics: List<com.ios.safari.util.RecentTopics.Topic>,
    closedTabs: List<ClosedTabItem>,
    trackersBlocked: Int,
    faviconsByHost: Map<String, Bitmap>,
    topPad: Dp,
    bottomPad: Dp,
    primaryText: Color,
    onOpenUrl: (String) -> Unit,
    onAddFavorite: () -> Unit,
    onEditFavorite: (BookmarkItem) -> Unit,
    onMoveFavorite: (String, Int) -> Unit,
    onDeleteFavorite: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onShowAllBookmarks: () -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onSelectTabGroup: (String) -> Unit,
    onHideTopic: (String) -> Unit,
    onOpenInGroup: (List<String>, String) -> Unit,
    onRestoreClosedTab: (ClosedTabItem) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenTabGroups: () -> Unit,
    readingList: List<ReadingListItem>,
    onOpenSettings: () -> Unit,
    sidebarToGo: Dp,
    downloads: List<DownloadItem>,
    onOpenDownloads: () -> Unit,
    onHideDownloads: () -> Unit
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var favoritesOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // Eight to a row on its side, four upright, as on iPhone
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // On its side the row holds what fits, so it takes more or fewer as a sidebar closes or opens
    val density = androidx.compose.ui.platform.LocalDensity.current
    val glides = remember { com.ios.safari.ui.components.GlideStore() }
    val tile = if (wide) 52.dp else 62.dp
    val sides = if (wide) com.ios.safari.ui.components.landscapeSideInset() + 24.dp else 16.dp

    BoxWithConstraints(Modifier.fillMaxSize()) {
    // The row holds what fits once the sidebar has arrived, so the tiles set off once, straight there
    val columns = if (!wide) 4 else ((maxWidth + sidebarToGo - sides * 2) / 84.dp).toInt().coerceIn(4, 12)
    // A name is cut to the width its cell will have, not the one it has on the way there
    val nameWidth = (maxWidth + sidebarToGo - sides * 2 - 12.dp * (columns - 1)) / columns

    LazyColumn(
        modifier = Modifier.fillMaxSize().iosBounce(),
        overscrollEffect = null,
        contentPadding = PaddingValues(start = sides, end = sides, top = topPad + 8.dp, bottom = bottomPad + 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (isPrivate) {
            item {
                LiquidGlassSurface(shape = RoundedCornerShape(22.dp), elevation = 8.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SafariGlyph(SafariIcon.PrivateMask, Color.White, size = 28.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Private Browsing", style = SafariTypography.headline, color = Color.White)
                            Text(
                                "Pages you view won’t appear in history. Trackers are automatically blocked.",
                                style = SafariTypography.caption,
                                color = Color(0xBFEBEBF5)
                            )
                        }
                    }
                }
            }
        }

        val sections = HashMap<String, androidx.compose.foundation.lazy.LazyListScope.() -> Unit>()

        sections["favorites"] = {
        if (config.showFavorites) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (groupName == "Tabs") "Favorites" else groupName,
                            style = SafariTypography.title2.copy(fontSize = 21.sp),
                            color = primaryText
                        )
                        if (favorites.size >= columns * 2) {
                            val moreColor = if (primaryText == Color.White) Color(0xD9FFFFFF) else colors.secondaryLabel
                            Row(
                                modifier = Modifier.iosBounceClick { favoritesOpen = !favoritesOpen },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (favoritesOpen) "Show Less" else "Show All", style = SafariTypography.subheadline, color = moreColor)
                                Spacer(Modifier.width(3.dp))
                                val turn by androidx.compose.animation.core.animateFloatAsState(if (favoritesOpen) 90f else 0f, label = "favoritesChevron")
                                Box(Modifier.graphicsLayer { rotationZ = turn }) {
                                    SafariGlyph(SafariIcon.ChevronRight, moreColor, size = 13.dp)
                                }
                            }
                        }
                    }

                    // As on iOS two rows show at first. The "Add" tile, a null entry, is always among them:
                    // after the last favorite, or in the last place of the second row while there are more
                    val before = if (favoritesOpen) favorites.size else minOf(favorites.size, columns * 2 - 1)
                    val rows = (favorites.take(before) + null + favorites.drop(before)).chunked(columns)
                    var dragId by remember { mutableStateOf<String?>(null) }
                    var drag by remember { mutableStateOf(Offset.Zero) }
                    var menuFor by remember { mutableStateOf<String?>(null) }
                    var tileSize by remember { mutableStateOf(IntSize.Zero) }
                    val favoriteRow: @Composable (Int, List<BookmarkItem?>) -> Unit = { line, rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (rowItems.any { it != null && it.id == dragId }) 1f else 0f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEachIndexed { column, item ->
                                if (item == null) {
                                    Column(
                                        modifier = Modifier.weight(1f).iosBounceClick { onAddFavorite() },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            Modifier.size(tile).clip(RoundedCornerShape(14.dp)).background(colors.cardBackground),
                                            contentAlignment = Alignment.Center
                                        ) { SafariGlyph(SafariIcon.Plus, colors.secondaryLabel, size = 24.dp) }
                                        Spacer(Modifier.height(6.dp))
                                        Text("Add", style = SafariTypography.caption, color = primaryText)
                                    }
                                } else key(item.id) {
                                    val host = BrowserUtils.extractHost(item.url)
                                    val lifted = dragId == item.id
                                    val lift by androidx.compose.animation.core.animateFloatAsState(
                                        if (lifted) 1.12f else 1f,
                                        androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 400f),
                                        label = "favoriteLift"
                                    )
                                    val latestItems by rememberUpdatedState(favorites)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .zIndex(if (lifted) 1f else 0f)
                                            .glide(item.id, glides, column, line, columns, 12.dp)
                                            .onSizeChanged { tileSize = it }
                                            .graphicsLayer {
                                                scaleX = lift
                                                scaleY = lift
                                                translationX = if (lifted) drag.x else 0f
                                                translationY = if (lifted) drag.y else 0f
                                            }
                                            .clickable { onOpenUrl(item.url) }
                                            // Hold for the menu; hold and move to rearrange
                                            .pointerInput(item.id) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        dragId = item.id
                                                        drag = Offset.Zero
                                                    },
                                                    onDrag = { change, amount -> change.consume(); drag += amount },
                                                    onDragEnd = {
                                                        if (drag.getDistance() < viewConfiguration.touchSlop) {
                                                            menuFor = item.id
                                                        } else {
                                                            val from = latestItems.indexOfFirst { it.id == item.id }
                                                            val column = kotlin.math.round(drag.x / (tileSize.width + 12.dp.toPx())).toInt()
                                                            val row = kotlin.math.round(drag.y / (tileSize.height + 18.dp.toPx())).toInt()
                                                            onMoveFavorite(item.id, from + column + row * columns)
                                                        }
                                                        dragId = null
                                                    },
                                                    onDragCancel = { dragId = null }
                                                )
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box {
                                            FavoriteTile(item.title, item.url, faviconsByHost[host], tile)
                                            IosDropdownMenu(expanded = menuFor == item.id, onDismissRequest = { menuFor = null }) {
                                                fun entry(label: String, color: Color, action: () -> Unit): @Composable () -> Unit = {
                                                    DropdownMenuItem(text = { Text(label, color = color) }, onClick = { menuFor = null; action() })
                                                }
                                                entry("Open in New Tab", colors.label) { onOpenInNewTab(item.url) }()
                                                entry("Copy Link", colors.label) { clipboard.setText(androidx.compose.ui.text.AnnotatedString(item.url)) }()
                                                entry("Edit", colors.label) { onEditFavorite(item) }()
                                                entry("Add Favorite", colors.label) { onAddFavorite() }()
                                                entry("Delete", colors.destructive) { onDeleteFavorite(item.id) }()
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = item.title,
                                            style = SafariTypography.caption,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = if (wide) Modifier.requiredWidth(nameWidth) else Modifier
                                        )
                                    }
                                }
                            }
                            repeat((columns - rowItems.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Column(Modifier.glideHeight(columns)) {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            rows.take(2).forEachIndexed { line, items -> favoriteRow(line, items) }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = favoritesOpen,
                            // As on iOS the extra tiles stay where they are and fade, while what is
                            // below slides over them
                            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 300f), expandFrom = Alignment.Top, clip = false) +
                                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(280)),
                            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 300f), shrinkTowards = Alignment.Top, clip = false) +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(280))
                        ) {
                            Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                rows.drop(2).forEachIndexed { line, items -> favoriteRow(line + 2, items) }
                            }
                        }
                    }
                }
            }
        }

        }

        sections["recentlyViewed"] = {
        if (!isPrivate && config.showRecentlyViewed) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Recently Viewed", style = SafariTypography.title2.copy(fontSize = 21.sp), color = primaryText)
                    if (topics.isEmpty()) Text("Pages you browse show up here.", style = SafariTypography.footnote, color = primaryText)
                    // Two cards and the edge of the next, side by side, as in Safari
                    // The row runs to the screen's edges, so a held card has room to lift without being cut
                    androidx.compose.foundation.lazy.LazyRow(
                        modifier = Modifier.layout { row, limits ->
                            val wider = limits.maxWidth + sides.roundToPx() * 2
                            val placed = row.measure(limits.copy(minWidth = wider, maxWidth = wider))
                            layout(limits.maxWidth, placed.height) { placed.place(-sides.roundToPx(), 0) }
                        },
                        contentPadding = PaddingValues(horizontal = sides),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(topics.size, key = { topics[it].group.id }) { index ->
                            val entry = topics[index]
                            val latest = entry.pages.first()
                            RecentlyViewedGroupCard(
                                title = entry.group.name,
                                tabCount = entry.pages.size,
                                firstUrl = latest.url,
                                subtitle = viewedAgo(latest.lastAccessed),
                                favicon = faviconsByHost[BrowserUtils.extractHost(latest.url)],
                                onClick = { onSelectTabGroup(entry.group.id) },
                                otherGroups = tabGroups,
                                onOpenIn = { target -> onOpenInGroup(entry.pages.map { it.url }, target) },
                                onHide = { onHideTopic(entry.group.id) },
                                onPhoto = primaryText == Color.White,
                                modifier = Modifier.fillParentMaxWidth(0.47f)
                            )
                        }
                    }
                }
            }
        }
        }

        sections["privacy"] = {
        // Optional Privacy Report / Recently Closed compact row
        if (config.showPrivacyReport && trackersBlocked > 0) {
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 4.dp,
                    modifier = Modifier.fillMaxWidth().iosBounceClick { onOpenPrivacyReport() }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SafariGlyph(SafariIcon.ShieldBan, colors.green, size = 24.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "$trackersBlocked ads & trackers blocked in the last 7 days",
                            style = SafariTypography.footnote,
                            color = colors.label,
                            modifier = Modifier.weight(1f)
                        )
                        SafariGlyph(SafariIcon.ChevronRight, colors.tertiaryLabel, size = 14.dp)
                    }
                }
            }
        }

        }

        sections["readingList"] = {
        if (config.showReadingList && readingList.isNotEmpty() && !isPrivate) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Reading List", style = SafariTypography.title3, color = primaryText)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) {
                        readingList.take(3).forEachIndexed { index, saved ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(saved.url) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SiteMonogramAvatar(saved.title, saved.url, size = 32.dp, cornerRadius = 8.dp, favicon = faviconsByHost[BrowserUtils.extractHost(saved.url)])
                                Spacer(Modifier.width(12.dp))
                                Text(saved.title, style = SafariTypography.subheadline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (index < readingList.take(3).lastIndex) IosDivider(startIndent = 58.dp)
                        }
                    }
                }
            }
        }
        }

        // Resume Browsing: recent pages that no tab has open any more
        sections["suggestions"] = {
        val openUrls = allTabs.mapTo(HashSet()) { it.url }
        val dayAgo = System.currentTimeMillis() - 3 * 24 * 60 * 60 * 1000L
        val resume = history.asSequence()
            .filter { it.visitedAt > dayAgo && it.url !in openUrls }
            .distinctBy { BrowserUtils.extractHost(it.url) }
            .take(3).toList()
        if (config.showSuggestions && resume.isNotEmpty() && !isPrivate) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Resume Browsing", style = SafariTypography.title3, color = primaryText)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) {
                        resume.forEachIndexed { index, page ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(page.url) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SiteMonogramAvatar(page.title, page.url, size = 32.dp, cornerRadius = 8.dp, favicon = faviconsByHost[BrowserUtils.extractHost(page.url)])
                                Spacer(Modifier.width(12.dp))
                                Text(page.title, style = SafariTypography.subheadline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (index < resume.lastIndex) IosDivider(startIndent = 58.dp)
                        }
                    }
                }
            }
        }

        }

        sections["recentlyClosed"] = {
        if (config.showRecentlyClosed && closedTabs.isNotEmpty() && !isPrivate) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recently Closed", style = SafariTypography.title3, color = primaryText)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.cardBackground)
                    ) {
                        closedTabs.take(3).forEachIndexed { idx, ct ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onRestoreClosedTab(ct) }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SafariGlyph(SafariIcon.Clock, colors.secondaryLabel, size = 17.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(ct.title, style = SafariTypography.subheadline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                SafariGlyph(SafariIcon.ArrowUpRight, colors.accent, size = 15.dp)
                            }
                            if (idx < closedTabs.take(3).lastIndex) IosDivider(startIndent = 44.dp)
                        }
                    }
                }
            }
        }

        }

        sections["downloads"] = {
        if (config.showDownloads) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Downloads", style = SafariTypography.title2.copy(fontSize = 21.sp), color = primaryText)
                    // The same width as a Recently Viewed card
                    Row(Modifier.fillMaxWidth()) {
                        DownloadsCard(downloads, onOpenDownloads, onHideDownloads, primaryText == Color.White, Modifier.fillMaxWidth(0.47f))
                    }
                }
            }
        }
        }

        config.orderedSections().forEach { sections[it]?.invoke(this) }

        // Exact photo-8 centered Edit pill button
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                Box(
                    modifier = Modifier
                        .iosBounceClick { onOpenCustomize() }
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0xFF262629) else Color(0xFFE5E5EA))
                        .padding(horizontal = 24.dp, vertical = 9.dp)
                ) {
                    Text("Edit", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
                }
            }
        }
        // Settings sits last, under Edit
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .iosBounceClick { onOpenSettings() }
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0xFF262629) else Color(0xFFE5E5EA))
                        .padding(horizontal = 24.dp, vertical = 9.dp)
                ) {
                    Text("Settings", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
                }
            }
        }
    }
    }
}

/** Opens the download manager, saying what is coming in or when the last file came. */
@Composable
private fun DownloadsCard(
    downloads: List<DownloadItem>,
    onOpen: () -> Unit,
    onHide: () -> Unit,
    onPhoto: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val running = downloads.filter { it.status == "downloading" }
    val speed = running.sumOf { it.bytesPerSecond }
    val line = when {
        running.isNotEmpty() -> if (speed > 0L) "${BrowserUtils.formatFileSize(speed)}/s" else "Downloading"
        downloads.isEmpty() -> "No downloads yet"
        else -> viewedAgo(downloads.maxOf { it.createdAt })
    }
    StartCard(
        title = "Download Manager",
        subtitle = line,
        pill = if (downloads.size == 1) "1 File" else "${downloads.size} Files",
        icon = {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(colors.accent), contentAlignment = Alignment.Center) {
                SafariGlyph(SafariIcon.Download, Color.White, size = 22.dp)
            }
        },
        onClick = onOpen,
        onPhoto = onPhoto,
        modifier = modifier
    ) { close ->
        DropdownMenuItem(text = { Text("Hide from Start Page", color = colors.destructive) }, onClick = { close(); onHide() })
    }
}

@Composable
private fun RecentlyViewedGroupCard(
    title: String,
    tabCount: Int,
    firstUrl: String,
    subtitle: String,
    favicon: Bitmap?,
    onClick: () -> Unit,
    otherGroups: List<TabGroup>,
    onOpenIn: (String) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    onPhoto: Boolean = false
) {
    val colors = SafariTheme.colors
    var choosing by remember { mutableStateOf(false) }
    StartCard(
        title = title,
        subtitle = subtitle,
        pill = "$tabCount ${if (tabCount == 1) "Page" else "Pages"}",
        icon = { SiteMonogramAvatar(title = title, url = firstUrl.ifBlank { title }, size = 38.dp, cornerRadius = 10.dp, favicon = favicon) },
        onClick = onClick,
        onPhoto = onPhoto,
        modifier = modifier,
        onHold = { choosing = false }
    ) { close ->
        fun label(value: String, color: Color): @Composable () -> Unit = { Text(value, color = color) }
        if (choosing) {
            otherGroups.forEach { other ->
                DropdownMenuItem(text = label(other.name, colors.label), onClick = { close(); onOpenIn(other.id) })
            }
        } else {
            if (otherGroups.isNotEmpty()) {
                DropdownMenuItem(text = label("Open in Tab Group", colors.label), onClick = { choosing = true })
            }
            DropdownMenuItem(text = label("Hide Topic", colors.destructive), onClick = { close(); onHide() })
        }
    }
}

/** A Start Page card: an icon, a name, a line about it and a count. Holding it lifts it and opens its menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StartCard(
    title: String,
    subtitle: String,
    pill: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onPhoto: Boolean,
    modifier: Modifier = Modifier,
    onHold: () -> Unit = {},
    menuItems: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    val colors = SafariTheme.colors
    val text = if (onPhoto) Color.White else colors.label
    val faded = if (onPhoto) Color(0xB3FFFFFF) else colors.secondaryLabel
    var menu by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val lift by androidx.compose.animation.core.animateFloatAsState(
        if (menu) 1.05f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 420f), label = "startCardLift"
    )

    Box(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = lift; scaleY = lift }
                .clip(RoundedCornerShape(22.dp))
                .background(if (onPhoto) Color(0x80241A22) else if (colors.isDark) Color(0xE61E1E22) else Color(0xE8FFFFFF))
                .combinedClickable(
                    interactionSource = null,
                    indication = com.ios.safari.ui.components.IosIndication.Card,
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onHold()
                        menu = true
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            icon()
            Text(title, style = SafariTypography.headline, color = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SafariGlyph(SafariIcon.Clock, faded, size = 12.dp)
                Spacer(Modifier.width(4.dp))
                Text(subtitle, style = SafariTypography.caption, color = faded, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (onPhoto) Color(0x33FFFFFF) else if (colors.isDark) Color(0xFF34343A) else Color(0xFFE9E9EE))
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(pill, style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold), color = text)
                Spacer(Modifier.width(4.dp))
                SafariGlyph(SafariIcon.ChevronRight, faded, size = 11.dp)
            }
        }
        IosDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            menuItems { menu = false }
        }
    }
}

/**
 * photo-7.png — Bookmarks with Topics fanned card stacks + Recently Saved preview cards + Folders + List
 */
@Composable
private fun BookmarksReferenceContent(
    bookmarks: List<BookmarkItem>,
    folders: List<BookmarkFolder>,
    faviconsByHost: Map<String, Bitmap>,
    topPad: Dp,
    bottomPad: Dp,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDeleteFolder: (String) -> Unit
) {
    val colors = SafariTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    var openFolder by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad + 4.dp, bottom = bottomPad + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Bookmarks", style = SafariTypography.largeTitle, color = colors.label)
                Box {
                    LiquidGlassCircleButton(onClick = { showMenu = true }, size = 40.dp) {
                        SafariGlyph(SafariIcon.EllipsisCircle, colors.label, size = 21.dp)
                    }
                    IosDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("Add Bookmark", color = colors.label) }, onClick = { showMenu = false; onAddBookmark() })
                    }
                }
            }
        }

        // Topics fanned card stacks (photo-7 & photo-6 exact visual!)
        item {
            TopicsFannedRow(items = bookmarks.map { it.title to it.url }, faviconsByHost = faviconsByHost, onOpenUrl = onOpenUrl)
        }

        // Recently Saved visual cards (photo-7 exact 2-column horizontal cards!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recently Saved", style = SafariTypography.title3, color = colors.label)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(bookmarks.take(6), key = { "rs_${it.id}" }) { bm ->
                        val host = BrowserUtils.extractHost(bm.url)
                        Column(
                            modifier = Modifier
                                .width(172.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.cardBackground)
                                .iosBounceClick { onOpenUrl(bm.url) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(106.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFF007AFF).copy(alpha = 0.25f + (kotlin.math.abs(bm.url.hashCode()) % 3) * 0.14f),
                                                Color(0xFF5E5CE6).copy(alpha = 0.18f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                SiteMonogramAvatar(bm.title, bm.url, size = 50.dp, cornerRadius = 14.dp, favicon = faviconsByHost[host])
                            }
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(bm.title, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(BrowserUtils.formatDisplayDomain(bm.url), style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 1)
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SafariGlyph(SafariIcon.StarFilled, colors.secondaryLabel, size = 11.dp)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (bm.isFavorite) "Favorites" else "Bookmark", style = SafariTypography.caption, color = colors.secondaryLabel)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Folders Inset Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Folders", style = SafariTypography.title3, color = colors.label)
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) {
                    folders.forEachIndexed { idx, f ->
                        val count = bookmarks.count { it.folderId == f.id }
                        val expanded = openFolder == f.id
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { openFolder = if (expanded) null else f.id }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x280A84FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                SafariGlyph(if (idx == 0) SafariIcon.StarFilled else SafariIcon.Folder, colors.accent, size = 17.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(com.ios.safari.ui.components.folderTitle(f), style = SafariTypography.body, color = colors.label, modifier = Modifier.weight(1f))
                            Text("$count", style = SafariTypography.body, color = colors.secondaryLabel)
                            Spacer(Modifier.width(6.dp))
                            SafariGlyph(if (expanded) SafariIcon.ChevronDown else SafariIcon.ChevronRight, colors.tertiaryLabel, size = 14.dp)
                        }
                        if (expanded) {
                            val inside = bookmarks.filter { it.folderId == f.id }
                            if (inside.isEmpty()) {
                                Text("No bookmarks yet", style = SafariTypography.footnote, color = colors.secondaryLabel, modifier = Modifier.padding(start = 60.dp, bottom = 12.dp))
                            }
                            inside.forEach { bm ->
                                com.ios.safari.ui.components.HeldBookmark(bm, { onOpenUrl(bm.url) }) { held ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().then(held).padding(start = 60.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SiteMonogramAvatar(bm.title, bm.url, size = 26.dp, cornerRadius = 7.dp, favicon = faviconsByHost[BrowserUtils.extractHost(bm.url)])
                                    Spacer(Modifier.width(10.dp))
                                    Text(bm.title, style = SafariTypography.subheadline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    SafariGlyph(SafariIcon.Trash, colors.secondaryLabel, size = 15.dp, modifier = Modifier.clickable { onDeleteBookmark(bm.id) }.padding(6.dp))
                                }
                                }
                            }
                            if (!f.isSystem) com.ios.safari.ui.components.EditFolderRow(f)
                            if (!f.isSystem) com.ios.safari.ui.components.DeleteFolderRow(inside.size) { openFolder = null; onDeleteFolder(f.id) }
                        }
                        if (idx < folders.lastIndex) IosDivider(startIndent = 60.dp)
                    }
                }
            }
        }

        // All Bookmarks List Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bookmarks", style = SafariTypography.title3, color = colors.label)
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) {
                    bookmarks.forEachIndexed { idx, bm ->
                        val host = BrowserUtils.extractHost(bm.url)
                        com.ios.safari.ui.components.HeldBookmark(bm, { onOpenUrl(bm.url) }) { held ->
                        Row(
                            modifier = Modifier.fillMaxWidth().then(held).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SiteMonogramAvatar(bm.title, bm.url, size = 30.dp, cornerRadius = 8.dp, favicon = faviconsByHost[host])
                            Spacer(Modifier.width(12.dp))
                            Text(bm.title, style = SafariTypography.body, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            SafariGlyph(SafariIcon.Trash, colors.secondaryLabel, size = 16.dp, modifier = Modifier.clickable { onDeleteBookmark(bm.id) }.padding(6.dp))
                        }
                        }
                        if (idx < bookmarks.lastIndex) IosDivider(startIndent = 56.dp)
                    }
                }
            }
        }
    }
}

/**
 * photo-6.png — Reading List with Topics fanned stacks + rich Recently Saved cards
 */
@Composable
private fun ReadingListReferenceContent(
    readingList: List<ReadingListItem>,
    bookmarks: List<BookmarkItem>,
    faviconsByHost: Map<String, Bitmap>,
    topPad: Dp,
    bottomPad: Dp,
    onOpenUrl: (String) -> Unit,
    onToggleRead: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = SafariTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad + 4.dp, bottom = bottomPad + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Reading List", style = SafariTypography.largeTitle, color = colors.label)
                Box {
                    var showMenu by remember { mutableStateOf(false) }
                    LiquidGlassCircleButton(onClick = { showMenu = true }, size = 40.dp) {
                        SafariGlyph(SafariIcon.EllipsisCircle, colors.label, size = 21.dp)
                    }
                    IosDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("Mark All as Read", color = colors.label) }, onClick = {
                            showMenu = false
                            readingList.filter { !it.isRead }.forEach { onToggleRead(it.id) }
                        })
                        DropdownMenuItem(text = { Text("Delete Read Items", color = colors.destructive) }, onClick = {
                            showMenu = false
                            readingList.filter { it.isRead }.forEach { onDelete(it.id) }
                        })
                    }
                }
            }
        }
        item {
            TopicsFannedRow(items = (readingList.map { it.title to it.url } + bookmarks.map { it.title to it.url }), faviconsByHost = faviconsByHost, onOpenUrl = onOpenUrl)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Recently Saved", style = SafariTypography.title3, color = colors.label)
                if (readingList.isEmpty()) {
                    Text("No saved pages yet.", style = SafariTypography.subheadline, color = colors.secondaryLabel, modifier = Modifier.padding(16.dp))
                } else {
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) {
                        readingList.forEachIndexed { idx, rl ->
                            val host = BrowserUtils.extractHost(rl.url)
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(rl.url) }.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                SiteMonogramAvatar(rl.title, rl.url, size = 62.dp, cornerRadius = 15.dp, favicon = faviconsByHost[host])
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(rl.title, style = SafariTypography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(BrowserUtils.formatDisplayDomain(rl.url), style = SafariTypography.caption, color = colors.secondaryLabel)
                                    Text(rl.excerpt.ifBlank { "Saved for offline reading in Safari." }, style = SafariTypography.footnote, color = colors.secondaryLabel, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SafariGlyph(if (rl.isRead) SafariIcon.Check else SafariIcon.Eye, colors.accent, size = 16.dp, modifier = Modifier.clickable { onToggleRead(rl.id) })
                                    SafariGlyph(SafariIcon.Trash, colors.secondaryLabel, size = 15.dp, modifier = Modifier.clickable { onDelete(rl.id) })
                                }
                            }
                            if (idx < readingList.lastIndex) IosDivider(startIndent = 90.dp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * photo-5.png — History with collapsible This Afternoon / This Morning / Earlier rounded-22dp cards
 */
@Composable
private fun HistoryReferenceContent(
    history: List<HistoryItem>,
    faviconsByHost: Map<String, Bitmap>,
    topPad: Dp,
    bottomPad: Dp,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val colors = SafariTheme.colors
    var showMenu by remember { mutableStateOf(false) }
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }
    val grouped = remember(history) {
        history.groupBy { BrowserUtils.formatDayBucket(it.visitedAt) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad + 4.dp, bottom = bottomPad + 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("History", style = SafariTypography.largeTitle, color = colors.label)
                Box {
                    LiquidGlassCircleButton(onClick = { showMenu = true }, size = 40.dp) {
                        SafariGlyph(SafariIcon.EllipsisCircle, colors.label, size = 21.dp)
                    }
                    IosDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("Clear History…", color = colors.destructive) }, onClick = { showMenu = false; onClearHistory() })
                    }
                }
            }
        }
        if (grouped.isEmpty()) {
            item {
                Text("No browsing history yet.", style = SafariTypography.subheadline, color = colors.secondaryLabel, modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), textAlign = TextAlign.Center)
            }
        }
        grouped.forEach { (bucket, items) ->
            item {
                val isCollapsed = collapsed[bucket] == true
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { collapsed[bucket] = !isCollapsed }.padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(bucket, style = SafariTypography.headline, color = colors.label)
                        SafariGlyph(if (isCollapsed) SafariIcon.ChevronRight else SafariIcon.ChevronDown, colors.secondaryLabel, size = 16.dp)
                    }
                    if (!isCollapsed) {
                        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.cardBackground)) {
                            items.forEachIndexed { idx, h ->
                                val host = BrowserUtils.extractHost(h.url)
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(h.url) }.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SiteMonogramAvatar(h.title, h.url, size = 32.dp, cornerRadius = 8.dp, favicon = faviconsByHost[host])
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.title, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(h.url, style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    SafariGlyph(SafariIcon.Close, colors.tertiaryLabel, size = 13.dp, modifier = Modifier.clickable { onDeleteItem(h.id) }.padding(6.dp))
                                }
                                if (idx < items.lastIndex) IosDivider(startIndent = 58.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact photo-6 & photo-7 "Topics >" row with 3D fanned stacked rounded-square favicon cards!
 */
@Composable
private fun TopicsFannedRow(
    items: List<Pair<String, String>>,
    faviconsByHost: Map<String, Bitmap>,
    onOpenUrl: (String) -> Unit
) {
    val colors = SafariTheme.colors
    val topics = listOf(
        "Google Services" to listOf("G" to Color(0xFF4285F4), "Y" to Color(0xFFFF0000), "M" to Color(0xFFFBBC05)),
        "Technology" to listOf("A" to Color(0xFFE5E5EA), "G" to Color(0xFF0A84FF), "S" to Color(0xFF1C1C1E))
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Topics", style = SafariTypography.title3, color = colors.label)
            Spacer(Modifier.width(4.dp))
            SafariGlyph(SafariIcon.ChevronRight, colors.secondaryLabel, size = 14.dp)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            items(topics) { (label, stack) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.iosBounceClick {
                        items.firstOrNull()?.second?.let(onOpenUrl)
                    }
                ) {
                    Box(modifier = Modifier.size(width = 62.dp, height = 46.dp)) {
                        stack.reversed().forEachIndexed { idx, (ch, bg) ->
                            val xOff = (idx * 8).dp
                            Box(
                                modifier = Modifier
                                    .offset(x = xOff, y = (2 - idx).coerceAtLeast(0).dp)
                                    .size(42.dp)
                                    .shadow(4.dp, RoundedCornerShape(11.dp))
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(bg)
                                    .border(0.6.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(ch, color = if (bg == Color(0xFFE5E5EA)) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(label, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
                }
            }
        }
    }
}
