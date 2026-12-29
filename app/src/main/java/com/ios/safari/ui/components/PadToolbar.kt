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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    address: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    progress: Float,
    downloading: Boolean,
    onAddressTap: () -> Unit,
    onBack: () -> Unit,
    onBackLongPress: () -> Unit,
    onForward: () -> Unit,
    onForwardLongPress: () -> Unit,
    onBookmarks: () -> Unit,
    onBookmarksLongPress: () -> Unit,
    onPageMenu: () -> Unit,
    onReloadOrStop: () -> Unit,
    onVoiceSearch: () -> Unit,
    onDownloads: () -> Unit,
    onDownloadButtonPlaced: (Offset) -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onTabs: () -> Unit,
    tabsMenu: TabsMenuModel?,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    var showTabsMenu by remember { mutableStateOf(false) }
    val phone = LocalConfiguration.current.smallestScreenWidthDp < 600
    val side = landscapeSideInset()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(PAD_BAR)
            .padding(start = side + 12.dp, end = side + 12.dp, top = 10.dp, bottom = 6.dp)
    ) {
        // The address sits in the middle of the screen, clear of the wider of the two groups
        val addressWidth = (maxWidth - 312.dp).coerceIn(160.dp, if (phone) 368.dp else 620.dp)
        Row(
            Modifier.align(Alignment.CenterStart),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.liquidPress()) {
                Row {
                    PadButton(SafariIcon.Back, canGoBack, onBackLongPress, onBack)
                    // Forward only takes room once there is somewhere to go, as on iPhone
                    if (canGoForward) PadButton(SafariIcon.Forward, true, onForwardLongPress, onForward)
                }
            }
            LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.liquidPress()) {
                PadButton(SafariIcon.Book, onLongClick = onBookmarksLongPress, onClick = onBookmarks)
            }
        }
        Box(Modifier.align(Alignment.Center).width(addressWidth).fillMaxHeight()) {
            LiquidGlassSurface(
                shape = CircleShape,
                elevation = 10.dp,
                modifier = Modifier.liquidPress().fillMaxSize()
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .onGloballyPositioned {
                                MenuMorph.buttonX = it.positionInWindow().x + it.size.width / 2f
                                MenuMorph.buttonBounds = it.boundsInWindow()
                            }
                            .clip(CircleShape)
                            .clickable(enabled = !tab.isStartPage, onClick = onPageMenu),
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(
                            if (tab.isStartPage) SafariIcon.Search else SafariIcon.MenuBarsLeft,
                            if (tab.isReaderMode) colors.accent else colors.label,
                            size = 18.dp
                        )
                    }
                    Text(
                        address,
                        modifier = Modifier.weight(1f).clickable(onClick = onAddressTap).padding(horizontal = 4.dp),
                        style = SafariTypography.callout.copy(fontWeight = FontWeight.Medium),
                        color = if (tab.isStartPage) colors.secondaryLabel else colors.label,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (downloading) {
                        Box(
                            Modifier.size(34.dp)
                                .onGloballyPositioned { onDownloadButtonPlaced(it.boundsInRoot().center) }
                                .clip(CircleShape).clickable(onClick = onDownloads),
                            contentAlignment = Alignment.Center
                        ) { SafariGlyph(SafariIcon.Download, colors.accent, size = 16.dp) }
                    }
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .clickable(onClick = if (tab.isStartPage) onVoiceSearch else onReloadOrStop),
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(
                            if (tab.isStartPage) SafariIcon.Mic else if (isLoading) SafariIcon.Stop else SafariIcon.Reload,
                            colors.label,
                            size = 18.dp
                        )
                    }
                }
                if (isLoading) {
                    Box(
                        Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp)
                            .fillMaxWidth(progress.coerceIn(0.06f, 1f)).height(2.5.dp)
                            .clip(CircleShape).background(colors.accent)
                    )
                }
            }
        }
        LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.align(Alignment.CenterEnd).liquidPress()) {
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
        LiquidGlassSurface(shape = CircleShape, elevation = 6.dp, modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(2.dp)) {
                // Every tab gets an equal share; only as many as can still be read, around the open one
                val room = (maxWidth / 112.dp).toInt().coerceIn(3, 8)
                val at = tabs.indexOfFirst { it.id == activeId }
                val start = (at - room / 2).coerceIn(0, (tabs.size - room).coerceAtLeast(0))
                val shown = tabs.drop(start).take(room)
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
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
                                .clip(CircleShape)
                                .background(if (active) colors.label.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { onSelect(tab.id) }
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
}
