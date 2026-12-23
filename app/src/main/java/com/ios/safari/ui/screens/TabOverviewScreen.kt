package com.ios.safari.ui.screens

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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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

    // The page shrinks into its card when the overview opens and grows back out when a tab is picked
    val cardBounds = remember { mutableStateMapOf<String, Rect>() }
    var screen by remember { mutableStateOf(Rect.Zero) }
    val zoom = remember { Animatable(0f) } // 0 is the card, 1 is the whole screen
    var zoomTab by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val zoomSpring = spring<Float>(dampingRatio = 0.9f, stiffness = 320f)

    LaunchedEffect(visible) {
        if (!visible) {
            delay(350)
            zoomTab = null
            cardBounds.clear()
        } else if (thumbnails[activeTabId] != null) {
            zoom.snapTo(1f)
            zoomTab = activeTabId
            withTimeoutOrNull(500) { snapshotFlow { cardBounds[activeTabId] }.filterNotNull().first() }
            zoom.animateTo(0f, zoomSpring)
            zoomTab = null
        }
    }

    fun expand(tabId: String, then: () -> Unit) {
        if (thumbnails[tabId] == null || cardBounds[tabId] == null) { then(); return }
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
        val bg = if (isPrivateMode) Color(0xFF141418) else if (colors.isDark) Color(0xFF1A1C21) else colors.groupedBackground
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { screen = it.boundsInRoot() }.background(bg)) {
            if (isPrivateMode && isPrivateLocked) {
                PrivateLockedContent(onUnlock = onUnlockPrivate, onExitPrivate = onExitPrivate)
            } else {
                val pinnedTabs = remember(tabs) { tabs.filter { it.isPinned } }
                val groupedTopics = remember(tabs) { TabTopicCategorizer.groupByTopic(tabs.filter { !it.isPinned }) }
                val topicNames = remember(groupedTopics) { listOf("All") + groupedTopics.keys.sorted() }

                val filteredTabs = remember(tabs, searchQuery, selectedTopic, showTopicFilter) {
                    val q = searchQuery.trim().lowercase()
                    tabs.filter { !it.isPinned }.filter { tab ->
                        val matchesQ = q.isEmpty() || tab.title.lowercase().contains(q) || tab.url.lowercase().contains(q)
                        val matchesT = !showTopicFilter || selectedTopic == "All" || TabTopicCategorizer.categorize(tab) == selectedTopic
                        matchesQ && matchesT
                    }
                }

                // 2-column thumbnail grid bleeding behind BOTH top floating buttons AND bottom dock (exact photo-1!)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = statusBarTop + (if (showSearchBar || showTopicFilter) 120.dp else 64.dp),
                        bottom = navBarBottom + 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pinnedTabs.isNotEmpty()) {
                        items(pinnedTabs, key = { "pin_${it.id}" }) { tab ->
                            val host = BrowserUtils.extractHost(tab.url)
                            TabOverviewCard(
                                tab = tab,
                                isActive = tab.id == activeTabId,
                                isPrivateMode = isPrivateMode,
                                wallpaperId = wallpaperId,
                                thumbnail = thumbnails[tab.id],
                                favicon = faviconsByTab[tab.id] ?: faviconsByHost[host],
                                onSelect = { expand(tab.id) { onSelectTab(tab.id) } },
                                zooming = zoomTab == tab.id,
                                onBounds = { cardBounds[tab.id] = it },
                                onClose = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCloseTab(tab.id) },
                                onTogglePin = { onTogglePin(tab.id) },
                                onDuplicate = { onDuplicateTab(tab.id) }
                            )
                        }
                    }
                    items(filteredTabs, key = { it.id }) { tab ->
                        val host = BrowserUtils.extractHost(tab.url)
                        TabOverviewCard(
                            tab = tab,
                            isActive = tab.id == activeTabId,
                            isPrivateMode = isPrivateMode,
                            wallpaperId = wallpaperId,
                            thumbnail = thumbnails[tab.id],
                            favicon = faviconsByTab[tab.id] ?: faviconsByHost[host],
                            onSelect = { expand(tab.id) { onSelectTab(tab.id) } },
                                zooming = zoomTab == tab.id,
                                onBounds = { cardBounds[tab.id] = it },
                            onClose = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCloseTab(tab.id) },
                            onTogglePin = { onTogglePin(tab.id) },
                            onDuplicate = { onDuplicateTab(tab.id) }
                        )
                    }
                }

                // Soft Top Progressive Mist + Exact photo-1 Floating Circle Buttons (Search + Topics | More)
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
                                SafariGlyph(SafariIcon.Search, if (showSearchBar) Color.White else colors.label, size = 20.dp)
                            }
                            if (!isPrivateMode) {
                                Box {
                                    LiquidGlassCircleButton(
                                        onClick = { showTopicFilter = !showTopicFilter; if (!showTopicFilter) selectedTopic = "All" },
                                        size = 44.dp,
                                        tintColor = if (showTopicFilter) colors.accent else null
                                    ) {
                                        SafariGlyph(SafariIcon.FilterLines, if (showTopicFilter) Color.White else colors.label, size = 20.dp)
                                    }
                                    if (!showTopicFilter && topicNames.size > 2) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 6.dp, end = 6.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF6A00))
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            LiquidGlassCircleButton(onClick = { showMoreMenu = true }, size = 44.dp) {
                                SafariGlyph(SafariIcon.EllipsisCircle, colors.label, size = 21.dp)
                            }
                            IosDropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(text = { Text("Manage Tab Groups", color = colors.label) }, onClick = { showMoreMenu = false; onOpenTabGroups() })
                                DropdownMenuItem(text = { Text("Organize Tabs by Topic", color = colors.label) }, onClick = { showMoreMenu = false; showTopicFilter = true })
                                DropdownMenuItem(text = { Text("Make Topic Groups", color = colors.label) }, onClick = { showMoreMenu = false; onGroupByTopic() })
                                DropdownMenuItem(text = { Text("Arrange by Title", color = colors.label) }, onClick = { showMoreMenu = false; onSortTabs(false) })
                                DropdownMenuItem(text = { Text("Arrange by Website", color = colors.label) }, onClick = { showMoreMenu = false; onSortTabs(true) })
                                DropdownMenuItem(text = { Text(if (isPrivateMode) "Close All Private Tabs" else "Close All Tabs", color = colors.destructive) }, onClick = { showMoreMenu = false; onCloseAllTabs() })
                            }
                        }
                    }

                    // Expandable Search pill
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

                    // Expandable Topics filter pills
                    AnimatedVisibility(visible = showTopicFilter && !isPrivateMode && topicNames.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(topicNames) { topic ->
                                val active = selectedTopic == topic
                                val count = if (topic == "All") tabs.count { !it.isPinned } else groupedTopics[topic]?.size ?: 0
                                LiquidGlassSurface(
                                    shape = CircleShape,
                                    elevation = 4.dp,
                                    tintColor = if (active) colors.accent else null,
                                    modifier = Modifier.iosBounceClick { selectedTopic = topic }
                                ) {
                                    Text(
                                        text = "$topic ($count)",
                                        style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (active) Color.White else colors.label,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // === EXACT photo-1.png Bottom Floating Dock: [ + ]  [ Private | (18 Tabs) | Group ]  [ ✓ Blue ] ===
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, bg.copy(0.65f), bg.copy(0.92f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: + New Tab circle (long-press for Recently Closed Tabs)
                    Box {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 12.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .combinedClickable(
                                    onClick = onNewTab,
                                    onLongClick = {
                                        if (closedTabs.isNotEmpty()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showClosedMenu = true
                                        }
                                    }
                                )
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                SafariGlyph(SafariIcon.Plus, colors.label, size = 22.dp, strokeWidth = 2.0f)
                            }
                        }
                        IosDropdownMenu(expanded = showClosedMenu, onDismissRequest = { showClosedMenu = false }) {
                            Text("Recently Closed Tabs", style = SafariTypography.caption.copy(fontWeight = FontWeight.Bold), color = colors.secondaryLabel, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                            closedTabs.take(6).forEach { closed ->
                                DropdownMenuItem(text = { Text(closed.title, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { showClosedMenu = false; onRestoreClosedTab(closed) })
                            }
                        }
                    }

                    // Center: Scrollable Liquid Glass Tab Group Pill (Private | 18 Tabs | Gadgets ...)
                    LiquidGlassSurface(
                        shape = CircleShape,
                        elevation = 12.dp,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        LazyRow(
                            modifier = Modifier.fillMaxSize().padding(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Private pill item
                            item(key = "grp_private") {
                                GroupDockPillItem(
                                    label = "Private",
                                    selected = isPrivateMode,
                                    onClick = { onSelectPrivate() }
                                )
                            }
                            // Built-in & Custom Tab Groups
                            items(tabGroups, key = { "grp_${it.id}" }) { grp ->
                                val selected = !isPrivateMode && activeGroupId == grp.id
                                val count = allTabs.count { !it.isPrivate && it.groupId == grp.id }
                                val displayLabel = if (grp.isBuiltIn && selected) "$count ${if (count == 1) "Tab" else "Tabs"}" else grp.name
                                GroupDockPillItem(
                                    label = displayLabel,
                                    selected = selected,
                                    onClick = { onSelectGroup(grp.id) }
                                )
                            }
                        }
                    }

                    // Right: Vivid iOS Blue Checkmark Circle (exact photo-1.png!)
                    LiquidGlassCircleButton(
                        onClick = { expand(activeTabId, onDone) },
                        size = 48.dp,
                        tintColor = Color(0xFF0A84FF),
                        borderColor = Color(0x80FFFFFF)
                    ) {
                        SafariGlyph(SafariIcon.Check, Color.White, size = 22.dp, strokeWidth = 2.4f)
                    }
                }
            }

            val zooming = zoomTab
            val picture = zooming?.let { thumbnails[it] }
            val card = zooming?.let { cardBounds[it] }
            if (picture != null && !picture.isRecycled && screen.width > 0f) {
                val density = LocalDensity.current
                val t = zoom.value
                // Before the card has been laid out, the picture still fills the screen
                val from = card?.translate(-screen.left, -screen.top)
                val left = if (from == null) 0f else from.left * (1 - t)
                val top = if (from == null) 0f else from.top * (1 - t)
                val width = if (from == null) screen.width else from.width + (screen.width - from.width) * t
                val height = if (from == null) screen.height else from.height + (screen.height - from.height) * t
                Image(
                    bitmap = picture.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                        .size(with(density) { width.toDp() }, with(density) { height.toDp() })
                        .clip(RoundedCornerShape((18 * (1 - t) + 2).dp))
                )
            }
        }
    }
}

@Composable
private fun GroupDockPillItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SafariTheme.colors
    Box(
        modifier = Modifier
            .liquidPress(grow = 1.12f)
            .height(40.dp)
            .clip(CircleShape)
            .background(if (selected) (if (colors.isDark) Color(0x4AFFFFFF) else Color(0xD9FFFFFF)) else Color.Transparent)
            .let { if (selected) it.border(0.6.dp, Color.White.copy(alpha = 0.45f), CircleShape) else it }
            .iosBounceClick { onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = SafariTypography.callout.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
            color = if (selected) colors.label else colors.secondaryLabel,
            maxLines = 1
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
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dragX) > 150f) onClose() else dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { _, delta -> dragX += delta }
                )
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
