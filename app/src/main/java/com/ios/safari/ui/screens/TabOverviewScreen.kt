package com.ios.safari.ui.screens

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.ios.safari.ui.components.backdropSource
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.collectLatest
import com.ios.safari.ui.components.IosDivider
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.animateContentSize
import com.ios.safari.ui.components.liquidPress
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import com.ios.safari.ui.components.IosDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.ClosedTabItem
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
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
import com.ios.safari.util.TabTopicCategorizer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pixel-faithful iOS 27.3 Safari Tab Overview matching photo-1.png:
 * - Floating top-left Search & Topics circles + top-right More (...) circle over soft blur edge
 * - Tight 2-column live thumbnail grid with top-right circular X and favicon + title below
 * - Exact bottom floating dock:
 *       [ + ]   [  Private  ( 18 Tabs )  Group 1 ...  ]   [ ✓ Blue ]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabOverviewScreen(
    visible: Boolean,
    tabs: List<TabItem>,
    allTabs: List<TabItem> = tabs,
    tabGroups: List<TabGroup> = emptyList(),
    activeGroupId: String = TabItem.DEFAULT_GROUP_ID,
    activeTabId: String,
    groupName: String,
    isPrivateMode: Boolean,
    isPrivateLocked: Boolean,
    wallpaperId: String,
    closedTabs: List<ClosedTabItem>,
    thumbnails: Map<String, Bitmap>,
    faviconsByTab: Map<String, Bitmap>,
    faviconsByHost: Map<String, Bitmap>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onDone: () -> Unit,
    onSelectPrivate: () -> Unit = {},
    onSelectGroup: (String) -> Unit = {},
    onOpenTabGroups: () -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onCloseAllTabs: () -> Unit,
    onSortTabs: (byWebsite: Boolean) -> Unit,
    onGroupByTopic: () -> Unit = {},
    onRestoreClosedTab: (ClosedTabItem) -> Unit,
    onUnlockPrivate: () -> Unit,
    onExitPrivate: () -> Unit,
    onBookmarkTabs: (List<TabItem>) -> Unit = {},
    glassBlur: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showClosedMenu by remember { mutableStateOf(false) }
    var showTopicFilter by remember { mutableStateOf(false) }
    var selectedTopic by remember { mutableStateOf("All") }
    var arrangeOpen by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    // The page shrinks into its card when the overview opens and grows back out when a tab is picked
    val cardBounds = remember { mutableStateMapOf<String, Rect>() }
    var screen by remember { mutableStateOf(Rect.Zero) }
    val zoom = remember { Animatable(0f) } // 0 is the card, 1 is the whole screen
    var zoomTab by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val zoomSpring = spring<Float>(dampingRatio = 0.84f, stiffness = 260f)

    fun isStart(id: String?) = allTabs.firstOrNull { it.id == id }?.isStartPage == true
    fun canZoom(id: String) = thumbnails[id] != null || isStart(id)

    LaunchedEffect(visible) {
        if (!visible) {
            delay(350)
            zoomTab = null
            cardBounds.clear()
        } else if (canZoom(activeTabId)) {
            zoom.snapTo(1f)
            zoomTab = activeTabId
            withTimeoutOrNull(500) { snapshotFlow { cardBounds[activeTabId] }.filterNotNull().first() }
            zoom.animateTo(0f, zoomSpring)
            zoomTab = null
        }
    }

    fun expand(tabId: String, then: () -> Unit) {
        if (!canZoom(tabId) || cardBounds[tabId] == null) { then(); return }
        scope.launch {
            zoom.snapTo(0f)
            zoomTab = tabId
            zoom.animateTo(1f, zoomSpring)
            then()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(60)),
        exit = fadeOut(SafariMotion.quickFade),
        modifier = modifier.fillMaxSize()
    ) {
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        // Page 0 is Private, then one page for each tab group, side by side as in Safari
        val statePage = if (isPrivateMode) 0 else 1 + tabGroups.indexOfFirst { it.id == activeGroupId }.coerceAtLeast(0)
        val pageCount by rememberUpdatedState(1 + tabGroups.size.coerceAtLeast(1))
        val pager = rememberPagerState(initialPage = statePage) { pageCount }
        val latestStatePage by rememberUpdatedState(statePage)
        val latestGroups by rememberUpdatedState(tabGroups)

        LaunchedEffect(statePage) {
            if (pager.settledPage != statePage) pager.animateScrollToPage(statePage)
        }
        LaunchedEffect(pager) {
            snapshotFlow { pager.settledPage }.drop(1).collect { page ->
                selecting = false
                picked = emptySet()
                showTopicFilter = false
                selectedTopic = "All"
                if (page != latestStatePage) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (page == 0) onSelectPrivate() else latestGroups.getOrNull(page - 1)?.let { onSelectGroup(it.id) }
                }
            }
        }

        val chrome = com.ios.safari.ui.components.rememberBackdrop(glassBlur, true)
        val privatePage = pager.currentPage == 0
        val bg = if (privatePage) Color(0xFF141418) else if (colors.isDark) Color(0xFF1A1C21) else colors.groupedBackground
        val onPage = if (privatePage) Color.White else colors.label
        val group = tabGroups.getOrNull(pager.currentPage - 1)
        val mainGroup = group == null || group.isBuiltIn

        fun tabsFor(page: Int): List<TabItem> = when {
            page == 0 -> if (isPrivateMode) tabs else emptyList()
            else -> {
                val id = tabGroups.getOrNull(page - 1)?.id ?: activeGroupId
                if (!isPrivateMode && id == activeGroupId) tabs else allTabs.filter { !it.isPrivate && it.groupId == id }
            }
        }
        val current = tabsFor(pager.currentPage)
        val groupedTopics = remember(current) { TabTopicCategorizer.groupByTopic(current.filter { !it.isPinned }) }

        Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { screen = it.boundsInRoot() }.background(bg)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().backdropSource(chrome), pageSpacing = 16.dp) { page ->
                val pageGroup = tabGroups.getOrNull(page - 1)
                val pageTabs = tabsFor(page)
                val q = searchQuery.trim().lowercase()
                val shown = pageTabs.filter { tab ->
                    (q.isEmpty() || tab.title.lowercase().contains(q) || tab.url.lowercase().contains(q)) &&
                        (selectedTopic == "All" || TabTopicCategorizer.categorize(tab) == selectedTopic)
                }.sortedByDescending { it.isPinned }

                when {
                    page == 0 && isPrivateMode && isPrivateLocked ->
                        PrivateLockedContent(onUnlock = onUnlockPrivate, onExitPrivate = onExitPrivate)
                    page == 0 && pageTabs.all { it.isStartPage } && pageTabs.size <= 1 -> PrivateIntro()
                    else -> LazyVerticalGrid(
                        state = rememberLazyGridState(
                            initialFirstVisibleItemIndex = run {
                                val at = shown.indexOfFirst { it.id == activeTabId }
                                val title = if (pageGroup != null && !pageGroup.isBuiltIn) 1 else 0
                                // Keep a row above the current one, as Safari does
                                if (at < 4) 0 else title + (at / 2 - 1) * 2
                            }
                        ),
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = statusBarTop + (if (showSearchBar) 112.dp else 64.dp),
                            bottom = navBarBottom + 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (pageGroup != null && !pageGroup.isBuiltIn) {
                            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    pageGroup.name,
                                    style = SafariTypography.title1,
                                    color = colors.label,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                        items(shown, key = { it.id }) { tab ->
                            val host = BrowserUtils.extractHost(tab.url)
                            Box {
                                TabOverviewCard(
                                    tab = tab,
                                    isActive = tab.id == activeTabId,
                                    isPrivateMode = page == 0,
                                    wallpaperId = wallpaperId,
                                    thumbnail = thumbnails[tab.id],
                                    favicon = faviconsByTab[tab.id] ?: faviconsByHost[host],
                                    onSelect = {
                                        if (selecting) picked = if (tab.id in picked) picked - tab.id else picked + tab.id
                                        else expand(tab.id) { onSelectTab(tab.id) }
                                    },
                                    zooming = zoomTab == tab.id,
                                    onBounds = { cardBounds[tab.id] = it },
                                    onClose = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCloseTab(tab.id) },
                                    onTogglePin = { onTogglePin(tab.id) },
                                    onDuplicate = { onDuplicateTab(tab.id) }
                                )
                                if (selecting) {
                                    val on = tab.id in picked
                                    Box(
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (on) colors.accent else Color(0x99000000))
                                            .border(1.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (on) SafariGlyph(SafariIcon.Check, Color.White, size = 15.dp, strokeWidth = 2.6f)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.components.LocalChromeBackdrop provides chrome) {
            // Top: search and filter on the left, the menu on the right
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(bg.copy(0.86f), bg.copy(0.45f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassCircleButton(
                            onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" },
                            size = 44.dp,
                            tintColor = if (showSearchBar) colors.accent else null
                        ) {
                            SafariGlyph(SafariIcon.Search, if (showSearchBar) Color.White else onPage, size = 20.dp)
                        }
                        AnimatedVisibility(
                            visible = mainGroup && !privatePage,
                            enter = fadeIn() + scaleIn(initialScale = 0.4f),
                            exit = fadeOut() + scaleOut(targetScale = 0.4f)
                        ) {
                            Box {
                                val filtering = selectedTopic != "All"
                                LiquidGlassCircleButton(
                                    onClick = { showTopicFilter = true },
                                    size = 44.dp,
                                    tintColor = if (filtering) colors.accent else null
                                ) {
                                    SafariGlyph(SafariIcon.FilterLines, if (filtering) Color.White else colors.label, size = 20.dp)
                                }
                                IosDropdownMenu(expanded = showTopicFilter, onDismissRequest = { showTopicFilter = false }) {
                                    MenuHeading("Filter By")
                                    if (filtering) MenuRow("All Tabs", null) { selectedTopic = "All"; showTopicFilter = false }
                                    groupedTopics.entries.sortedByDescending { it.value.size }.forEach { (topic, list) ->
                                        MenuRow("$topic  ${list.size}", if (selectedTopic == topic) SafariIcon.Check else null) {
                                            selectedTopic = topic
                                            showTopicFilter = false
                                        }
                                    }
                                    IosDivider()
                                    MenuRow("Organize Tabs into Groups", SafariIcon.TabGroups) { showTopicFilter = false; onGroupByTopic() }
                                }
                            }
                        }
                    }

                    Box {
                        LiquidGlassCircleButton(onClick = { arrangeOpen = false; showMoreMenu = true }, size = 44.dp) {
                            SafariGlyph(SafariIcon.EllipsisCircle, onPage, size = 21.dp)
                        }
                        IosDropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            val pages = current.filter { !it.isStartPage }
                            val dim = if (arrangeOpen) 0.38f else 1f
                            Column(Modifier.alpha(dim)) {
                                MenuRow("Manage Tab Groups", SafariIcon.TabGroups, enabled = !arrangeOpen) { showMoreMenu = false; onOpenTabGroups() }
                                MenuRow("Select Tabs", SafariIcon.Check, enabled = !arrangeOpen) { showMoreMenu = false; picked = emptySet(); selecting = true }
                            }
                            IosDivider()
                            // Opens in place, as the iOS submenu does
                            Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
                                MenuRow("Arrange Tabs By", if (arrangeOpen) SafariIcon.ChevronDown else SafariIcon.ChevronRight, bold = arrangeOpen) {
                                    arrangeOpen = !arrangeOpen
                                }
                                if (arrangeOpen) {
                                    MenuRow("Arrange Tabs By Title", SafariIcon.Reader) { showMoreMenu = false; onSortTabs(false) }
                                    MenuRow("Arrange Tabs By Website", SafariIcon.Globe) { showMoreMenu = false; onSortTabs(true) }
                                }
                            }
                            if (!arrangeOpen) {
                                MenuRow("Copy ${pages.size} ${if (pages.size == 1) "Link" else "Links"}", SafariIcon.Copy, enabled = pages.isNotEmpty()) {
                                    showMoreMenu = false
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(pages.joinToString("\n") { it.url }))
                                }
                                MenuRow("Add Bookmarks for ${pages.size} ${if (pages.size == 1) "Tab" else "Tabs"}", SafariIcon.Book, enabled = pages.isNotEmpty()) {
                                    showMoreMenu = false
                                    onBookmarkTabs(pages)
                                }
                                IosDivider()
                                DropdownMenuItem(
                                    text = { Text(if (privatePage) "Close All Private Tabs" else "Close All Tabs", color = colors.destructive) },
                                    onClick = { showMoreMenu = false; onCloseAllTabs() }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showSearchBar) {
                    LiquidGlassSurface(shape = CircleShape, elevation = 6.dp, modifier = Modifier.fillMaxWidth().height(40.dp)) {
                        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 16.dp)
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = SafariTypography.subheadline.copy(color = colors.label),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner -> if (searchQuery.isEmpty()) Text("Search Tabs", style = SafariTypography.subheadline, color = colors.tertiaryLabel); inner() }
                            )
                            if (searchQuery.isNotEmpty()) {
                                SafariGlyph(SafariIcon.CloseCircle, colors.secondaryLabel, size = 16.dp, modifier = Modifier.clickable { searchQuery = "" })
                            }
                        }
                    }
                }
            }

            // Bottom: [ + ]  [ Private | 18 Tabs | group … ]  [ ✓ ]. The two circles melt away while sliding.
            var sliding by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                snapshotFlow { pager.isScrollInProgress }.collectLatest { moving ->
                    if (moving) sliding = true else { delay(900); sliding = false }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, bg.copy(0.65f), bg.copy(0.92f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val bud = spring<IntSize>(dampingRatio = 0.72f, stiffness = 340f)
                    AnimatedVisibility(
                        visible = !sliding || selecting,
                        enter = expandHorizontally(bud) + scaleIn(initialScale = 0.3f) + fadeIn(),
                        exit = shrinkHorizontally(bud) + scaleOut(targetScale = 0.3f) + fadeOut()
                    ) {
                        Box(Modifier.padding(end = 10.dp)) {
                            LiquidGlassSurface(
                                shape = CircleShape,
                                elevation = 12.dp,
                                modifier = Modifier
                                    .liquidPress(grow = 1.12f)
                                    .size(48.dp)
                                    .combinedClickable(
                                        onClick = {
                                            if (selecting) { selecting = false; picked = emptySet() }
                                            else if (pager.currentPage != statePage) {
                                                if (privatePage) onSelectPrivate() else group?.let { onSelectGroup(it.id) }
                                            } else onNewTab()
                                        },
                                        onLongClick = {
                                            if (closedTabs.isNotEmpty()) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showClosedMenu = true
                                            }
                                        }
                                    )
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    SafariGlyph(if (selecting) SafariIcon.Close else SafariIcon.Plus, onPage, size = 22.dp, strokeWidth = 2.0f)
                                }
                            }
                            IosDropdownMenu(expanded = showClosedMenu, onDismissRequest = { showClosedMenu = false }) {
                                MenuHeading("Recently Closed Tabs")
                                closedTabs.take(6).forEach { closed ->
                                    DropdownMenuItem(text = { Text(closed.title, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { showClosedMenu = false; onRestoreClosedTab(closed) })
                                }
                            }
                        }
                    }

                    if (selecting) {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 12.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .iosBounceClick(enabled = picked.isNotEmpty()) {
                                    picked.forEach(onCloseTab)
                                    picked = emptySet()
                                    selecting = false
                                }
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (picked.isEmpty()) "Select Tabs" else "Close ${picked.size} ${if (picked.size == 1) "Tab" else "Tabs"}",
                                    style = SafariTypography.callout.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (picked.isEmpty()) colors.secondaryLabel else colors.destructive
                                )
                            }
                        }
                    } else {
                        val labels = listOf("Private") + tabGroups.map { grp ->
                            if (grp.isBuiltIn) {
                                val count = allTabs.count { !it.isPrivate && it.groupId == grp.id }
                                "$count ${if (count == 1) "Tab" else "Tabs"}"
                            } else grp.name
                        }
                        GroupCarousel(labels, pager, onPage, Modifier.weight(1f))
                    }

                    AnimatedVisibility(
                        visible = !sliding || selecting,
                        enter = expandHorizontally(bud) + scaleIn(initialScale = 0.3f) + fadeIn(),
                        exit = shrinkHorizontally(bud) + scaleOut(targetScale = 0.3f) + fadeOut()
                    ) {
                        Box(Modifier.padding(start = 10.dp)) {
                            LiquidGlassCircleButton(
                                onClick = {
                                    if (selecting) { selecting = false; picked = emptySet() }
                                    else {
                                        if (pager.currentPage != statePage) {
                                            if (privatePage) onSelectPrivate() else group?.let { onSelectGroup(it.id) }
                                        }
                                        expand(activeTabId, onDone)
                                    }
                                },
                                size = 48.dp,
                                tintColor = Color(0xFF0A84FF),
                                borderColor = Color(0x80FFFFFF)
                            ) {
                                SafariGlyph(SafariIcon.Check, Color.White, size = 22.dp, strokeWidth = 2.4f)
                            }
                        }
                    }
                }
            }
            }

            val zooming = zoomTab
            val picture = zooming?.let { thumbnails[it] }
            val card = zooming?.let { cardBounds[it] }
            val drawStart = zooming != null && picture == null && isStart(zooming)
            if (((picture != null && !picture.isRecycled) || drawStart) && screen.width > 0f) {
                val density = LocalDensity.current
                val t = zoom.value
                // Before the card has been laid out, the picture still fills the screen
                val from = card?.translate(-screen.left, -screen.top)
                val left = if (from == null) 0f else from.left * (1 - t)
                val top = if (from == null) 0f else from.top * (1 - t)
                val width = if (from == null) screen.width else from.width + (screen.width - from.width) * t
                val height = if (from == null) screen.height else from.height + (screen.height - from.height) * t
                val flying = Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(with(density) { width.toDp() }, with(density) { height.toDp() })
                    .shadow((24 * (1 - t)).dp, RoundedCornerShape((18 * (1 - t) + 2).dp))
                    .clip(RoundedCornerShape((18 * (1 - t) + 2).dp))
                if (picture != null) {
                    Image(
                        bitmap = picture.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = flying
                    )
                } else {
                    Box(flying) { SafariWallpaperBackground(wallpaperId = wallpaperId, isPrivate = isPrivateMode) }
                }
            }
        }
    }
}

/**
 * The group names slide under a glass lens that stays in the middle. It follows the pages exactly,
 * stretches while moving, and dragging it moves the pages.
 */
@Composable
private fun GroupCarousel(labels: List<String>, pager: PagerState, ink: Color, modifier: Modifier = Modifier) {
    val colors = SafariTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val widths = remember { mutableStateMapOf<Int, Int>() }
    val gap = with(density) { 4.dp.toPx() }
    val fallback = with(density) { 90.dp.toPx() }

    fun width(i: Int) = widths[i]?.toFloat() ?: fallback
    fun center(i: Int): Float = (0 until i).sumOf { (width(it) + gap).toDouble() }.toFloat() + width(i) / 2f

    val position = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, (labels.size - 1).toFloat())
    val from = position.toInt()
    val to = (from + 1).coerceAtMost(labels.size - 1)
    val part = position - from
    val at = center(from) + (center(to) - center(from)) * part
    val lensWidth = width(from) + (width(to) - width(from)) * part
    val motion = 1f - abs(part - 0.5f) * 2f // 0 at rest, 1 half way
    val lift by animateFloatAsState(if (pager.isScrollInProgress) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "lens")

    val drag = rememberDraggableState { delta ->
        // One name's width of finger travel turns one whole page
        val step = (width(pager.currentPage) + gap).coerceAtLeast(1f)
        pager.dispatchRawDelta(-delta * (pager.layoutInfo.pageSize + pager.layoutInfo.pageSpacing) / step)
    }

    LiquidGlassSurface(shape = CircleShape, elevation = 12.dp, modifier = modifier.height(48.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    state = drag,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        val flick = if (velocity < -600f) 1 else if (velocity > 600f) -1 else 0
                        val rest = pager.currentPage + pager.currentPageOffsetFraction
                        val target = when (flick) {
                            1 -> kotlin.math.floor(rest).toInt() + 1
                            -1 -> kotlin.math.ceil(rest).toInt() - 1
                            else -> rest.roundToInt()
                        }
                        scope.launch { pager.animateScrollToPage(target.coerceIn(0, labels.size - 1)) }
                    }
                )
        ) {
            var trackWidth by remember { mutableFloatStateOf(0f) }
            Box(Modifier.fillMaxSize().onSizeChanged { trackWidth = it.width.toFloat() })
            // The lens
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(with(density) { lensWidth.toDp() })
                    .height(40.dp)
                    .graphicsLayer {
                        scaleX = 1f + 0.28f * motion + 0.04f * lift
                        scaleY = 1f - 0.06f * motion + 0.08f * lift
                    }
                    .clip(CircleShape)
                    .background(
                        if (colors.isDark) Color.White.copy(alpha = 0.22f + 0.1f * lift)
                        else Color.White.copy(alpha = 0.85f)
                    )
                    .border(
                        (0.6f + lift * 0.8f).dp,
                        Brush.linearGradient(listOf(Color.White.copy(0.85f), Color(0x3364B5FF), Color.White.copy(0.45f))),
                        CircleShape
                    )
            )
            labels.forEachIndexed { i, label ->
                val x = trackWidth / 2f + center(i) - at
                val selected = abs(position - i) < 0.5f
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .wrapContentWidth(Alignment.Start, unbounded = true)
                        .onSizeChanged { widths[i] = it.width }
                        .graphicsLayer {
                            translationX = x - size.width / 2f
                            // Names fade out as they reach the ends of the pill
                            val edge = if (trackWidth > 0f) (abs(x - trackWidth / 2f) / (trackWidth / 2f)) else 0f
                            alpha = (1.6f - edge * 1.3f).coerceIn(0f, 1f)
                        }
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { scope.launch { pager.animateScrollToPage(i) } }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = SafariTypography.callout.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (selected) ink else ink.copy(alpha = 0.55f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(
        text,
        style = SafariTypography.caption.copy(fontWeight = FontWeight.Bold),
        color = SafariTheme.colors.secondaryLabel,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
private fun MenuRow(label: String, icon: SafariIcon?, enabled: Boolean = true, bold: Boolean = false, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    DropdownMenuItem(
        enabled = enabled,
        leadingIcon = { if (icon != null) SafariGlyph(icon, colors.label, size = 18.dp) else Spacer(Modifier.size(18.dp)) },
        text = { Text(label, color = colors.label, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal) },
        onClick = onClick
    )
}

@Composable
private fun PrivateIntro() {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SafariGlyph(SafariIcon.PrivateMask, Color(0x99EBEBF5), size = 44.dp)
        Spacer(Modifier.height(14.dp))
        Text("Private Browsing", style = SafariTypography.title3, color = Color(0xCCEBEBF5))
        Spacer(Modifier.height(8.dp))
        Text(
            "Private tabs stay apart from the rest. Once you close one, the pages you visited and what you searched for are not kept.",
            style = SafariTypography.footnote,
            color = Color(0x99EBEBF5),
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabOverviewCard(
    tab: TabItem,
    isActive: Boolean,
    isPrivateMode: Boolean,
    wallpaperId: String,
    thumbnail: Bitmap?,
    favicon: Bitmap?,
    onSelect: () -> Unit,
    zooming: Boolean,
    onBounds: (Rect) -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit
) {
    val colors = SafariTheme.colors
    var dragX by remember { mutableFloatStateOf(0f) }
    var showMenu by remember { mutableStateOf(false) }
    val animX by animateFloatAsState(dragX, SafariMotion.snappySpring, label = "tabCardDrag")
    val cardAlpha = (1f - (abs(animX) / 480f)).coerceIn(0.2f, 1f)

    Box(
        modifier = Modifier
            .liquidPress(grow = 1.03f)
            .offset { IntOffset(animX.roundToInt(), 0) }
            .alpha(cardAlpha)
            .graphicsLayer { rotationZ = (animX / 55f).coerceIn(-6f, 6f) }
            .pointerInput(tab.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                        if (over < 0f) change.consume()
                    }
                    if (first != null && first.isConsumed) {
                        val finished = horizontalDrag(first.id) { change ->
                            dragX = (dragX + change.positionChange().x).coerceAtMost(0f)
                            change.consume()
                        }
                        if (finished && dragX < -150f) onClose() else dragX = 0f
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onSelect,
                    onLongClick = { showMenu = true }
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                    .alpha(if (zooming) 0f else 1f)
                    .shadow(if (isActive) 14.dp else 6.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.cardBackground)
                    .let {
                        if (isActive) it.border(2.dp, Color(0xFF0A84FF), RoundedCornerShape(18.dp))
                        else it.border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    }
            ) {
                if (tab.isStartPage) {
                    Box(Modifier.fillMaxSize()) {
                        SafariWallpaperBackground(wallpaperId = wallpaperId, isPrivate = isPrivateMode)
                        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            SafariGlyph(if (isPrivateMode) SafariIcon.PrivateMask else SafariIcon.Grid3x3, if (isPrivateMode) Color.White else colors.accent, size = 30.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(if (isPrivateMode) "Private" else "Start Page", style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold), color = if (isPrivateMode || wallpaperId == "obsidian") Color.White else colors.label)
                        }
                    }
                } else if (thumbnail != null && !thumbnail.isRecycled) {
                    Image(bitmap = thumbnail.asImageBitmap(), contentDescription = tab.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(colors.secondaryBackground), contentAlignment = Alignment.Center) {
                        SiteMonogramAvatar(title = tab.title, url = tab.url, size = 48.dp, favicon = favicon)
                    }
                }

                // Exact photo-1 frosted circular X close button inside top-right corner
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0x9E26262A))
                        .border(0.5.dp, Color.White.copy(0.28f), CircleShape)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    SafariGlyph(SafariIcon.Close, Color.White, size = 12.dp, strokeWidth = 2.4f)
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                SiteMonogramAvatar(title = tab.title, url = tab.url, size = 16.dp, cornerRadius = 4.dp, favicon = favicon)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (tab.isStartPage) "Start Page" else tab.title,
                    style = SafariTypography.caption.copy(fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium, fontSize = 12.sp),
                    color = colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IosDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(text = { Text(if (tab.isPinned) "Unpin Tab" else "Pin Tab", color = colors.label) }, onClick = { showMenu = false; onTogglePin() })
            DropdownMenuItem(text = { Text("Duplicate Tab", color = colors.label) }, onClick = { showMenu = false; onDuplicate() })
            DropdownMenuItem(text = { Text("Close Tab", color = colors.destructive) }, onClick = { showMenu = false; onClose() })
        }
    }
}

/** Shown in place of private tabs and pages until the user proves who they are. */
@Composable
fun PrivateLockedContent(onUnlock: () -> Unit, onExitPrivate: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(modifier = Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(Color(0x26FFFFFF)), contentAlignment = Alignment.Center) {
                SafariGlyph(SafariIcon.FaceId, Color.White, size = 40.dp)
            }
            Text("Private Browsing is Locked", style = SafariTypography.title2, color = Color.White)
            Text("Unlock with biometrics or device credentials to view your private tabs.", style = SafariTypography.subheadline, color = Color(0xB3EBEBF5))
            Box(
                modifier = Modifier.clip(CircleShape).background(Color.White).iosBounceClick { onUnlock() }.padding(horizontal = 28.dp, vertical = 12.dp)
            ) {
                Text("Unlock", color = Color.Black, style = SafariTypography.headline)
            }
            Text("Switch to Tabs", color = Color(0xFF0A84FF), style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium), modifier = Modifier.iosBounceClick { onExitPrivate() })
        }
    }
}
