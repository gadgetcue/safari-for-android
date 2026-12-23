package com.ios.safari.ui.components

import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.ios.safari.ui.components.IosDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableIntStateOf
import com.ios.safari.util.QuickAnswer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
import androidx.compose.material3.HorizontalDivider
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Exact iOS 27.3 Safari Liquid Glass Floating Chrome + ColorOS 17 Luminous/Flexible Feedback:
 * - "compact" (iOS 27.3 default): Floating trio of sculpted glass bubbles:
 *       [  <  ]   [ PageMenu   lock domain.com   Reload ]   [ All Tabs ]
 *   Long-press All Tabs reveals New Tab, Private Tab, Share, Bookmarks, Reading List, History, Close!
 * - "bottom": Wide floating stadium pill above floating 5-icon glass navigation pill
 * - "top": Top floating stadium pill + bottom floating 5-icon glass navigation pill
 * - "vertical": Compact floating capsule (with Left Vertical Tabs rail shown alongside webpage)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SafariAddressChrome(
    tab: TabItem,
    tabCount: Int,
    layoutMode: String, // "compact", "bottom", "top", "vertical"
    progress: Float,
    isLoading: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isCompacted: Boolean,
    blockedOnPageCount: Int,
    downloadBadgeCount: Int,
    downloadProgress: Float? = null,
    onAddressTap: () -> Unit,
    onBack: () -> Unit,
    onBackLongPress: () -> Unit,
    onForward: () -> Unit,
    onForwardLongPress: () -> Unit,
    onShare: () -> Unit,
    onBookmarks: () -> Unit,
    onBookmarksLongPress: () -> Unit,
    onReadingList: () -> Unit,
    onHistory: () -> Unit,
    onTabs: () -> Unit,
    onNewTab: () -> Unit,
    onTogglePrivate: () -> Unit,
    onCloseCurrentTab: () -> Unit,
    onReloadOrStop: () -> Unit,
    onPageMenu: () -> Unit,
    onSslInfo: () -> Unit,
    onDownloads: () -> Unit,
    onVoiceSearch: () -> Unit = {},
    onCloseAllTabs: () -> Unit = {},
    onOpenInput: (String) -> Unit = {},
    onMoveToGroup: (String) -> Unit = {},
    onDownloadButtonPlaced: (Offset) -> Unit = {},
    onTabDrag: (distance: Float) -> Unit,
    onTabDragEnd: (distance: Float) -> Unit,
    onSwipeUpOverview: () -> Unit,
    tabGroups: List<TabGroup> = emptyList(),
    activeGroupId: String = "",
    onSelectGroup: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current

    val isTopLayout = layoutMode == "top"
    val isCompactLayout = layoutMode == "compact" || layoutMode == "vertical"

    var showAddressMenu by remember { mutableStateOf(false) }
    val latestTabDrag by androidx.compose.runtime.rememberUpdatedState(onTabDrag)
    val latestTabDragEnd by androidx.compose.runtime.rememberUpdatedState(onTabDragEnd)
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var showTabsQuickMenu by remember { mutableStateOf(false) }

    val animatedDragX by animateFloatAsState(dragX, SafariMotion.snappySpring, label = "pillDragX")
    val pillHeight by animateDpAsState(
        targetValue = if (isCompacted) 32.dp else 48.dp,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.78f, stiffness = 400f),
        label = "pillHeight"
    )
    val sideScale by animateFloatAsState(
        targetValue = if (isCompacted) 0.0f else 1f,
        animationSpec = SafariMotion.liquidMorph,
        label = "sideBubbleScale"
    )
    val sideWidth by animateDpAsState(
        targetValue = if (isCompacted) 0.dp else 48.dp,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.78f, stiffness = 400f),
        label = "sideBubbleWidth"
    )
    val pillHorizontalPad by animateDpAsState(
        targetValue = if (isCompacted) 72.dp else if (isCompactLayout) 14.dp else 16.dp,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.78f, stiffness = 380f),
        label = "pillHPad"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) progress.coerceIn(0.06f, 0.98f) else 0f,
        animationSpec = SafariMotion.snappySpring,
        label = "loadProgress"
    )

    val domainText = if (tab.isStartPage) "Search or enter website" else BrowserUtils.formatDisplayDomain(tab.url)
    val isSecure = !tab.isStartPage && BrowserUtils.isSecureUrl(tab.url)

    // Ultra-subtle ColorOS 17 progressive scroll-edge mist (NO solid opaque slab!)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .let {
                if (isTopLayout) it.statusBarsPadding() else it.navigationBarsPadding()
            }
            .padding(
                top = if (isTopLayout) 6.dp else 0.dp,
                bottom = if (isTopLayout) 6.dp else 12.dp
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // === Primary Address Row (Compact Trio OR Wide Pill) ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = pillHorizontalPad),
                horizontalArrangement = Arrangement.spacedBy(if (isCompactLayout && !isCompacted) 10.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT SCULPTED LIQUID GLASS CIRCLE: Back (<) — Compact & Vertical modes
                if (isCompactLayout && sideWidth > 1.dp) {
                    Box(
                        modifier = Modifier
                            .size(sideWidth)
                            .liquidPress(grow = 1.14f)
                            .graphicsLayer {
                                scaleX = sideScale
                                scaleY = sideScale
                                alpha = sideScale
                            }
                    ) {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 14.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .combinedClickable(
                                    enabled = canGoBack || !tab.isStartPage,
                                    onClick = onBack,
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onBackLongPress()
                                    }
                                )
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                SafariGlyph(
                                    SafariIcon.Back,
                                    if (canGoBack || !tab.isStartPage) colors.toolbarIcon else colors.toolbarIconDisabled,
                                    size = 20.dp,
                                    strokeWidth = 2.15f
                                )
                            }
                        }
                    }
                }

                // CENTER FULL STADIUM LIQUID GLASS PILL: Address / Search Capsule
                val elasticStretch = 1f + (abs(animatedDragX) / 1400f).coerceAtMost(0.06f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .offset {
                            IntOffset(
                                animatedDragX.roundToInt(),
                                dragY.roundToInt().coerceIn(-40, 10)
                            )
                        }
                        .graphicsLayer {
                            scaleX = elasticStretch
                            scaleY = 1f / elasticStretch.coerceAtLeast(1f)
                        }
                        .pointerInput(tab.id) {
                            // The pill moves while the finger does, so measure in screen distance
                            var total = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { total = 0f },
                                onDragEnd = {
                                    if (kotlin.math.abs(total) > 95f) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestTabDragEnd(total)
                                    dragX = 0f
                                },
                                onDragCancel = { latestTabDragEnd(0f); dragX = 0f },
                                onHorizontalDrag = { _, delta ->
                                    total += delta
                                    dragX = (dragX + delta * 0.3f).coerceIn(-60f, 60f)
                                    latestTabDrag(total)
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            if (!isTopLayout) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragY < -65f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSwipeUpOverview()
                                        }
                                        dragY = 0f
                                    },
                                    onDragCancel = { dragY = 0f },
                                    onVerticalDrag = { _, delta ->
                                        if (delta < 0 || dragY < 0) {
                                            dragY = (dragY + delta * 0.6f).coerceIn(-90f, 0f)
                                        }
                                    }
                                )
                            }
                        }
                ) {
                    LiquidGlassSurface(
                        shape = CircleShape,
                        elevation = if (isCompacted) 10.dp else 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(pillHeight)
                            .liquidPress(grow = 1.035f)
                            .condensedLightPress(glowColor = colors.accent)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = com.ios.safari.ui.components.IosIndication.Capsule,
                                onClick = onAddressTap,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showAddressMenu = true
                                }
                            )
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            IosDropdownMenu(expanded = showAddressMenu, onDismissRequest = { showAddressMenu = false }) {
                                fun item(label: String, action: () -> Unit): @Composable () -> Unit = {
                                    DropdownMenuItem(text = { Text(label, color = colors.label) }, onClick = { showAddressMenu = false; action() })
                                }
                                if (!tab.isStartPage) {
                                    item("Copy") { clipboard.setText(androidx.compose.ui.text.AnnotatedString(tab.url)) }()
                                    item("Share", onShare)()
                                }
                                item("Paste and Go") { clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let(onOpenInput) }()
                                item("Voice Search", onVoiceSearch)()
                                if (!tab.isPrivate) {
                                    tabGroups.filter { it.id != tab.groupId }.forEach { group ->
                                        item("Move to ${group.name}") { onMoveToGroup(group.id) }()
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = if (isCompacted) 10.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isCompacted) {
                                    if (tab.isStartPage) {
                                        Box(
                                            modifier = Modifier.size(32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 16.dp)
                                        }
                                    } else {
                                        // Exact photo-3 Page Menu icon (3 left-aligned uneven bars) + tiny green blocker dot
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .iosBounceClick { onPageMenu() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(
                                                SafariIcon.MenuBarsLeft,
                                                if (tab.isReaderMode) colors.accent else colors.label,
                                                size = 18.dp
                                            )
                                            if (blockedOnPageCount > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 6.dp, end = 5.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.green)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Center Domain (clean like photo-3; warning icon shown only on insecure HTTP)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!tab.isStartPage && !isSecure) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { if (!isCompacted) onSslInfo() else onAddressTap() }
                                                .padding(end = 4.dp)
                                        ) {
                                            SafariGlyph(
                                                icon = SafariIcon.Warning,
                                                tint = colors.orange,
                                                size = if (isCompacted) 10.dp else 12.dp,
                                                strokeWidth = 2.0f
                                            )
                                        }
                                    }
                                    Text(
                                        text = domainText,
                                        style = if (isCompacted) {
                                            SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        } else {
                                            SafariTypography.callout.copy(fontWeight = FontWeight.Medium)
                                        },
                                        color = if (tab.isStartPage) colors.secondaryLabel else colors.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if ((downloadBadgeCount > 0 || downloadProgress != null) && !isCompacted) {
                                        Spacer(Modifier.width(5.dp))
                                        val ring by animateFloatAsState(downloadProgress ?: 0f, label = "downloadRing")
                                        val accent = colors.accent
                                        Box(
                                            modifier = Modifier
                                                .onGloballyPositioned { onDownloadButtonPlaced(it.boundsInRoot().center) }
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.14f))
                                                .drawBehind {
                                                    if (downloadProgress != null) {
                                                        val stroke = 2.4.dp.toPx()
                                                        drawArc(
                                                            accent, -90f, 360f * ring.coerceAtLeast(0.04f), false,
                                                            topLeft = Offset(stroke, stroke),
                                                            size = Size(size.width - stroke * 2, size.height - stroke * 2),
                                                            style = Stroke(stroke, cap = StrokeCap.Round)
                                                        )
                                                    }
                                                }
                                                .iosBounceClick { onDownloads() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(SafariIcon.Download, accent, size = 13.dp)
                                        }
                                    }
                                }

                                if (!isCompacted) {
                                    if (tab.isStartPage) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .iosBounceClick { onVoiceSearch() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(SafariIcon.Mic, colors.secondaryLabel, size = 17.dp)
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .iosBounceClick { onReloadOrStop() },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(
                                                icon = if (isLoading) SafariIcon.Stop else SafariIcon.Reload,
                                                tint = colors.label,
                                                size = 16.dp
                                            )
                                        }
                                    }
                                }
                            }

                            // Curved progress glow hugging inside bottom edge of stadium pill
                            if (isLoading || animatedProgress > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(0.84f)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.14f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedProgress)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                    )
                                }
                            }
                        }
                    }
                }

                // RIGHT SCULPTED LIQUID GLASS CIRCLE: All Tabs (iOS 27.3 signature fix!)
                if (isCompactLayout && sideWidth > 1.dp) {
                    Box(
                        modifier = Modifier
                            .size(sideWidth)
                            .liquidPress(grow = 1.14f)
                            .graphicsLayer {
                                scaleX = sideScale
                                scaleY = sideScale
                                alpha = sideScale
                            }
                    ) {
                        LiquidGlassSurface(
                            shape = CircleShape,
                            elevation = 14.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .combinedClickable(
                                    onClick = onTabs,
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showTabsQuickMenu = true
                                    }
                                )
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Box(modifier = Modifier.size(21.dp), contentAlignment = Alignment.Center) {
                                    SafariGlyph(SafariIcon.Tabs, colors.toolbarIcon, size = 21.dp, strokeWidth = 1.9f)
                                    if (tabCount > 1) {
                                        val badgeSp = with(androidx.compose.ui.platform.LocalDensity.current) { 8.5.dp.toSp() }
                                        Text(
                                            text = if (tabCount > 99) "∞" else tabCount.toString(),
                                            fontSize = badgeSp,
                                            lineHeight = badgeSp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.toolbarIcon,
                                            modifier = Modifier.offset(x = (-1.26).dp, y = 1.26.dp)
                                        )
                                    }
                                }
                            }
                        }
                        // Long-press quick menu on All Tabs (exact iOS 27 behavior!)
                        IosDropdownMenu(
                            expanded = showTabsQuickMenu,
                            onDismissRequest = { showTabsQuickMenu = false },
                        ) {
                            DropdownMenuItem(text = { Text("New Tab", color = colors.label) }, onClick = { showTabsQuickMenu = false; onNewTab() })
                            DropdownMenuItem(text = { Text(if (colors.isPrivate) "Exit Private" else "New Private Tab", color = colors.label) }, onClick = { showTabsQuickMenu = false; onTogglePrivate() })
                            if (tabGroups.size > 1) {
                                HorizontalDivider(color = colors.separator)
                                tabGroups.forEach { group ->
                                    DropdownMenuItem(
                                        text = { Text((if (group.id == activeGroupId && !colors.isPrivate) "\u2713 " else "") + group.name, color = colors.label) },
                                        onClick = { showTabsQuickMenu = false; onSelectGroup(group.id) }
                                    )
                                }
                                HorizontalDivider(color = colors.separator)
                            }
                            if (!tab.isStartPage) {
                                DropdownMenuItem(text = { Text("Share", color = colors.label) }, onClick = { showTabsQuickMenu = false; onShare() })
                            }
                            DropdownMenuItem(text = { Text("Bookmarks", color = colors.label) }, onClick = { showTabsQuickMenu = false; onBookmarks() })
                            DropdownMenuItem(text = { Text("Reading List", color = colors.label) }, onClick = { showTabsQuickMenu = false; onReadingList() })
                            DropdownMenuItem(text = { Text("History", color = colors.label) }, onClick = { showTabsQuickMenu = false; onHistory() })
                            DropdownMenuItem(text = { Text("Close All Tabs", color = colors.destructive) }, onClick = { showTabsQuickMenu = false; onCloseAllTabs() })
                            DropdownMenuItem(text = { Text("Close This Tab", color = colors.destructive) }, onClick = { showTabsQuickMenu = false; onCloseCurrentTab() })
                        }
                    }
                }
            }

            // === Bottom Expanded Floating Glass Pill Toolbar (only in "bottom" layout) ===
            if (layoutMode == "bottom" && !isCompacted) {
                BottomNavigationGlassPill(
                    canGoBack = canGoBack || !tab.isStartPage,
                    canGoForward = canGoForward,
                    canShare = !tab.isStartPage,
                    tabCount = tabCount,
                    onBack = onBack,
                    onBackLongPress = onBackLongPress,
                    onForward = onForward,
                    onForwardLongPress = onForwardLongPress,
                    onShare = onShare,
                    onBookmarks = onBookmarks,
                    onBookmarksLongPress = onBookmarksLongPress,
                    onTabs = onTabs
                )
            }
        }
    }
}

/**
 * Floating Liquid Glass 5-button navigation capsule (used in Bottom & Top expanded modes).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomNavigationGlassPill(
    canGoBack: Boolean,
    canGoForward: Boolean,
    canShare: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onBackLongPress: () -> Unit,
    onForward: () -> Unit,
    onForwardLongPress: () -> Unit,
    onShare: () -> Unit,
    onBookmarks: () -> Unit,
    onBookmarksLongPress: () -> Unit,
    onTabs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 14.dp,
        modifier = modifier
            .liquidPress(grow = 1.025f)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(50.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).combinedClickable(
                    enabled = canGoBack,
                    onClick = onBack,
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onBackLongPress() }
                ),
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Back, if (canGoBack) colors.toolbarIcon else colors.toolbarIconDisabled, size = 20.dp, strokeWidth = 2.0f)
            }
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).combinedClickable(
                    enabled = canGoForward,
                    onClick = onForward,
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onForwardLongPress() }
                ),
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Forward, if (canGoForward) colors.toolbarIcon else colors.toolbarIconDisabled, size = 20.dp, strokeWidth = 2.0f)
            }
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).iosBounceClick(enabled = canShare, onClick = onShare),
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Share, if (canShare) colors.toolbarIcon else colors.toolbarIconDisabled, size = 21.dp)
            }
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).combinedClickable(
                    onClick = onBookmarks,
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onBookmarksLongPress() }
                ),
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Book, colors.toolbarIcon, size = 21.dp)
            }
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).iosBounceClick(onClick = onTabs),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(21.dp), contentAlignment = Alignment.Center) {
                    SafariGlyph(SafariIcon.Tabs, colors.toolbarIcon, size = 21.dp)
                    if (tabCount > 1) {
                        val badgeSp = with(androidx.compose.ui.platform.LocalDensity.current) { 8.5.dp.toSp() }
                        Text(
                            text = if (tabCount > 99) "∞" else tabCount.toString(),
                            fontSize = badgeSp,
                            lineHeight = badgeSp,
                            fontWeight = FontWeight.Bold,
                            color = colors.toolbarIcon,
                            modifier = Modifier.offset(x = (-1.26).dp, y = 1.26.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Exact photo-4.png Search / Omnibox focus overlay:
 * - Top 4-icon Liquid Glass pill (Search | Bookmarks | Reading List | History)
 * - Recent Searches + Clear All with rounded-square magnifiers and circular insert arrows
 * - Bottom Search pill + circular X close button pinned directly above the keyboard!
 */
@Composable
fun SafariOmniboxOverlay(
    visible: Boolean,
    query: String,
    clipboardUrl: String?,
    recentSearches: List<String> = emptyList(),
    suggestions: List<String>,
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    openTabs: List<TabItem>,
    searchEngineName: String,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onClearRecentSearches: () -> Unit = {},
    onSelectHomeSegment: (Int) -> Unit = {},
    onSwitchToTab: (String) -> Unit,
    faviconsByHost: Map<String, Bitmap> = emptyMap(),
    currentUrl: String = "",
    onCountOnPage: (String, (Int) -> Unit) -> Unit = { _, done -> done(0) },
    onFindOnPage: (String) -> Unit = {},
    onVoiceSearch: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val focusRequester = remember { FocusRequester() }

    // Like iOS, the address opens fully selected so that typing replaces it
    var field by remember(visible) { mutableStateOf(TextFieldValue(query, TextRange(0, query.length))) }
    if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
    // Until the address is edited there is nothing to search for
    val typed = if (query == currentUrl) "" else query
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) keyboard?.hide()
    }

    LaunchedEffect(visible) {
        if (visible) {
            try { focusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    AnimatedVisibility(
        visible = visible,
        // The field rises with the keyboard and the results settle in behind it
        enter = fadeIn(SafariMotion.quickFade) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 340f)) { it / 7 },
        exit = fadeOut(SafariMotion.quickFade) + slideOutVertically { it / 10 }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (colors.isDark) Color(0xFF000000) else colors.groupedBackground)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            // Exact photo-4 TOP 4-icon Liquid Glass pill (Search active!)
            com.ios.safari.ui.screens.TopHomeSegmentPill(
                selectedIndex = 0,
                firstIcon = SafariIcon.Search,
                onSelect = { idx ->
                    if (idx > 0) {
                        onDismiss()
                        onSelectHomeSegment(idx)
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )

            val qLower = typed.trim().lowercase()
            val answer = remember(typed) { QuickAnswer.of(typed) }
            // The best match by address, which Go opens, as Safari's Top Hit does
            val topHit = remember(qLower, history, bookmarks) {
                if (qLower.length < 2 || ' ' in qLower) null
                else (history.map { it.url } + bookmarks.map { it.url })
                    .filter { it.startsWith("http") }
                    .groupBy { BrowserUtils.extractHost(it).removePrefix("www.") }
                    .filterKeys { it.startsWith(qLower.removePrefix("www.")) }
                    .maxByOrNull { it.value.size }
                    ?.let { (host, urls) -> host to "https://" + BrowserUtils.extractHost(urls.first()) }
            }
            var onPage by remember { mutableIntStateOf(0) }
            LaunchedEffect(qLower, currentUrl) {
                onPage = 0
                if (qLower.length >= 2 && currentUrl.isNotEmpty()) onCountOnPage(qLower) { onPage = it }
            }
            val favorites = remember(bookmarks) { bookmarks.filter { it.isFavorite } }
            val submitTyped = { onSubmit(topHit?.second ?: query) }
            val matchingTabs = remember(query, openTabs) {
                if (qLower.isEmpty()) emptyList()
                else openTabs.filter { !it.isStartPage && (it.title.lowercase().contains(qLower) || it.url.lowercase().contains(qLower)) }.take(2)
            }
            val matchingBookmarks = remember(query, bookmarks) {
                if (qLower.isEmpty()) emptyList()
                else bookmarks.filter { it.title.lowercase().contains(qLower) || it.url.lowercase().contains(qLower) }.take(4)
            }
            val matchingHistory = remember(query, history) {
                if (qLower.isEmpty()) emptyList()
                else history.filter { it.title.lowercase().contains(qLower) || it.url.lowercase().contains(qLower) }.take(4)
            }

            // Middle Scrollable List: Recent Searches (when empty) OR live results (when typing)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (typed.isEmpty()) {
                    if (favorites.isNotEmpty()) {
                        item {
                            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Favorites", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryLabel)
                                favorites.take(8).chunked(4).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { fav ->
                                            Column(
                                                Modifier.weight(1f).iosBounceClick { onSubmit(fav.url) },
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                SiteMonogramAvatar(fav.title, fav.url, size = 54.dp, cornerRadius = 14.dp, favicon = faviconsByHost[BrowserUtils.extractHost(fav.url)])
                                                Spacer(Modifier.height(5.dp))
                                                Text(fav.title, style = SafariTypography.caption, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                    if (!clipboardUrl.isNullOrBlank()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.cardBackground)
                                    .iosBounceClick { onSubmit(clipboardUrl) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SafariGlyph(SafariIcon.Copy, colors.accent, size = 16.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Paste and Go", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
                                    Text(clipboardUrl, style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (recentSearches.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp, top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Recent Searches", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryLabel)
                                Text(
                                    "Clear All",
                                    style = SafariTypography.subheadline,
                                    color = colors.secondaryLabel,
                                    modifier = Modifier.iosBounceClick { onClearRecentSearches() }
                                )
                            }
                        }
                        items(recentSearches.size) { idx ->
                            val term = recentSearches[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSubmit(term) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (colors.isDark) Color(0xFF1F1F23) else Color(0xFFE9E9EE)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 17.dp)
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(term, style = SafariTypography.body, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Box(
                                    modifier = Modifier.size(32.dp).clickable { onQueryChange(term) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(SafariIcon.ArrowDownLeftCircle, colors.secondaryLabel, size = 20.dp)
                                }
                            }
                        }
                    }
                } else {
                    if (answer != null) {
                        item {
                            IosInsetGroup(header = "Calculator") {
                                IosRow(title = "= $answer", subtitle = query, onClick = { onSubmit(query) })
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (topHit != null) {
                        item {
                            IosInsetGroup(header = "Top Hit") {
                                IosRow(title = topHit.first, subtitle = topHit.second, leadingIcon = SafariIcon.Globe, leadingIconTint = colors.accent, onClick = { onSubmit(topHit.second) })
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    item {
                        IosInsetGroup {
                            IosRow(
                                title = query,
                                subtitle = "Search $searchEngineName or open website",
                                leadingIcon = SafariIcon.Search,
                                leadingIconBg = colors.accent,
                                onClick = { onSubmit(query) }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (suggestions.isNotEmpty()) {
                        item {
                            IosInsetGroup(header = "$searchEngineName Suggestions") {
                                suggestions.forEachIndexed { idx, s ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { onSubmit(s) }.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 17.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(s, style = SafariTypography.body, color = colors.label, modifier = Modifier.weight(1f))
                                        SafariGlyph(SafariIcon.ArrowDownLeftCircle, colors.secondaryLabel, size = 19.dp, modifier = Modifier.clickable { onQueryChange(s) })
                                    }
                                    if (idx < suggestions.lastIndex) IosDivider(startIndent = 44.dp)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (matchingTabs.isNotEmpty()) {
                        item {
                            IosInsetGroup(header = "Switch to Tab") {
                                matchingTabs.forEachIndexed { idx, t ->
                                    IosRow(title = t.title, subtitle = BrowserUtils.formatDisplayDomain(t.url), leadingIcon = SafariIcon.Tabs, leadingIconTint = colors.accent, onClick = { onSwitchToTab(t.id) })
                                    if (idx < matchingTabs.lastIndex) IosDivider(startIndent = 48.dp)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (matchingBookmarks.isNotEmpty()) {
                        item {
                            IosInsetGroup(header = "Bookmarks") {
                                matchingBookmarks.forEachIndexed { idx, b ->
                                    IosRow(title = b.title, subtitle = BrowserUtils.formatDisplayDomain(b.url), leadingIcon = if (b.isFavorite) SafariIcon.StarFilled else SafariIcon.Book, leadingIconTint = if (b.isFavorite) colors.orange else colors.accent, onClick = { onSubmit(b.url) })
                                    if (idx < matchingBookmarks.lastIndex) IosDivider(startIndent = 48.dp)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (currentUrl.isNotEmpty() && qLower.length >= 2) {
                        item {
                            IosInsetGroup(header = "On This Page ($onPage ${if (onPage == 1) "match" else "matches"})") {
                                IosRow(title = "Find “${typed.trim()}”", leadingIcon = SafariIcon.Search, leadingIconTint = colors.secondaryLabel, onClick = { onFindOnPage(typed.trim()) })
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    if (matchingHistory.isNotEmpty()) {
                        item {
                            IosInsetGroup(header = "History") {
                                matchingHistory.forEachIndexed { idx, h ->
                                    IosRow(title = h.title, subtitle = BrowserUtils.formatDisplayDomain(h.url), leadingIcon = SafariIcon.Clock, leadingIconTint = colors.secondaryLabel, onClick = { onSubmit(h.url) })
                                    if (idx < matchingHistory.lastIndex) IosDivider(startIndent = 48.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Exact photo-4 BOTTOM search pill + circular X button right above keyboard!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassSurface(
                    shape = CircleShape,
                    elevation = 12.dp,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = field,
                            onValueChange = {
                                field = it
                                if (it.text != query) onQueryChange(it.text)
                            },
                            singleLine = true,
                            textStyle = SafariTypography.body.copy(color = colors.label),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { submitTyped() }),
                            modifier = Modifier.weight(1f).focusRequester(focusRequester),
                            decorationBox = { inner ->
                                if (query.isEmpty()) {
                                    Text(
                                        "Search or enter website name",
                                        style = SafariTypography.callout,
                                        color = colors.secondaryLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        )
                        if (query.isNotEmpty()) {
                            Box(modifier = Modifier.size(28.dp).clickable { onQueryChange("") }, contentAlignment = Alignment.Center) {
                                SafariGlyph(SafariIcon.CloseCircle, colors.secondaryLabel, size = 18.dp)
                            }
                        } else {
                            Box(modifier = Modifier.size(28.dp).clickable { onVoiceSearch() }, contentAlignment = Alignment.Center) {
                                SafariGlyph(SafariIcon.Mic, colors.label, size = 18.dp)
                            }
                        }
                    }
                }
                LiquidGlassCircleButton(onClick = onDismiss, size = 48.dp) {
                    SafariGlyph(SafariIcon.Close, colors.label, size = 18.dp, strokeWidth = 2.2f)
                }
            }
        }
    }
}

/**
 * Floating Liquid Glass Find on Page capsule bar.
 */
@Composable
fun FindOnPageBar(
    query: String,
    activeMatch: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .height(50.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 16.dp)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = SafariTypography.subheadline.copy(color = colors.label),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Find on page", style = SafariTypography.subheadline, color = colors.tertiaryLabel)
                    inner()
                }
            )
            if (query.isNotEmpty()) {
                Text(
                    text = if (totalMatches > 0) "$activeMatch/$totalMatches" else "0",
                    style = SafariTypography.caption,
                    color = colors.secondaryLabel
                )
            }
            SafariGlyph(SafariIcon.ChevronUp, if (totalMatches > 0) colors.accent else colors.toolbarIconDisabled, size = 19.dp, modifier = Modifier.clickable(enabled = totalMatches > 0, onClick = onPrevious).padding(4.dp))
            SafariGlyph(SafariIcon.ChevronDown, if (totalMatches > 0) colors.accent else colors.toolbarIconDisabled, size = 19.dp, modifier = Modifier.clickable(enabled = totalMatches > 0, onClick = onNext).padding(4.dp))
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(colors.accent).iosBounceClick { onDone() },
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Check, Color.White, size = 16.dp, strokeWidth = 2.4f)
            }
        }
    }
}

/**
 * iOS 27.3 Distraction Control floating Liquid Glass capsule.
 */
@Composable
fun DistractionControlBar(
    hasSelection: Boolean,
    onHideSelected: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 16.dp,
        tintColor = Color(0xD91C1C20),
        borderColor = Color(0x3DFFFFFF),
        modifier = modifier.padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SafariGlyph(SafariIcon.Sparkles, Color(0xFF64D2FF), size = 18.dp)
            Text(
                text = if (hasSelection) "Hide item?" else "Tap items to hide",
                color = Color.White,
                style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium)
            )
            if (hasSelection) {
                Box(
                    modifier = Modifier.clip(CircleShape).background(colors.accent).iosBounceClick { onHideSelected() }.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Hide", color = Color.White, style = SafariTypography.footnote.copy(fontWeight = FontWeight.Bold))
                }
            }
            Text(
                text = "Done",
                color = Color(0xFF0A84FF),
                style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.iosBounceClick { onDone() }
            )
        }
    }
}
