package com.ios.safari.ui.screens

import androidx.compose.runtime.key
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.ios.safari.ui.components.holdToDrag
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import com.ios.safari.ui.components.TAB_MAGNIFY
import com.ios.safari.ui.components.rememberLiquidTabs
import com.ios.safari.ui.components.liquidBar
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import com.ios.safari.ui.components.lensGlass
import com.ios.safari.ui.components.lensSource
import com.ios.safari.ui.components.rememberLensSource
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.fillMaxHeight
import com.ios.safari.ui.components.IosAlertDialog
import com.ios.safari.ui.components.FavoriteTile
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.BookmarkItem
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.activity.compose.BackHandler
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
import androidx.compose.animation.core.VectorConverter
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
import com.ios.safari.ui.components.DropdownMenuItem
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.animation.animateBounds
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
    startShots: Map<String, Pair<Boolean, Bitmap>> = emptyMap(),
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
    onMoveTab: (id: String, targetId: String) -> Unit = { _, _ -> },
    onDuplicateTab: (String) -> Unit,
    onCloseAllTabs: () -> Unit,
    onSortTabs: (byWebsite: Boolean) -> Unit,
    onGroupByTopic: () -> Unit = {},
    onRestoreClosedTab: (ClosedTabItem) -> Unit,
    onUnlockPrivate: () -> Unit,
    onExitPrivate: () -> Unit,
    onBookmarkTabs: (List<TabItem>) -> Unit = {},
    glassBlur: Boolean = true,
    autoTopics: Boolean = false,
    onAutoTopics: (Boolean) -> Unit = {},
    onMoveTabToGroup: (tabId: String, groupId: String) -> Unit = { _, _ -> },
    onNewGroupWithTab: (name: String, tabId: String) -> Unit = { _, _ -> },
    onCloseOtherTabs: (keepId: String) -> Unit = {},
    bookmarks: List<BookmarkItem> = emptyList(),
    history: List<HistoryItem> = emptyList(),
    /** Opens the landscape sidebar; null where it is turned off. */
    onSidebar: (() -> Unit)? = null,
    /** The live browser window, which flies to and from the cards in place of a picture. */
    window: com.ios.safari.ui.components.TabWindow? = null,
    /** Puts a tab in the window behind the overview, before it grows out of its card. */
    onShowTab: (String) -> Unit = {},
    /** Adds a tab with the overview still up and says which, so the window can grow from its card. */
    onAddTab: () -> String? = { null },
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    val configuration = com.ios.safari.ui.theme.screenConfiguration()
    // A phone or tablet on its side has one bar on top and wide cards, as Safari does
    val wide = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val phone = configuration.smallestScreenWidthDp < 600
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showClosedMenu by remember { mutableStateOf(false) }
    var showOrganise by remember { mutableStateOf(false) }
    var organiseOpen by remember { mutableStateOf(false) }
    var showDoneMenu by remember { mutableStateOf(false) }
    var groupForTab by remember { mutableStateOf<String?>(null) }
    var plusBounds by remember { mutableStateOf<Rect?>(null) }
    val assistantContext = androidx.compose.ui.platform.LocalContext.current
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { searchQuery = it }
    }
    // What the Start Page shows, for its small previews
    val favoritesFolder = com.ios.safari.ui.components.LocalFavoritesFolder.current
    val startFavorites = remember(bookmarks, favoritesFolder) {
        com.ios.safari.data.startFavorites(bookmarks, favoritesFolder).take(if (wide) 16 else 8)
    }
    val startRecents = remember(history) { history.sortedByDescending { it.visitedAt }.distinctBy { it.url }.take(2) }
    val favoritesTitle = if (groupName == "Tabs") "Favorites" else groupName
    var arrangeOpen by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    // The page shrinks into its card when the overview opens and grows back out when a tab is picked
    val cardBounds = remember { mutableStateMapOf<String, Rect>() }
    var screen by remember { mutableStateOf(Rect.Zero) }
    val zoom = window?.zoom ?: remember { Animatable(0f) } // 0 is the card, 1 is the whole screen
    var zoomTab by remember { mutableStateOf<String?>(null) }
    fun fly(id: String?) {
        zoomTab = id
        window?.tab = id?.takeIf { it != NEW_TAB }
    }
    androidx.compose.runtime.SideEffect {
        window?.card = { id -> cardBounds[id]?.translate(-screen.left, -screen.top) }
    }
    val scope = rememberCoroutineScope()
    // The card being held: it lifts over a dimmed overview while its menu is open
    var holding by remember { mutableStateOf<String?>(null) }
    var liftedId by remember { mutableStateOf<String?>(null) }
    // Closed cards still on their way off the screen
    var flying by remember { mutableStateOf(listOf<FlungCard>()) }
    val lift = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding != null) {
            liftedId = holding
            lift.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 620f))
        } else {
            lift.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f))
            liftedId = null
        }
    }
    // Timed from Safari on iPad
    val zoomSpring = spring<Float>(dampingRatio = 1f, stiffness = 400f)

    fun isStart(id: String?) = allTabs.firstOrNull { it.id == id }?.isStartPage == true
    fun canZoom(id: String) = window != null || thumbnails[id] != null || isStart(id)

    val latestActive by rememberUpdatedState(activeTabId)

    // Waits for a new card to take its place in the grid, then opens it
    suspend fun openWhenPlaced(tabId: String) {
        val placed = withTimeoutOrNull(400) { snapshotFlow { cardBounds[tabId] }.filterNotNull().first() }
        if (placed == null) { onDone(); return }
        // The other cards make room first
        delay(240)
        zoom.snapTo(0f)
        fly(tabId)
        window?.settled = false
        zoom.animateTo(1f, zoomSpring)
        onDone()
    }

    // A new tab grows out of the + button, or on a wide screen out of its own card
    fun newTab() {
        if (window != null) {
            val id = onAddTab()
            if (id != null) { scope.launch { openWhenPlaced(id) }; return }
        }
        if (plusBounds == null) { onNewTab(); return }
        scope.launch {
            zoom.snapTo(0f)
            fly(NEW_TAB)
            zoom.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 380f))
            onNewTab()
        }
    }

    LaunchedEffect(visible) {
        if (!visible) {
            window?.settled = false
            // A window that has arrived stays on top until the overview under it has faded away,
            // or the grid shows again for a moment; one still on its way goes back at once
            if (zoom.value < 1f) window?.tab = null
            showSearchBar = false
            searchQuery = ""
            delay(350)
            fly(null)
            cardBounds.clear()
        } else if (canZoom(activeTabId)) {
            zoom.snapTo(1f)
            fly(activeTabId)
            // While the finger still has the page, the grid waits behind it
            if (window != null) snapshotFlow { window.holding }.first { !it }
            withTimeoutOrNull(500) { snapshotFlow { cardBounds[activeTabId] }.filterNotNull().first() }
            zoom.animateTo(0f, zoomSpring)
            window?.held = null
            window?.settled = true
            fly(null)
        } else window?.settled = true
    }

    fun expand(tabId: String, then: () -> Unit) {
        if (!canZoom(tabId) || cardBounds[tabId] == null) { then(); return }
        scope.launch {
            zoom.snapTo(0f)
            fly(tabId)
            if (window != null) {
                window.settled = false
                if (tabId != activeTabId) {
                    onShowTab(tabId)
                    // Its page takes a frame or two to be on screen
                    withFrameNanos { }
                    withFrameNanos { }
                }
            }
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
                showOrganise = false
                showSearchBar = false
                searchQuery = ""
                if (page != latestStatePage) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (page == 0) onSelectPrivate() else latestGroups.getOrNull(page - 1)?.let { onSelectGroup(it.id) }
                }
            }
        }

        val chrome = com.ios.safari.ui.components.rememberBackdrop(glassBlur, true)
        val barsArrive = Modifier.graphicsLayer {
            alpha = if (zoomTab == null) 1f else 1f - com.ios.safari.ui.components.MenuMorph.smooth(0.1f, 0.7f, zoom.value)
        }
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

        Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { screen = it.boundsInRoot() }.background(bg)) {
            // The grid goes soft behind an empty search field and behind a card that is growing
            val soften = if (window?.holding == true) 24f else if (zoomTab != null) 24f * zoom.value else if (showSearchBar && searchQuery.isBlank()) 18f else 0f
            HorizontalPager(
                state = pager,
                // Groups change from the bottom bar only, never by a swipe over the cards
                userScrollEnabled = false,
                // The groups on either side are built before the swipe, so it starts at once with their cards
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize().backdropSource(chrome)
                    // Behind a window in flight the grid comes up out of the dark, as on iPhone
                    .graphicsLayer { if (window != null && zoomTab != null) alpha = if (window.holding) 0f else 1f - 0.7f * zoom.value.coerceIn(0f, 1f) }
                    .then(if (soften > 0.5f) Modifier.blur(soften.dp) else Modifier),
                pageSpacing = 16.dp
            ) { page ->
                val pageGroup = tabGroups.getOrNull(page - 1)
                val pageTabs = tabsFor(page)
                val q = searchQuery.trim().lowercase()
                val shown = pageTabs.filter { tab ->
                    q.isEmpty() || tab.title.lowercase().contains(q) || tab.url.lowercase().contains(q)
                }.sortedByDescending { it.isPinned }
                // With Organise Tabs on, each topic gets a heading; pinned tabs stay on top
                val sections: List<Pair<String, List<TabItem>>> =
                    if (!autoTopics || page == 0 || q.isNotEmpty()) listOf("" to shown)
                    else listOf("" to shown.filter { it.isPinned }) + shown.filter { !it.isPinned }
                        .groupBy { TabTopicCategorizer.categorize(it) }.toList()
                        .sortedWith(compareBy<Pair<String, List<TabItem>>> { it.first == "General" }.thenByDescending { it.second.size })
                        .map { (topic, list) -> (if (topic == "General") "Other" else topic) to list }

                when {
                    page == 0 && isPrivateMode && isPrivateLocked ->
                        PrivateLockedContent(onUnlock = onUnlockPrivate, onExitPrivate = onExitPrivate)
                    page == 0 && pageTabs.all { it.isStartPage } && pageTabs.size <= 1 -> PrivateIntro()
                    else -> {
                    val gridState = rememberLazyGridState(
                        initialFirstVisibleItemIndex = run {
                            val at = shown.indexOfFirst { it.id == activeTabId }
                            val title = if (pageGroup != null && !pageGroup.isBuiltIn) 1 else 0
                            // Keep a row above the current one, as Safari does
                            val most = if (!wide) 2 else if (configuration.screenWidthDp >= 800) 4 else 3
                            val across = if (wide) shown.size.coerceIn(1, most) else most
                            if (at < across * 2) 0 else title + (at / across - 1) * across
                        }
                    )
                    val drag = remember { com.ios.safari.ui.components.TabDrag() }
                    var gridBounds by remember { mutableStateOf(Rect.Zero) }
                    val density = LocalDensity.current.density
                    // Dragged to the top or bottom, the grid scrolls on
                    LaunchedEffect(drag.id) {
                        val edge = gridBounds.height * 0.14f
                        while (drag.id != null) {
                            withFrameNanos { }
                            val y = drag.point.y
                            val step = when {
                                y < gridBounds.top + edge -> -14f
                                y > gridBounds.bottom - edge -> 14f
                                else -> 0f
                            }
                            if (step != 0f) gridState.scrollBy(step * density)
                        }
                    }
                    val most = if (!wide) 2 else if (configuration.screenWidthDp >= 800) 4 else 3
                    // On iPad one tab is shown large, two share the width, and from four they stay one size
                    val columns = if (wide && !autoTopics) shown.size.coerceIn(1, most) else most
                    val single = if (!wide) 0.dp else minOf(
                        configuration.screenWidthDp.dp * 0.66f,
                        // What the grid really has, less its padding and the name under the card
                        ((if (gridBounds.height > 0f) (gridBounds.height / density).dp else configuration.screenHeightDp.dp - 24.dp) -
                            statusBarTop - navBarBottom - 72.dp - 16.dp - 44.dp) * 1.6f
                    )
                    // A new card may be below the fold
                    var count by remember { mutableIntStateOf(shown.size) }
                    LaunchedEffect(shown.size) {
                        if (shown.size > count && shown.size > columns) gridState.animateScrollToItem(Int.MAX_VALUE / 2)
                        count = shown.size
                    }
                    val sides = if (wide) com.ios.safari.ui.components.landscapeSideInset() + 14.dp else 16.dp
                    LookaheadScope {
                    val reflow = this
                    LazyVerticalGrid(
                        state = gridState,
                        flingBehavior = com.ios.safari.ui.components.rememberIosFling(),
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize().onGloballyPositioned { gridBounds = it.boundsInRoot() },
                        contentPadding = PaddingValues(
                            start = sides,
                            end = sides,
                            top = statusBarTop + if (wide) 72.dp else 64.dp,
                            bottom = navBarBottom + if (wide) 16.dp else 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (wide) 14.dp else 16.dp)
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
                        sections.forEach { (heading, list) ->
                        if (heading.isNotEmpty()) item(key = "topic-$heading", span = { GridItemSpan(maxLineSpan) }) {
                            Text(heading, style = SafariTypography.headline, color = if (page == 0) Color.White else colors.label, modifier = Modifier.animateItem().padding(start = 4.dp))
                        }
                        // A tab on its own is shown large and centred, as Safari does
                        val alone = sections.sumOf { it.second.size } == 1
                        items(list, key = { it.id }, span = { GridItemSpan(if (alone) maxLineSpan else 1) }) { tab ->
                            val shape = if (!wide) 0.712f else 1.6f
                            val host = BrowserUtils.extractHost(tab.url)
                            // Cards slide into the gap a closed tab leaves
                            val dragged = drag.id == tab.id
                            var menuAsked by remember(tab.id) { mutableIntStateOf(0) }
                            var swiping by remember(tab.id) { mutableStateOf(false) }
                            val slot = remember(tab.id) { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
                            val canDrag = !selecting && q.isEmpty() && list.size > 1
                            val settle = remember(tab.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
                            Box(Modifier.animateItem(
                                // On a wide screen a new card waits for the others to make room
                                fadeInSpec = if (wide) tween(140, delayMillis = 220) else spring(stiffness = 400f),
                                fadeOutSpec = tween(110),
                                // animateBounds below moves the cards, and resizes them
                                placementSpec = null
                            ).zIndex(if (dragged || swiping) 1f else 0f).then(
                                if (!alone) Modifier else if (wide) Modifier.wrapContentWidth().width(single) else Modifier.padding(horizontal = 64.dp)
                            ).then(
                                if (dragged) Modifier else Modifier.animateBounds(
                                    reflow,
                                    boundsTransform = { _, _ -> spring(dampingRatio = 1f, stiffness = 440f) }
                                    // Never animateMotionFrameOfReference: every card would chase the grid's
                                    // own movement (scroll, bounce, group change) on a spring of its own
                                )
                            ).onGloballyPositioned { slot[0] = it; drag.slots[tab.id] = it.boundsInRoot() }
                                .then(
                                    if (selecting) Modifier else Modifier.holdToDrag(
                                        key = tab.id to canDrag,
                                        coordinates = { slot[0] },
                                        onLift = { up -> if (up) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); holding = tab.id } else if (holding == tab.id) holding = null },
                                        onDrag = { at ->
                                            if (canDrag) {
                                                // The raised copy and its dimming make way for the card itself
                                                holding = null
                                                liftedId = null
                                                drag.start(tab.id, at)
                                            }
                                        },
                                        onMoved = { at ->
                                            drag.moveTo(at)
                                            // Only among its own kind: pinned stay with pinned, a topic with its topic
                                            drag.target(list.filter { it.isPinned == tab.isPinned }.map { it.id })?.let { other ->
                                                // Moving the first card in view would otherwise scroll the grid after it
                                                gridState.requestScrollToItem(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onMoveTab(tab.id, other)
                                            }
                                        },
                                        onDrop = {
                                            // Let go, it springs into its slot
                                            val from = drag.shift(tab.id)
                                            drag.end()
                                            scope.launch {
                                                settle.snapTo(from)
                                                settle.animateTo(Offset.Zero, spring(dampingRatio = 1f, stiffness = 440f))
                                            }
                                        },
                                        onMenu = { menuAsked++ }
                                    )
                                )
                            ) {
                            Box(Modifier.graphicsLayer {
                                val shift = drag.shift(tab.id) + settle.value
                                translationX = shift.x
                                translationY = shift.y
                                // Carried over the others it is a little see-through
                                if (dragged) { scaleX = 1.06f; scaleY = 1.06f; alpha = 0.8f }
                            }) {
                                TabOverviewCard(
                                    tab = tab,
                                    cardShape = shape,
                                    isActive = tab.id == activeTabId,
                                    isPrivateMode = page == 0,
                                    wallpaperId = wallpaperId,
                                    thumbnail = thumbnails[tab.id],
                                    favicon = faviconsByTab[tab.id] ?: faviconsByHost[host],
                                    onSelect = {
                                        if (selecting) picked = if (tab.id in picked) picked - tab.id else picked + tab.id
                                        else expand(tab.id) { onSelectTab(tab.id) }
                                    },
                                    zooming = zoomTab == tab.id || (liftedId == tab.id && !dragged),
                                    menuAsked = menuAsked,
                                    onSwiping = { swiping = it },
                                    onFling = { flying = flying + it },
                                    dragged = dragged,
                                    onHeld = { held -> if (held) holding = tab.id else if (holding == tab.id) holding = null },
                                    onBounds = { cardBounds[tab.id] = it },
                                    onClose = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val last = window != null && !selecting && q.isEmpty() && pageTabs.size == 1
                                        onCloseTab(tab.id)
                                        // Nothing left to look at, so on to the new Start Page, as on iPad
                                        if (last) scope.launch {
                                            withTimeoutOrNull(300) { snapshotFlow { latestActive }.first { it != tab.id } }
                                            if (latestActive != tab.id) openWhenPlaced(latestActive)
                                        }
                                    },
                                    onTogglePin = { onTogglePin(tab.id) },
                                    onDuplicate = { onDuplicateTab(tab.id) },
                                    groups = if (tab.isPrivate) emptyList() else tabGroups,
                                    tabCount = allTabs.count { !it.isPrivate && it.groupId == TabItem.DEFAULT_GROUP_ID },
                                    onSelectTabs = { picked = setOf(tab.id); selecting = true },
                                    onMoveToGroup = { onMoveTabToGroup(tab.id, it) },
                                    onNewGroup = { groupForTab = tab.id },
                                    canCloseOthers = list.size > 1 || sections.sumOf { it.second.size } > 1,
                                    onCloseOthers = { onCloseOtherTabs(tab.id) },
                                    onAskAssistant = {
                                        runCatching {
                                            assistantContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VOICE_COMMAND).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    },
                                    startPage = {
                                        // The picture of the page as it was left, so a tab lands in its card without changing
                                        val shot = startShots[tab.id]?.takeIf { it.first == colors.isDark && !wide }?.second
                                        if (shot != null) Image(shot.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                                        else MiniStartPage(wallpaperId, page == 0, favoritesTitle, startFavorites, startRecents, faviconsByHost)
                                    }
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
                    }
                    }
                }
            }

            androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.components.LocalChromeBackdrop provides chrome) {
            val moreButton: @Composable () -> Unit = {
                    Box {
                        LiquidGlassCircleButton(onClick = { arrangeOpen = false; showMoreMenu = true }, size = if (wide) 48.dp else 44.dp) {
                            SafariGlyph(if (wide) SafariIcon.Ellipsis else SafariIcon.EllipsisCircle, onPage, size = 21.dp)
                        }
                        IosDropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            val pages = current.filter { !it.isStartPage }
                            val dim = if (arrangeOpen) 0.38f else 1f
                            Column(Modifier.alpha(dim)) {
                                MenuRow("Manage Tab Groups", SafariIcon.TabGroups, enabled = !arrangeOpen) { showMoreMenu = false; onOpenTabGroups() }
                                MenuRow("Select Tabs", SafariIcon.CheckCircle, enabled = !arrangeOpen) { showMoreMenu = false; picked = emptySet(); selecting = true }
                                // In landscape there is no filter button on the bar, so topics are switched here
                                if (wide && mainGroup && !privatePage) {
                                    MenuRow("Automatically Create Topics", if (autoTopics) SafariIcon.Check else SafariIcon.FilterLines, enabled = !arrangeOpen) {
                                        showMoreMenu = false
                                        onAutoTopics(!autoTopics)
                                    }
                                }
                            }
                            IosDivider()
                            // Opens in place, as the iOS submenu does
                            Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
                                MenuRow("Arrange Tabs By", SafariIcon.Sort, bold = arrangeOpen, trailing = if (arrangeOpen) SafariIcon.ChevronDown else SafariIcon.ChevronRight) {
                                    arrangeOpen = !arrangeOpen
                                }
                                if (arrangeOpen) {
                                    MenuRow("Arrange Tabs By Title", SafariIcon.Reader) { showMoreMenu = false; onSortTabs(false) }
                                    MenuRow("Arrange Tabs By Website", SafariIcon.Globe) { showMoreMenu = false; onSortTabs(true) }
                                }
                            }
                            if (!arrangeOpen) {
                                MenuRow(if (pages.size == 1) "Copy Link" else "Copy ${pages.size} Links", SafariIcon.Link, enabled = pages.isNotEmpty()) {
                                    showMoreMenu = false
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(pages.joinToString("\n") { it.url }))
                                }
                                MenuRow(if (pages.size == 1) "Add Bookmark for Tab" else "Add Bookmarks for ${pages.size} Tabs", SafariIcon.AddBookmark, enabled = pages.isNotEmpty()) {
                                    showMoreMenu = false
                                    onBookmarkTabs(pages)
                                }
                            }
                        }
                    }
            }
            val doneMenu: @Composable () -> Unit = {
                            IosDropdownMenu(expanded = showDoneMenu, onDismissRequest = { showDoneMenu = false }) {
                                MenuRow(if (privatePage) "Close All Private Tabs" else "Close All ${current.size} Tabs", SafariIcon.Close, tint = colors.destructive) {
                                    showDoneMenu = false
                                    onCloseAllTabs()
                                }
                            }
            }
            val closedMenu: @Composable () -> Unit = {
                            IosDropdownMenu(expanded = showClosedMenu, onDismissRequest = { showClosedMenu = false }) {
                                MenuHeading("Recently Closed Tabs")
                                closedTabs.take(6).forEach { closed ->
                                    DropdownMenuItem(text = { Text(closed.title, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { showClosedMenu = false; onRestoreClosedTab(closed) })
                                }
                            }
            }
            val groupLabels = listOf("Private") + tabGroups.map { grp ->
                if (grp.isBuiltIn) {
                    val count = allTabs.count { !it.isPrivate && it.groupId == grp.id }
                    val only = allTabs.singleOrNull { !it.isPrivate && it.groupId == grp.id }
                    if (only?.isStartPage == true) "Start Page" else "$count ${if (count == 1) "Tab" else "Tabs"}"
                } else grp.name
            }
            val searchButton: @Composable () -> Unit = {
                        LiquidGlassCircleButton(
                            onClick = { showSearchBar = !showSearchBar; searchQuery = "" },
                            size = 44.dp,
                            tintColor = if (showSearchBar) colors.accent else null
                        ) {
                            SafariGlyph(SafariIcon.Search, if (showSearchBar) Color.White else onPage, size = 20.dp)
                        }
            }
            val organiseButton: @Composable () -> Unit = {
                        AnimatedVisibility(
                            visible = mainGroup && !privatePage,
                            enter = fadeIn() + scaleIn(initialScale = 0.4f),
                            exit = fadeOut() + scaleOut(targetScale = 0.4f)
                        ) {
                            Box {
                                LiquidGlassCircleButton(onClick = { organiseOpen = false; showOrganise = true }, size = 44.dp) {
                                    SafariGlyph(SafariIcon.FilterLines, colors.label, size = 20.dp)
                                }
                                IosDropdownMenu(expanded = showOrganise, onDismissRequest = { showOrganise = false }) {
                                    Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
                                        DropdownMenuItem(
                                            leadingIcon = { SafariGlyph(SafariIcon.TabGroups, colors.label, size = 18.dp) },
                                            text = {
                                                Column {
                                                    Text("Organise Tabs", color = colors.label)
                                                    Text(if (autoTopics) "Automatically" else "Never", style = SafariTypography.caption, color = colors.secondaryLabel)
                                                }
                                            },
                                            trailingIcon = { SafariGlyph(if (organiseOpen) SafariIcon.ChevronDown else SafariIcon.ChevronRight, colors.secondaryLabel, size = 14.dp) },
                                            onClick = { organiseOpen = !organiseOpen }
                                        )
                                        if (organiseOpen) {
                                            IosDivider()
                                            DropdownMenuItem(
                                                leadingIcon = { if (autoTopics) SafariGlyph(SafariIcon.Check, colors.label, size = 18.dp) else Spacer(Modifier.size(18.dp)) },
                                                text = {
                                                    Column(Modifier.padding(vertical = 6.dp)) {
                                                        Text("Automatically Create Topics", color = colors.label)
                                                        Text("Safari groups related tabs into topics.", style = SafariTypography.caption, color = colors.secondaryLabel)
                                                    }
                                                },
                                                onClick = { onAutoTopics(true); showOrganise = false }
                                            )
                                            MenuRow("Never", if (autoTopics) null else SafariIcon.Check) { onAutoTopics(false); showOrganise = false }
                                        }
                                    }
                                }
                            }
                        }
            }
            // [ + ]  [ Private | 18 Tabs | group … ]  [ ✓ ]. The two circles melt away while sliding.
            var sliding by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                snapshotFlow { pager.isScrollInProgress }.collectLatest { moving ->
                    if (moving) sliding = true else { delay(900); sliding = false }
                }
            }
            val addTab: () -> Unit = {
                if (selecting) { selecting = false; picked = emptySet() }
                else if (pager.currentPage != statePage) {
                    if (privatePage) onSelectPrivate() else group?.let { onSelectGroup(it.id) }
                } else newTab()
            }
            val doneButton: @Composable () -> Unit = {
                        Box {
                            LiquidGlassSurface(
                                shape = CircleShape,
                                elevation = 12.dp,
                                tintColor = Color(0xFF0A84FF),
                                modifier = Modifier
                                    .liquidPress()
                                    .size(48.dp)
                                    .combinedClickable(
                                        onClick = {
                                            if (selecting) { selecting = false; picked = emptySet() }
                                            else {
                                                if (pager.currentPage != statePage) {
                                                    if (privatePage) onSelectPrivate() else group?.let { onSelectGroup(it.id) }
                                                }
                                                expand(activeTabId, onDone)
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showDoneMenu = true
                                        }
                                    )
                            ) {
                                // The glass alone lets a light page wash the blue out
                                Box(Modifier.fillMaxSize().background(Color(0xFF0A84FF).copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                                    SafariGlyph(SafariIcon.Check, Color.White, size = 22.dp, strokeWidth = 2.4f)
                                }
                            }
                            doneMenu()
                        }
            }
            val groupRow: @Composable (Modifier, Boolean) -> Unit = { rowModifier, buttons ->
                Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
                    val bud = spring<IntSize>(dampingRatio = 0.72f, stiffness = 340f)
                    AnimatedVisibility(
                        visible = buttons && (!sliding || selecting),
                        enter = expandHorizontally(bud, clip = false) + scaleIn(initialScale = 0.3f) + fadeIn(),
                        exit = shrinkHorizontally(bud, clip = false) + scaleOut(targetScale = 0.3f) + fadeOut()
                    ) {
                        Box(Modifier.padding(end = 10.dp)) {
                            LiquidGlassSurface(
                                shape = CircleShape,
                                elevation = 12.dp,
                                modifier = Modifier
                                    .liquidPress()
                                    .size(48.dp)
                                    .onGloballyPositioned { plusBounds = it.boundsInRoot() }
                                    .combinedClickable(
                                        onClick = addTab,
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
                            closedMenu()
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
                        GroupCarousel(groupLabels, pager, onPage, Modifier.weight(1f))
                    }

                    AnimatedVisibility(
                        visible = buttons && (!sliding || selecting),
                        enter = expandHorizontally(bud, clip = false) + scaleIn(initialScale = 0.3f) + fadeIn(),
                        exit = shrinkHorizontally(bud, clip = false) + scaleOut(targetScale = 0.3f) + fadeOut()
                    ) {
                        Box(Modifier.padding(start = 10.dp)) { doneButton() }
                    }
                }
            }

            // On its side the portrait's own controls share one row at the top
            if (wide) {
                val sides = com.ios.safari.ui.components.landscapeSideInset() + 12.dp
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .then(barsArrive)
                        .background(Brush.verticalGradient(0f to bg, 0.5f to bg.copy(0.85f), 1f to Color.Transparent))
                        .statusBarsPadding()
                        .padding(start = sides, end = sides, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // As Safari on iPad: sidebar, menu, the groups, then new tab with search, and done
                    onSidebar?.let { open ->
                        LiquidGlassCircleButton(onClick = { open(); expand(activeTabId, onDone) }, size = 48.dp) {
                            SafariGlyph(SafariIcon.VerticalTabs, onPage, size = 21.dp)
                        }
                    }
                    moreButton()
                    groupRow(Modifier.weight(1f), false)
                    LiquidGlassSurface(shape = CircleShape, elevation = 12.dp, modifier = Modifier.liquidPress().height(48.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Box(
                                    Modifier.size(52.dp, 48.dp).clip(CircleShape)
                                        .onGloballyPositioned { plusBounds = it.boundsInRoot() }
                                        .combinedClickable(
                                            onClick = addTab,
                                            onLongClick = {
                                                if (closedTabs.isNotEmpty()) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    showClosedMenu = true
                                                }
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(if (selecting) SafariIcon.Close else SafariIcon.Plus, onPage, size = 22.dp, strokeWidth = 2.0f)
                                }
                                closedMenu()
                            }
                            Box(
                                Modifier.size(52.dp, 48.dp).clip(CircleShape).clickable { showSearchBar = !showSearchBar; searchQuery = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                SafariGlyph(SafariIcon.Search, if (showSearchBar) colors.accent else onPage, size = 21.dp)
                            }
                        }
                    }
                    doneButton()
                }
            }

            // Top: search and filter on the left, the menu on the right
            if (!wide) Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .then(barsArrive)
                    // Solid behind the clock and status icons, so cards don't crowd them
                    .background(Brush.verticalGradient(0f to bg, 0.4f to bg.copy(0.9f), 1f to Color.Transparent))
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
                        searchButton()
                        organiseButton()
                    }

                    moreButton()

                }

            }

            AnimatedVisibility(
                visible = showSearchBar,
                enter = fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 340f)) { it },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(180)) { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                BackHandler { showSearchBar = false; searchQuery = "" }
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassSurface(shape = CircleShape, elevation = 8.dp, modifier = Modifier.weight(1f).height(44.dp)) {
                        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 17.dp)
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = SafariTypography.body.copy(color = onPage),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.weight(1f).focusRequester(focus),
                                decorationBox = { inner -> Box { if (searchQuery.isEmpty()) Text("Search Tabs", style = SafariTypography.body, color = colors.tertiaryLabel); inner() } }
                            )
                            SafariGlyph(
                                if (searchQuery.isEmpty()) SafariIcon.Mic else SafariIcon.CloseCircle,
                                colors.secondaryLabel,
                                size = 18.dp,
                                modifier = Modifier.clickable {
                                    if (searchQuery.isNotEmpty()) searchQuery = ""
                                    else runCatching {
                                        voice.launch(
                                            android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                                        )
                                    }
                                }
                            )
                        }
                    }
                    LiquidGlassCircleButton(onClick = { showSearchBar = false; searchQuery = "" }, size = 44.dp) {
                        SafariGlyph(SafariIcon.Close, onPage, size = 20.dp, strokeWidth = 2f)
                    }
                }
            }

            if (!wide) Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .alpha(if (showSearchBar) 0f else 1f)
                    .then(barsArrive)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, bg.copy(0.65f), bg.copy(0.92f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                groupRow(Modifier.fillMaxWidth(), true)
            }
            }

            flying.forEach { card ->
                key(card) { FlyingCard(card, screen.topLeft) { flying = flying - card } }
            }

            val raised = liftedId?.takeIf { screen.width > 0f }
            val raisedAt = raised?.let { cardBounds[it] }
            if (raised != null && raisedAt != null) {
                val density = LocalDensity.current
                val at = raisedAt.translate(-screen.left, -screen.top)
                val p = lift.value
                val picture = thumbnails[raised]
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f * p.coerceIn(0f, 1f))))
                val flying = Modifier
                    .offset { IntOffset(at.left.roundToInt(), at.top.roundToInt()) }
                    .size(with(density) { at.width.toDp() }, with(density) { at.height.toDp() })
                    .graphicsLayer {
                        // It swells a little and leans in from the screen's edge
                        scaleX = 1f + 0.05f * p
                        scaleY = 1f + 0.05f * p
                        translationX = (if (at.center.x > screen.width / 2f) -13f else 13f).dp.toPx() * p
                    }
                    .shadow((22 * p.coerceIn(0f, 1f)).dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.cardBackground)
                if (isStart(raised)) {
                    Box(flying) { MiniStartPage(wallpaperId, isPrivateMode, favoritesTitle, startFavorites, startRecents, faviconsByHost) }
                } else if (picture != null && !picture.isRecycled) {
                    Image(picture.asImageBitmap(), null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = flying)
                } else {
                    Box(flying, contentAlignment = Alignment.Center) {
                        allTabs.firstOrNull { it.id == raised }?.let {
                            SiteMonogramAvatar(title = it.title, url = it.url, size = 48.dp, favicon = faviconsByTab[it.id])
                        }
                    }
                }
            }

            // With the live window flying, only a brand new tab still needs drawing
            val zooming = zoomTab?.takeIf { window == null || it == NEW_TAB }
            val picture = zooming?.let { thumbnails[it] }
            val card = zooming?.let { if (it == NEW_TAB) nextSlot(cardBounds.values, screen) ?: plusBounds else cardBounds[it] }
            val drawStart = zooming != null && picture == null && (zooming == NEW_TAB || isStart(zooming))
            if (((picture != null && !picture.isRecycled) || drawStart) && screen.width > 0f) {
                val density = LocalDensity.current
                val t = zoom.value
                // Before the card has been laid out, the picture still fills the screen
                val from = card?.translate(-screen.left, -screen.top)
                // A web page sits below the status bar, so that is where its picture has to end up
                val pageTop = if (picture == null) 0f else with(density) { statusBarTop.toPx() }
                val pageHeight = if (picture == null) screen.height
                    else minOf(screen.width * picture.height / picture.width, screen.height - pageTop)
                val left = if (from == null) 0f else from.left * (1 - t)
                val top = if (from == null) pageTop else from.top + (pageTop - from.top) * t
                val width = if (from == null) screen.width else from.width + (screen.width - from.width) * t
                val height = if (from == null) pageHeight else from.height + (pageHeight - from.height) * t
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
                    Box(flying) { MiniStartPage(wallpaperId, isPrivateMode, favoritesTitle, startFavorites, startRecents, faviconsByHost) }
                }
            }
            groupForTab?.let { id ->
                var name by remember(id) { mutableStateOf("") }
                // This screen is part of what the app's pop-up blur records, so a dialog drawn in it
                // that blurred that recording would draw itself until the render thread crashed.
                // It blurs the tab grid beside it instead.
                androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.components.LocalBackdrop provides chrome) {
                    IosAlertDialog(
                        title = "New Tab Group",
                        message = "Enter a name for this group.",
                        confirmText = "Save",
                        onConfirm = { onNewGroupWithTab(name, id); groupForTab = null },
                        onDismiss = { groupForTab = null },
                        customContent = {
                            BasicTextField(
                                name, { name = it }, singleLine = true,
                                textStyle = SafariTypography.body.copy(color = colors.label),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.pillBackground).padding(12.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}

private const val NEW_TAB = "new-tab"

/** Where the card after the last visible one will sit, or null if that is off the screen. */
private fun nextSlot(cards: Collection<Rect>, screen: Rect): Rect? {
    val last = cards.maxByOrNull { it.top * 10_000f + it.left } ?: return null
    val left = cards.minOf { it.left }
    val gap = last.width * 0.06f
    val slot = if (last.left - left < last.width / 2) last.translate(last.width + gap, 0f)
    else last.translate(left - last.left, last.height * 1.14f)
    return slot.takeIf { it.top < screen.bottom - it.height / 2 }
}

/** The Start Page drawn small, for tab cards and for a tab that is opening. */
@Composable
private fun MiniStartPage(
    wallpaperId: String,
    isPrivate: Boolean,
    title: String,
    favorites: List<BookmarkItem>,
    recents: List<HistoryItem>,
    favicons: Map<String, Bitmap>
) {
    val tone = com.ios.safari.ui.components.wallpaperTone(wallpaperId, SafariTheme.colors.isDark).takeUnless { isPrivate }
    if (tone == null) {
        MiniStartPageContent(wallpaperId, isPrivate, title, favorites, recents, favicons)
    } else {
        com.ios.safari.ui.theme.ProvideSafariTheme(appearanceMode = if (tone) "dark" else "light", isPrivate = false) {
            MiniStartPageContent(wallpaperId, isPrivate, title, favorites, recents, favicons)
        }
    }
}

@Composable
private fun MiniStartPageContent(
    wallpaperId: String,
    isPrivate: Boolean,
    title: String,
    favorites: List<BookmarkItem>,
    recents: List<HistoryItem>,
    favicons: Map<String, Bitmap>
) {
    val colors = SafariTheme.colors
    val ink = if (isPrivate) Color.White else colors.label
    // Same sizes and places as the real Start Page, so a growing tab turns into it without a jump
    val configuration = com.ios.safari.ui.theme.screenConfiguration()
    val screenDp = configuration.screenWidthDp.dp
    val wide = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val sides = if (wide) com.ios.safari.ui.components.landscapeSideInset() + 24.dp else 16.dp
    val columns = if (wide) 8 else 4
    val tile = if (wide) 52.dp else 62.dp
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        SafariWallpaperBackground(wallpaperId = wallpaperId, isPrivate = isPrivate)
        // Laid out at phone width and then shrunk as one piece, so it stays in proportion
        val scale = maxWidth / screenDp
        Column(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(screenDp, screenDp * 2.2f)
                .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
                .padding(start = sides, end = sides, top = statusBar + 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isPrivate) {
                Text("Private Browsing", style = SafariTypography.title2, color = ink)
                return@Column
            }
            Row(
                Modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(colors.pillBackground).padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(SafariIcon.Grid3x3, SafariIcon.Book, SafariIcon.Glasses, SafariIcon.Clock).forEachIndexed { i, icon ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (i == 0) Color.White.copy(alpha = if (colors.isDark) 0.26f else 0.8f) else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) { SafariGlyph(icon, ink, size = 19.dp) }
                }
            }
            Text(title, style = SafariTypography.title2, color = ink)
            favorites.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { item ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            FavoriteTile(item.title, item.url, favicons[BrowserUtils.extractHost(item.url)], tile)
                            Spacer(Modifier.height(6.dp))
                            Text(item.title, style = SafariTypography.caption, color = ink, maxLines = 1)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (recents.isNotEmpty()) {
                Text("Recently Viewed", style = SafariTypography.title2, color = ink)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    recents.forEach { item ->
                        Column(
                            Modifier.weight(1f).height(140.dp).clip(RoundedCornerShape(20.dp))
                                // The same fill as the real card, so it matches over a coloured page
                                .background(if (ink == Color.White) Color(0x80241A22) else if (colors.isDark) Color(0xE61E1E22) else Color(0xE8FFFFFF))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SiteMonogramAvatar(title = item.title, url = item.url, size = 30.dp, cornerRadius = 8.dp, favicon = favicons[BrowserUtils.extractHost(item.url)])
                            Text(item.title, style = SafariTypography.subheadline, color = colors.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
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

    // The same glass as the Start Page's bar: it lifts as soon as a finger is down, or while pages turn
    val glass = rememberLiquidTabs(1, 0)
    val frame = glass.frame
    var finger by remember { mutableStateOf<Offset?>(null) }
    val turning by pager.interactionSource.collectIsDraggedAsState()
    val held = finger != null || turning
    LaunchedEffect(glass, held) {
        val at = finger ?: Offset.Zero
        with(density) {
            if (held) glass.motion.press(at.x.toDp().value, at.y.toDp().value) else glass.motion.release(true)
        }
        glass.kick()
    }

    // One swipe turns one group at most, however far the finger goes
    var startPage by remember { mutableIntStateOf(0) }
    val drag = rememberDraggableState { delta ->
        // One name's width of finger travel turns one whole page
        val step = (width(pager.currentPage) + gap).coerceAtLeast(1f)
        val page = (pager.layoutInfo.pageSize + pager.layoutInfo.pageSpacing).toFloat()
        val now = (pager.currentPage + pager.currentPageOffsetFraction) * page
        val to = (now - delta * page / step).coerceIn((startPage - 1) * page, (startPage + 1) * page)
        pager.dispatchRawDelta(to - now)
    }

    Box(
        modifier.height(48.dp).liquidBar(glass)
            .onSizeChanged { with(density) { glass.motion.layout(it.width.toDp().value, it.height.toDp().value); glass.show() } }
    ) {
        LiquidGlassSurface(shape = CircleShape, elevation = 12.dp, modifier = Modifier.matchParentSize()) {}
        Box(
            Modifier
                .fillMaxSize()
                // Only watches: the drag and the taps below still get the finger
                .pointerInput(glass) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        finger = down.position
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.firstOrNull { it.id == down.id }?.let {
                                    glass.motion.move(it.position.x.toDp().value, it.position.y.toDp().value)
                                    glass.kick()
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            finger = null
                        }
                    }
                }
                .draggable(
                    state = drag,
                    orientation = Orientation.Horizontal,
                    onDragStarted = { startPage = pager.settledPage },
                    onDragStopped = { velocity ->
                        val flick = if (velocity < -600f) 1 else if (velocity > 600f) -1 else 0
                        val rest = pager.currentPage + pager.currentPageOffsetFraction
                        val target = when (flick) {
                            1 -> kotlin.math.floor(rest).toInt() + 1
                            -1 -> kotlin.math.ceil(rest).toInt() - 1
                            else -> rest.roundToInt()
                        }
                        scope.launch { pager.animateScrollToPage(target.coerceIn(startPage - 1, startPage + 1).coerceIn(0, labels.size - 1)) }
                    }
                )
        ) {
            var trackWidth by remember { mutableFloatStateOf(0f) }
            Box(Modifier.fillMaxSize().onSizeChanged { trackWidth = it.width.toFloat() })
            val behind = rememberLensSource()
            // The lens: a pill at rest, clear and taller than the bar while held, as on the Start Page
            // The Clear to Tinted slider sets how solid the pill is
            // White would vanish into the light bar, so there the pill is a soft grey, as on iPhone
            val resting = if (colors.isDark) {
                Color.White.copy(alpha = (0.26f + 0.3f * (colors.liquidGlassTint - 0.42f)).coerceIn(0.08f, 1f))
            } else {
                Color(0xFF787880).copy(alpha = (0.15f + 0.15f * (colors.liquidGlassTint - 0.42f)).coerceIn(0.08f, 0.26f))
            }
            Box(
                Modifier
                    .align(Alignment.Center)
                    .zIndex(if (frame.up > 0.05f) 1f else -1f)
                    .layout { measurable, constraints ->
                        val grow = frame.lensGrow.dp.toPx()
                        val w = (lensWidth + grow).roundToInt().coerceAtLeast(0)
                        // Inset at rest, and no taller than the bar while held, as on iPhone
                        val h = (38.dp.toPx() + 10.dp.toPx() * frame.up.coerceIn(0f, 1f)).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        // Takes no more room than the bar, so it can stand proud of it
                        val tall = h.coerceAtMost(constraints.maxHeight)
                        layout(w, tall) { placeable.place(0, (tall - h) / 2) }
                    }
                    .graphicsLayer {
                        scaleX = 1f + 0.1f * motion
                        scaleY = 1f - 0.05f * motion
                    }
                    .shadow((8f * frame.up).dp, CircleShape)
                    .clip(CircleShape)
                    .background(resting.copy(alpha = resting.alpha * (1f - 0.8f * frame.up)))
                    .lensGlass(behind, { glass.frame.up }, if (colors.isDark) Color(0xFF3A3A3E) else Color(0xFFF4F4F6))
                    .border(
                        (0.6f + 0.6f * frame.up).dp,
                        Color.White.copy(alpha = ((if (colors.isDark) 0.2f else 0.55f) + 0.35f * frame.up).coerceAtMost(1f)),
                        CircleShape
                    )
            )
            // Names are cut at the ends of the bar; the lens is not
            Box(
                Modifier.fillMaxSize().clip(CircleShape)
                    // As on iPhone the text itself dims towards each end, letter by letter
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val fade = (56.dp.toPx() / size.width.coerceAtLeast(1f)).coerceAtMost(0.3f)
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Black.copy(alpha = 0.3f), fade to Color.Black,
                                1f - fade to Color.Black, 1f to Color.Black.copy(alpha = 0.3f)
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .lensSource(behind)
            ) {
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
                                // What the lens is over is magnified by it
                                val swell = if (selected) 1f + TAB_MAGNIFY * glass.frame.lift else 1f
                                scaleX = swell
                                scaleY = swell
                            }
                            .height(40.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = com.ios.safari.ui.components.IosIndication.Glow
                            ) { scope.launch { pager.animateScrollToPage(i) } }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = SafariTypography.callout.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                            color = if (selected) ink else ink.copy(alpha = 0.45f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
private fun MenuRow(
    label: String,
    icon: SafariIcon?,
    enabled: Boolean = true,
    bold: Boolean = false,
    tint: Color? = null,
    trailing: SafariIcon? = null,
    onClick: () -> Unit
) {
    val colors = SafariTheme.colors
    DropdownMenuItem(
        enabled = enabled,
        leadingIcon = { if (icon != null) SafariGlyph(icon, tint ?: colors.label, size = 18.dp) else Spacer(Modifier.size(18.dp)) },
        trailingIcon = trailing?.let { { SafariGlyph(it, colors.secondaryLabel, size = 14.dp) } },
        text = { Text(label, color = tint ?: colors.label, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal) },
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
    onDuplicate: () -> Unit,
    groups: List<TabGroup>,
    tabCount: Int,
    onSelectTabs: () -> Unit,
    onMoveToGroup: (String) -> Unit,
    onNewGroup: () -> Unit,
    canCloseOthers: Boolean,
    onCloseOthers: () -> Unit,
    onAskAssistant: () -> Unit,
    onHeld: (Boolean) -> Unit,
    cardShape: Float,
    onSwiping: (Boolean) -> Unit = {},
    menuAsked: Int,
    dragged: Boolean,
    onFling: (FlungCard) -> Unit,
    startPage: @Composable () -> Unit
) {
    val colors = SafariTheme.colors
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    // Follows the finger exactly; only the release is animated
    val dragX = remember { androidx.compose.animation.core.Animatable(0f) }
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(showMenu) { onHeld(showMenu) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (showMenu) onHeld(false) } }
    var moving by remember { mutableStateOf(false) }
    // Once the card is carried off, its menu goes
    LaunchedEffect(dragged) { if (dragged) showMenu = false }
    LaunchedEffect(menuAsked) { if (menuAsked > 0) { moving = false; showMenu = true } }
    LaunchedEffect(dragged) { if (dragged) showMenu = false }
    val wide = cardShape > 1f
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val swell by animateFloatAsState(if (wide && pressed) 1.03f else 1f, spring(dampingRatio = 1f, stiffness = 600f), label = "tabCardPress")
    val flight = rememberCoroutineScope()
    // Under a swiping finger the card grows a little, and springs back with its place
    val lift = remember { androidx.compose.animation.core.Animatable(1f) }
    val swipeBack = spring<Float>(dampingRatio = 1f, stiffness = 160f)
    val gone = with(LocalDensity.current) { com.ios.safari.ui.theme.screenConfiguration().screenWidthDp.dp.toPx() }
    // A picture of the card, so it can go on flying while the others move into its place
    val picture = rememberGraphicsLayer()
    val place = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    var flung by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .offset { IntOffset(dragX.value.roundToInt(), 0) }
            .graphicsLayer { alpha = if (flung) 0f else 1f }
            // As in Safari the card stays upright and solid while it is swiped away
            .graphicsLayer {
                scaleX = swell * lift.value
                scaleY = swell * lift.value
            }
            .pointerInput(tab.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Only a clearly sideways move takes the card: a thumb scrolling up or down
                    // drifts sideways too, and must be left to the grid
                    var first: androidx.compose.ui.input.pointer.PointerInputChange? = null
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || change.isConsumed) break
                        val moved = change.position - down.position
                        val across = kotlin.math.abs(moved.x)
                        val along = kotlin.math.abs(moved.y)
                        if (across > viewConfiguration.touchSlop && across > along * 1.5f) {
                            change.consume()
                            first = change
                            break
                        }
                        if (along > viewConfiguration.touchSlop) break
                        // The grid may have taken it after us
                        val last = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                        if (last.changes.any { it.id == down.id && it.isConsumed }) break
                    }
                    if (first != null) {
                        val speed = androidx.compose.ui.input.pointer.util.VelocityTracker()
                        var travel = 0f
                        var finished = false
                        onSwiping(true)
                        flight.launch { lift.animateTo(1.09f, spring(dampingRatio = 1f, stiffness = 900f)) }
                        try {
                            finished = horizontalDrag(first.id) { change ->
                                travel += change.positionChange().x
                                speed.addPosition(change.uptimeMillis, Offset(travel, 0f))
                                // Only leftwards closes; to the right the card resists
                                val at = if (travel > 0f) travel * 0.5f else travel
                                flight.launch { dragX.snapTo(at) }
                                change.consume()
                            }
                        } finally {
                            val flick = speed.calculateVelocity().x
                            val away = finished && travel < 0f &&
                                (flick < -800.dp.toPx() || (-travel > gone * 0.3f && flick < 100.dp.toPx()))
                            flight.launch {
                                // Off the side of the screen first, then the others close up
                                if (away) {
                                    val at = place[0]?.takeIf { it.isAttached }
                                    val shot = runCatching { picture.toImageBitmap() }.getOrNull()
                                    if (at != null && shot != null) {
                                        onFling(FlungCard(shot, at.positionInRoot(), lift.value))
                                        flung = true
                                        androidx.compose.runtime.withFrameNanos { }
                                        onClose()
                                        // Still here, so it was not closed after all
                                        kotlinx.coroutines.delay(600)
                                        flung = false
                                        dragX.snapTo(0f)
                                        lift.snapTo(1f)
                                        onSwiping(false)
                                    } else {
                                        dragX.animateTo(-gone, tween(100, easing = androidx.compose.animation.core.LinearEasing))
                                        onClose()
                                    }
                                } else {
                                    flight.launch { lift.animateTo(1f, swipeBack) }
                                    dragX.animateTo(0f, swipeBack)
                                    onSwiping(false)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { place[0] = it }
                .drawWithContent {
                    picture.record { this@drawWithContent.drawContent() }
                    drawLayer(picture)
                }
                .combinedClickable(
                    interactionSource = press,
                    // No grey wash while the finger is down: Safari's cards only lift and light up
                    indication = com.ios.safari.ui.components.IosIndication.Glow,
                    onClick = onSelect
                )
                // Holding is read by the card's slot, which also drags it; this is for screen readers
                .semantics { onLongClick("Tab menu") { moving = false; showMenu = true; true } },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(cardShape)
                    .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                    .alpha(if (zooming) 0f else 1f)
                    .shadow(if (isActive) 14.dp else 6.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.cardBackground)
            ) {
                if (tab.isStartPage) {
                    startPage()
                } else if (thumbnail != null && !thumbnail.isRecycled) {
                    Image(bitmap = thumbnail.asImageBitmap(), contentDescription = tab.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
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
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    SafariGlyph(SafariIcon.Close, Color.White, size = 12.dp, strokeWidth = 2.4f)
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                if (tab.isStartPage) SafariGlyph(SafariIcon.Grid3x3, colors.label, size = 13.dp)
                else SiteMonogramAvatar(title = tab.title, url = tab.url, size = 16.dp, cornerRadius = 4.dp, favicon = favicon)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (tab.isStartPage) "Start Page" else tab.title,
                    style = SafariTypography.caption.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp),
                    color = colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IosDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, growFrom = 0.3f) {
            fun pick(action: () -> Unit): () -> Unit = { showMenu = false; action() }
            Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
                if (moving) {
                    // The submenu takes over the menu, under its own header
                    MenuRow("Move Tab", SafariIcon.ArrowRight, bold = true, trailing = SafariIcon.ChevronDown) { moving = false }
                    IosDivider()
                    groups.forEach { group ->
                        val label = if (group.isBuiltIn) "$tabCount ${if (tabCount == 1) "Tab" else "Tabs"}" else group.name
                        MenuRow(label, if (group.id == tab.groupId) SafariIcon.Check else SafariIcon.TabGroups, onClick = pick { if (group.id != tab.groupId) onMoveToGroup(group.id) })
                    }
                    IosDivider()
                    MenuRow("New Tab Group", SafariIcon.PlusSquare, onClick = pick(onNewGroup))
                } else {
                    if (!tab.isStartPage) MenuRow("Copy Link", SafariIcon.Link, onClick = pick { clipboard.setText(androidx.compose.ui.text.AnnotatedString(tab.url)) })
                    if (!tab.isStartPage) MenuRow(if (tab.isPinned) "Unpin Tab" else "Pin Tab", SafariIcon.Pin, onClick = pick(onTogglePin))
                    MenuRow("Duplicate Tab", SafariIcon.PlusSquare, onClick = pick(onDuplicate))
                    MenuRow("Select Tabs", SafariIcon.CheckCircle, onClick = pick(onSelectTabs))
                    if (groups.isNotEmpty()) MenuRow("Move Tab", SafariIcon.ArrowRight, trailing = SafariIcon.ChevronRight) { moving = true }
                    // A tab on its own has no Close rows, as in Safari
                    if (canCloseOthers) {
                        MenuRow("Close Tab", SafariIcon.Close, tint = colors.destructive, onClick = pick(onClose))
                        IosDivider()
                        MenuRow("Close Other Tabs", SafariIcon.Close, tint = colors.destructive, onClick = pick(onCloseOthers))
                    }
                    IosDivider()
                    MenuRow("Ask Assistant", SafariIcon.Assistant, onClick = pick(onAskAssistant))
                }
            }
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
                modifier = Modifier.iosBounceClick { onUnlock() }.clip(CircleShape).background(Color.White).padding(horizontal = 28.dp, vertical = 12.dp)
            ) {
                Text("Unlock", color = Color.Black, style = SafariTypography.headline)
            }
            Text("Switch to Tabs", color = Color(0xFF0A84FF), style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium), modifier = Modifier.iosBounceClick { onExitPrivate() })
        }
    }
}

/** A card just swiped closed: its picture, where it was, and how much it was swollen. */
private class FlungCard(val picture: ImageBitmap, val at: Offset, val scale: Float)

/** Carries a closed card off the left edge, above the cards moving into its place. */
@Composable
private fun FlyingCard(card: FlungCard, origin: Offset, onGone: () -> Unit) {
    val x = remember { androidx.compose.animation.core.Animatable(card.at.x - origin.x) }
    LaunchedEffect(Unit) {
        x.animateTo(
            -card.picture.width * card.scale - 24f,
            tween(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.7f, 0.7f))
        )
        onGone()
    }
    androidx.compose.foundation.Canvas(
        Modifier.graphicsLayer {
            translationX = x.value
            translationY = card.at.y - origin.y
            scaleX = card.scale
            scaleY = card.scale
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
        }.size(with(LocalDensity.current) { card.picture.width.toDp() }, with(LocalDensity.current) { card.picture.height.toDp() })
    ) { drawImage(card.picture) }
}
