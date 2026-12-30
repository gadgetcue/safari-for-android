package com.ios.safari.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import com.ios.safari.ui.theme.popupTint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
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
import com.ios.safari.ui.components.DropdownMenuItem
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
 * Exact iOS 27.3 Safari Liquid Glass Floating Chrome with luminous and flexible feedback:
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
    tabsMenu: TabsMenuModel? = null,
    onTabDrag: (distance: Float) -> Unit,
    onTabDragEnd: (distance: Float) -> Unit,
    onSwipeUpDrag: (Offset) -> Unit,
    onSwipeUpEnd: (Boolean) -> Unit,
    tabGroups: List<TabGroup> = emptyList(),
    activeGroupId: String = "",
    onSelectGroup: (String) -> Unit = {},
    sidebarShown: Boolean = false,
    onSidebar: (() -> Unit)? = null,
    compactTabs: CompactTabs? = null,
    barAtBottom: Boolean = false,
    padGroup: Pair<String, () -> Unit>? = null,
    /** Width beside the bar that it cannot use: the landscape sidebar. */
    widthTaken: androidx.compose.ui.unit.Dp = 0.dp,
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
    val barAt = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    var showTabsQuickMenu by remember { mutableStateOf(false) }

    val animatedDragX by animateFloatAsState(dragX, SafariMotion.snappySpring, label = "pillDragX")
    val pillHeight by animateDpAsState(
        targetValue = if (isCompacted) 30.dp else 48.dp,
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
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) progress.coerceIn(0.06f, 0.98f) else 0f,
        animationSpec = SafariMotion.snappySpring,
        label = "loadProgress"
    )

    val domainText = if (tab.isStartPage) "Search or enter website" else BrowserUtils.formatDisplayDomain(tab.url)
    val isSecure = !tab.isStartPage && BrowserUtils.isSecureUrl(tab.url)

    // Scrolled down, iOS shrinks the bar to a capsule that only just holds the site's name
    val compactStyle = SafariTypography.caption.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenWidth = com.ios.safari.ui.theme.screenConfiguration().screenWidthDp.dp - widthTaken
    val compactWidth = remember(domainText, isSecure, density) {
        val text = with(density) { measurer.measure(domainText, compactStyle, maxLines = 1).size.width.toDp() }
        (text + if (isSecure) 38.dp else 52.dp).coerceIn(94.dp, 230.dp)
    }
    val pillHorizontalPad by animateDpAsState(
        targetValue = if (isCompacted) ((screenWidth - compactWidth) / 2).coerceAtLeast(16.dp) else if (isCompactLayout) 22.dp else 16.dp,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.8f, stiffness = 360f),
        label = "pillHPad"
    )
    // and it drops towards the bottom edge
    // Compact, it sits over the gesture bar as on iOS; with three button navigation it stays above
    val navInset = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val edgePad by animateDpAsState(
        targetValue = navInset + if (!isCompacted) 10.dp else if (navInset > 32.dp) 2.dp else -(navInset - 12.dp).coerceAtLeast(0.dp),
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.8f, stiffness = 360f),
        label = "pillEdge"
    )

    // The one address capsule, upright and on its side, so glass, gestures and menus are the same
    val addressCapsule: @Composable (Modifier) -> Unit = { place ->
                // CENTER FULL STADIUM LIQUID GLASS PILL: Address / Search Capsule
                val elasticStretch = 1f + (abs(animatedDragX) / 1400f).coerceAtMost(0.06f)
                Box(
                    modifier = place
                        .onGloballyPositioned { AddressAnchor.bounds = it.boundsInWindow() }
                        .offset {
                            IntOffset(
                                animatedDragX.roundToInt(),
                                0
                            )
                        }
                        .graphicsLayer {
                            scaleX = elasticStretch
                            scaleY = 1f / elasticStretch.coerceAtLeast(1f)
                            // The page menu's drop takes the pill in
                            alpha = if (AddressAnchor.covered) 0f else MenuMorph.pillAlpha(MenuMorph.progress)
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
                        // Keyed on the layout, or the swipe keeps the rule of the layout it started in
                        .onGloballyPositioned { barAt[0] = it }
                        .pointerInput(layoutMode) {
                            if (!isTopLayout && layoutMode != "ipad") {
                                // The page follows the finger. Positions are read on the screen,
                                // since this bar shrinks along with the page it belongs to
                                var start = Offset.Zero
                                var total = Offset.Zero
                                val speed = androidx.compose.ui.input.pointer.util.VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        start = Offset.Unspecified
                                        total = Offset.Zero
                                        speed.resetTracking()
                                    },
                                    onDragEnd = {
                                        if (start != Offset.Unspecified) {
                                            val rise = speed.calculateVelocity().y
                                            val up = total.y < -65.dp.toPx() && rise < 300.dp.toPx() || rise < -800.dp.toPx()
                                            if (up) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSwipeUpEnd(up)
                                        }
                                    },
                                    onDragCancel = { if (start != Offset.Unspecified) onSwipeUpEnd(false) },
                                    onVerticalDrag = { change, delta ->
                                        val at = barAt[0]?.takeIf { it.isAttached }?.localToRoot(change.position)
                                        if (at != null && (start != Offset.Unspecified || delta < 0)) {
                                            if (start == Offset.Unspecified) start = at
                                            total = at - start
                                            speed.addPosition(change.uptimeMillis, at)
                                            onSwipeUpDrag(total)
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
                            .liquidPress()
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
                            AddressMenu(
                                expanded = showAddressMenu,
                                onDismiss = { showAddressMenu = false },
                                model = tabsMenu,
                                pageActions = buildList {
                                    if (!tab.isStartPage) {
                                        add("Copy" to { clipboard.setText(androidx.compose.ui.text.AnnotatedString(tab.url)) })
                                        add("Share" to onShare)
                                    }
                                    val copied = if (showAddressMenu) clipboard.getText()?.text?.trim().orEmpty() else ""
                                    if (copied.isNotEmpty()) add("Paste and Go" to { onOpenInput(copied) })
                                },
                                onVoiceSearch = onVoiceSearch
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = if (isCompacted) 10.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // iPad's Compact Tab Bar keeps the open tab's close button inside the field
                                LocalAddressLeading.current?.invoke()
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
                                                .onGloballyPositioned {
                                                    MenuMorph.buttonX = it.positionInWindow().x + it.size.width / 2f
                                                    MenuMorph.buttonBounds = it.boundsInWindow()
                                                }
                                                .iosBounceClick { onPageMenu() }
                                                .clip(CircleShape),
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
                                    val domainStyle = if (isCompacted) {
                                        compactStyle
                                    } else if (tab.isStartPage) {
                                        SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium)
                                    } else {
                                        SafariTypography.callout.copy(fontWeight = FontWeight.Medium)
                                    }
                                    // The placeholder shrinks to fit rather than being cut off on a narrow screen
                                    val fitting = tab.isStartPage && !isCompacted
                                    var fit by remember(screenWidth, density) { mutableFloatStateOf(1f) }
                                    // Where even the smaller text does not fit, a single word is better than a cut one
                                    var short by remember(screenWidth, density) { mutableStateOf(false) }
                                    Text(
                                        text = if (fitting && short) "Search" else domainText,
                                        style = if (fitting) domainStyle.copy(fontSize = domainStyle.fontSize * fit) else domainStyle,
                                        color = if (tab.isStartPage) colors.secondaryLabel else colors.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = {
                                            if (fitting && it.hasVisualOverflow) {
                                                if (fit > 0.8f) fit -= 0.05f else short = true
                                            }
                                        }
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
                                                .iosBounceClick { onVoiceSearch() }
                                                .clip(CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(SafariIcon.Mic, colors.secondaryLabel, size = 17.dp)
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .iosBounceClick { onReloadOrStop() }
                                                .clip(CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(
                                                icon = if (isLoading) SafariIcon.Stop else SafariIcon.Reload,
                                                tint = colors.label,
                                                size = 19.dp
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
    }

    if (layoutMode == "ipad") {
        PadToolbar(
            tab = tab,
            canGoBack = canGoBack || !tab.isStartPage, canGoForward = canGoForward,
            address = addressCapsule,
            onBack = onBack, onBackLongPress = onBackLongPress,
            onForward = onForward, onForwardLongPress = onForwardLongPress,
            onBookmarks = onBookmarks, onBookmarksLongPress = onBookmarksLongPress,
            onShare = onShare, onNewTab = onNewTab, onTabs = onTabs, tabsMenu = tabsMenu,
            sidebarShown = sidebarShown, onSidebar = onSidebar,
            compact = compactTabs,
            group = padGroup,
            atBottom = barAtBottom,
            modifier = modifier
        )
        return
    }

    // Ultra-subtle progressive scroll-edge mist (NO solid opaque slab!)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .let {
                if (isTopLayout) it.statusBarsPadding() else it
            }
            .padding(
                top = if (isTopLayout) 6.dp else 0.dp,
                bottom = if (isTopLayout) 6.dp else edgePad.coerceAtLeast(0.dp)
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
                    .padding(horizontal = pillHorizontalPad.coerceAtLeast(0.dp)),
                horizontalArrangement = Arrangement.spacedBy(if (isCompactLayout && !isCompacted) 8.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Back, and once there is somewhere to go forward to, Back and Forward in one
                // capsule, as on iPhone
                if (isCompactLayout && sideWidth > 1.dp) {
                    val back = canGoBack || !tab.isStartPage
                    val forwardRoom by animateDpAsState(
                        if (canGoForward) sideWidth * 0.65f else 0.dp,
                        spring(dampingRatio = 1f, stiffness = 500f), label = "forwardRoom"
                    )
                    Box(
                        modifier = Modifier
                            .size(sideWidth + forwardRoom, sideWidth)
                            .liquidPress()
                            .graphicsLayer {
                                scaleX = sideScale
                                scaleY = sideScale
                                alpha = sideScale * MenuMorph.sideAlpha(MenuMorph.progress)
                            }
                    ) {
                        LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, modifier = Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxSize()) {
                                Box(
                                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).combinedClickable(
                                        enabled = back,
                                        onClick = onBack,
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onBackLongPress()
                                        }
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(
                                        SafariIcon.Back,
                                        if (back) colors.toolbarIcon else colors.toolbarIconDisabled,
                                        size = 20.dp,
                                        strokeWidth = 2.15f
                                    )
                                }
                                if (canGoForward) Box(
                                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).combinedClickable(
                                        onClick = onForward,
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onForwardLongPress()
                                        }
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(SafariIcon.Forward, colors.toolbarIcon, size = 20.dp, strokeWidth = 2.15f)
                                }
                            }
                        }
                    }
                }

                addressCapsule(Modifier.weight(1f))

                // RIGHT SCULPTED LIQUID GLASS CIRCLE: All Tabs (iOS 27.3 signature fix!)
                if (isCompactLayout && sideWidth > 1.dp) {
                    Box(
                        modifier = Modifier
                            .size(sideWidth)
                            .liquidPress()
                            .graphicsLayer {
                                scaleX = sideScale
                                scaleY = sideScale
                                alpha = sideScale * MenuMorph.sideAlpha(MenuMorph.progress)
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
                                }
                            }
                        }
                        // Long-press quick menu on All Tabs (exact iOS 27 behavior!)
                        tabsMenu?.let { TabsMenu(showTabsQuickMenu, { showTabsQuickMenu = false }, it) }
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
                    onTabs = onTabs,
                    tabsMenu = tabsMenu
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
    modifier: Modifier = Modifier,
    tabsMenu: TabsMenuModel? = null
) {
    var showTabsMenu by remember { mutableStateOf(false) }
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 14.dp,
        modifier = modifier
            .liquidPress()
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
                modifier = Modifier.size(42.dp).clip(CircleShape).combinedClickable(
                    onClick = onTabs,
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); showTabsMenu = true }
                ),
                contentAlignment = Alignment.Center
            ) {
                tabsMenu?.let { TabsMenu(showTabsMenu, { showTabsMenu = false }, it) }
                Box(modifier = Modifier.size(21.dp), contentAlignment = Alignment.Center) {
                    SafariGlyph(SafariIcon.Tabs, colors.toolbarIcon, size = 21.dp)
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
/** Where the toolbar's address field is, so that a new tab can be typed into right there, as on iPad. */
private object AddressAnchor {
    var bounds by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var covered by mutableStateOf(false)
}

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
    safariSuggestions: Boolean = true,
    quickSites: List<com.ios.safari.data.QuickSite> = emptyList(),
    onTopHit: (String) -> Unit = {},
    /** Landscape keeps the field at the top, as Safari on iPad. */
    fieldOnTop: Boolean = false,
    onShare: (String) -> Unit = {},
    onAddReadingList: (String) -> Unit = {},
    onPasswords: () -> Unit = {},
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
    val editMenu = remember(visible) { SafariTextToolbar() }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var fieldBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val wholeSelected by rememberUpdatedState(field.text.isNotEmpty() && field.selection.length == field.text.length)
    fun replace(with: String) {
        val from = field.selection.min
        val text = field.text.replaceRange(from, field.selection.max, with)
        field = TextFieldValue(text, TextRange(from + with.length))
        onQueryChange(text)
    }
    fun selected() = field.text.substring(field.selection.min, field.selection.max)
    // A tap on the selected address brings the menu, as on iPhone, instead of dropping the selection
    fun offerForAll() = editMenu.showMenu(
        fieldBounds,
        onCopyRequested = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(selected())) },
        onPasteRequested = if (clipboard.hasText()) ({ replace(clipboard.getText()?.text.orEmpty()) }) else null,
        onCutRequested = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(selected())); replace("") },
        onSelectAllRequested = null
    )
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) keyboard?.hide()
    }

    LaunchedEffect(visible) {
        if (visible) {
            try { focusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    // A new tab in landscape is typed into in the toolbar itself, with the Start Page left showing
    val anchor = AddressAnchor.bounds.takeIf { fieldOnTop && currentUrl.isEmpty() }
    DisposableEffect(visible && anchor != null) {
        AddressAnchor.covered = visible && anchor != null
        onDispose { AddressAnchor.covered = false }
    }
    val density = LocalDensity.current

    val searchRow: @Composable (() -> Unit) -> Unit = { submitTyped ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (anchor != null) 0.dp else 14.dp, vertical = if (anchor != null) 0.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val capsule: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (fieldOnTop) {
                            if (currentUrl.isEmpty()) SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 18.dp)
                            else SiteMonogramAvatar(
                                title = "", url = currentUrl, size = 22.dp, cornerRadius = 11.dp,
                                favicon = faviconsByHost[BrowserUtils.extractHost(currentUrl)]
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        CompositionLocalProvider(androidx.compose.ui.platform.LocalTextToolbar provides editMenu) {
                        BasicTextField(
                            value = field,
                            onValueChange = {
                                if (it.text != field.text) editMenu.hide()
                                field = it
                                if (it.text != query) onQueryChange(it.text)
                            },
                            singleLine = true,
                            textStyle = SafariTypography.body.copy(color = colors.label),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { submitTyped() }),
                            modifier = Modifier.weight(1f)
                                .onGloballyPositioned { fieldBounds = it.boundsInWindow() }
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        if (!wholeSelected) return@awaitEachGesture
                                        down.consume()
                                        while (true) {
                                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                                .firstOrNull { it.id == down.id } ?: break
                                            change.consume()
                                            if (!change.pressed) { offerForAll(); break }
                                        }
                                    }
                                }
                                .focusRequester(focusRequester),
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
                        }
                        AddressEditMenu(
                            editMenu,
                            link = field.text.trim().takeIf { '.' in it && ' ' !in it },
                            onOpenLink = { onSubmit(it) },
                            onAddReadingList = onAddReadingList,
                            onShare = onShare,
                            onPasswords = onPasswords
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
                // In the panel the field lies flat on it, as on iPad, and a tap outside closes
                val height = anchor?.let { with(density) { it.height.toDp() } } ?: 48.dp
                if (fieldOnTop && anchor == null) Box(Modifier.weight(1f).height(height)) { capsule() }
                else LiquidGlassSurface(shape = CircleShape, elevation = 12.dp, modifier = Modifier.weight(1f).height(height)) { capsule() }
                if (!fieldOnTop) LiquidGlassCircleButton(onClick = onDismiss, size = 48.dp) {
                    SafariGlyph(SafariIcon.Close, colors.label, size = 18.dp, strokeWidth = 2.2f)
                }
            }
    }

    AnimatedVisibility(
        visible = visible,
        // The field rises with the keyboard and the results settle in behind it
        // The iPad panel does its own growing below, so the dimming only fades
        enter = fadeIn(SafariMotion.quickFade) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 340f)) { if (fieldOnTop) 0 else it / 7 },
        exit = fadeOut(SafariMotion.quickFade) + slideOutVertically { if (fieldOnTop) 0 else it / 10 }
    ) {
        // Landscape, as iPad: a panel at the top of the dimmed page; a tap beside it closes it
        // On a new tab nothing is dimmed and the Start Page still takes taps
        val behind = if (!fieldOnTop || anchor != null) Modifier.fillMaxSize() else Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.5f else 0.06f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
        val screen = com.ios.safari.ui.theme.screenConfiguration().screenWidthDp
        Box(behind) {
        Column(
            modifier = if (!fieldOnTop) Modifier
                .fillMaxSize()
                .background(if (colors.isDark) Color(0xFF000000) else colors.groupedBackground)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            else if (anchor != null) Modifier
                .windowInsetsPadding(WindowInsets.ime)
                // Once something is typed the list may be wider than the field, so titles are not cut short
                .offset {
                    val wide = if (query.isEmpty()) anchor.width else maxOf(anchor.width, minOf(screen - 24, 620).dp.toPx())
                    val left = if (query.isEmpty()) anchor.left else (anchor.center.x - wide / 2f)
                        .coerceIn(12.dp.toPx(), maxOf(12.dp.toPx(), screen.dp.toPx() - 12.dp.toPx() - wide))
                    IntOffset(left.roundToInt(), anchor.top.roundToInt())
                }
                .width(with(density) {
                    if (query.isEmpty()) anchor.width.toDp() else maxOf(anchor.width.toDp(), minOf(screen - 24, 620).dp)
                })
                // Only once something is typed is there a list, and a panel under the field to hold it
                .then(
                    if (query.isEmpty()) Modifier else Modifier
                        .shadow(24.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (colors.isDark) Color(0xFC2C2C2E) else Color(0xFCFBFBFD))
                )
            else Modifier
                .align(Alignment.TopCenter)
                // Grows out of the address bar above it, and goes back into it
                .animateEnterExit(
                    enter = scaleIn(spring(dampingRatio = 0.82f, stiffness = 380f), 0.55f, TransformOrigin(0.5f, 0f)),
                    exit = scaleOut(spring(stiffness = 600f), 0.7f, TransformOrigin(0.5f, 0f))
                )
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(if (colors.isDark) Color(0xFC2C2C2E) else Color(0xFCFBFBFD))
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            // Exact photo-4 TOP 4-icon Liquid Glass pill (Search active!)
            if (!fieldOnTop) com.ios.safari.ui.screens.TopHomeSegmentPill(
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
            // The best match by address, offered as a row to tap. Go always loads what was typed,
            // so a new search never turns into a site visited before
            val topHit = remember(qLower, history, bookmarks, safariSuggestions) {
                if (!safariSuggestions || qLower.length < 2 || ' ' in qLower) null
                else (history.map { it.url } + bookmarks.map { it.url })
                    .filter { it.startsWith("http") }
                    .groupBy { BrowserUtils.extractHost(it).removePrefix("www.") }
                    .filterKeys { it.startsWith(qLower.removePrefix("www.")) }
                    .maxByOrNull { it.value.size }
                    ?.let { (host, urls) -> host to "https://" + BrowserUtils.extractHost(urls.first()) }
            }
            // Named a site and then words: that site's own search
            val quick = remember(typed, quickSites) { com.ios.safari.util.QuickSearch.match(typed, quickSites) }
            // Once the typing settles on a top hit, it is fetched ahead
            LaunchedEffect(topHit?.second) {
                val url = topHit?.second ?: return@LaunchedEffect
                kotlinx.coroutines.delay(600)
                onTopHit(url)
            }
            var onPage by remember { mutableIntStateOf(0) }
            LaunchedEffect(qLower, currentUrl) {
                onPage = 0
                if (qLower.length >= 2 && currentUrl.isNotEmpty()) onCountOnPage(qLower) { onPage = it }
            }
            val favoritesFolder = LocalFavoritesFolder.current
            val favorites = remember(bookmarks, favoritesFolder) { com.ios.safari.data.startFavorites(bookmarks, favoritesFolder) }
            val submitTyped = { onSubmit(query) }
            if (fieldOnTop) searchRow(submitTyped)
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

            // One list for all three, each address once: open tabs first, then bookmarks, then history
            val places = (
                matchingTabs.map { t ->
                    t.url to Place(SafariIcon.Tabs, t.title, BrowserUtils.formatDisplayDomain(t.url) + " · Switch to Tab") { onSwitchToTab(t.id) }
                } + matchingBookmarks.map { b ->
                    b.url to Place(SafariIcon.Book, b.title, BrowserUtils.formatDisplayDomain(b.url)) { onSubmit(b.url) }
                } + matchingHistory.map { h ->
                    val visited = android.text.format.DateUtils.getRelativeTimeSpanString(h.visitedAt).toString()
                    h.url to Place(SafariIcon.Clock, h.title, BrowserUtils.formatDisplayDomain(h.url) + " · Visited " + visited) { onSubmit(h.url) }
                }
            ).distinctBy { it.first }.take(5).map { it.second }.takeIf { safariSuggestions }.orEmpty()

            // Middle Scrollable List: Recent Searches (when empty) OR live results (when typing)
            if (anchor == null || typed.isNotEmpty()) LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f, fill = !fieldOnTop).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (typed.isEmpty()) {
                    if (favorites.isNotEmpty()) {
                        item {
                            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                var showAll by remember { mutableStateOf(true) }
                                if (fieldOnTop) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Favorites", Modifier.weight(1f), style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp), color = colors.label)
                                    Row(Modifier.iosBounceClick { showAll = !showAll }, verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (showAll) "Show Less" else "Show All", style = SafariTypography.subheadline, color = colors.secondaryLabel)
                                        Spacer(Modifier.width(4.dp))
                                        SafariGlyph(if (showAll) SafariIcon.ChevronDown else SafariIcon.ChevronRight, colors.secondaryLabel, size = 12.dp)
                                    }
                                }
                                else Text("Favorites", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryLabel)
                                val across = if (fieldOnTop && com.ios.safari.ui.theme.screenConfiguration().screenWidthDp >= 600) 6 else 4
                                favorites.take(if (!fieldOnTop) 8 else if (showAll) 18 else across).chunked(across).forEach { row ->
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
                                        repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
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
                    if (quick != null) {
                        item {
                            IosInsetGroup(header = "Website Search") {
                                IosRow(
                                    title = "Search ${quick.first.host}", subtitle = quick.second, leadingIcon = SafariIcon.Search,
                                    leadingIconTint = colors.accent,
                                    onClick = { onSubmit(com.ios.safari.util.QuickSearch.url(quick.first, quick.second)) }
                                )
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
                    // As in Safari: what was typed comes first, lit, then what the engine suggests
                    item { SuggestionHeader("$searchEngineName Suggestions") }
                    val completions = (listOf(query) + suggestions.filter { !it.equals(query, ignoreCase = true) })
                        .take(if (places.isEmpty()) 10 else 5)
                    items(completions.size) { index ->
                        val s = completions[index]
                        SuggestionRow(s, query, lit = index == 0, onClick = { onSubmit(s) }, onFill = { onQueryChange(s) })
                    }
                    if (places.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(12.dp))
                            SuggestionHeader("Bookmarks, History and Tabs")
                        }
                        items(places.size) { index ->
                            val place = places[index]
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    .clickable { place.open() }.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SafariGlyph(place.icon, colors.secondaryLabel, size = 18.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(place.title, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(place.detail, style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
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

                }
            }

            if (!fieldOnTop) searchRow(submitTyped)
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
        tintColor = com.ios.safari.ui.theme.DarkSafariColors.popupTint,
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

/**
 * How much of the bottom of the screen the expanded bars cover, which the web page leaves free. It
 * does not follow the bar shrinking on scroll, so the page is never resized while it moves.
 */
fun webBottomInset(layoutMode: String, navBar: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp = navBar + when (layoutMode) {
    "top" -> 68.dp
    "ipad" -> 0.dp
    "bottom" -> 122.dp
    else -> 62.dp
}

private class Place(val icon: SafariIcon, val title: String, val detail: String, val open: () -> Unit)

@Composable
private fun SuggestionHeader(title: String) {
    Text(
        title,
        style = SafariTypography.footnote.copy(fontWeight = FontWeight.SemiBold),
        color = SafariTheme.colors.secondaryLabel,
        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
    )
}

/** A suggestion: the part already typed in full colour, what it would add in grey. */
@Composable
private fun SuggestionRow(text: String, typed: String, lit: Boolean, onClick: () -> Unit, onFill: () -> Unit) {
    val colors = SafariTheme.colors
    val shown = if (text.startsWith(typed, ignoreCase = true)) typed.length else 0
    Row(
        modifier = Modifier.fillMaxWidth().clip(CircleShape)
            .background(if (lit) colors.label.copy(alpha = 0.07f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SafariGlyph(SafariIcon.Search, colors.label, size = 17.dp)
        Spacer(Modifier.width(14.dp))
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(text)
                if (!lit && shown in 1 until text.length) {
                    addStyle(androidx.compose.ui.text.SpanStyle(color = colors.secondaryLabel), shown, text.length)
                }
            },
            style = SafariTypography.body, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!lit) SafariGlyph(SafariIcon.ArrowDownLeftCircle, colors.tertiaryLabel, size = 19.dp, modifier = Modifier.clickable(onClick = onFill))
    }
}

/** The same once the toolbar has shrunk on scroll: the small capsule and no more. */
fun compactBarInset(layoutMode: String, navBar: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp = when {
    layoutMode == "top" || layoutMode == "ipad" -> navBar
    else -> (if (navBar > 32.dp) navBar + 2.dp else if (navBar < 12.dp) navBar else 12.dp) + 32.dp
}
