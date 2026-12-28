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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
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
import com.ios.safari.data.TabItem
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The height of the landscape toolbar, and of the row of tabs a tablet shows under it. */
val PAD_BAR = 60.dp
val PAD_TABS = 36.dp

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
 * Landscape, as Safari on iPad: one bar on top with back, forward and bookmarks, the address in
 * the middle, then share, new tab and tabs.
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
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            // A camera cut-out or the navigation buttons may be at either side
            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal))
            .height(PAD_BAR)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassSurface(shape = CircleShape, elevation = 10.dp) {
            Row(Modifier.padding(horizontal = 4.dp)) {
                PadButton(SafariIcon.Back, canGoBack, onBackLongPress, onBack)
                PadButton(SafariIcon.Forward, canGoForward, onForwardLongPress, onForward)
                PadButton(SafariIcon.Book, onLongClick = onBookmarksLongPress, onClick = onBookmarks)
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            LiquidGlassSurface(
                shape = CircleShape,
                elevation = 10.dp,
                modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth().fillMaxHeight()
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
        LiquidGlassSurface(shape = CircleShape, elevation = 10.dp) {
            Row(Modifier.padding(horizontal = 4.dp)) {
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

/** A tablet's row of open tabs, under the toolbar. */
@Composable
fun PadTabStrip(
    tabs: List<TabItem>,
    activeId: String,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp)
            .height(PAD_TABS - 4.dp)
    ) {
        // Every tab gets an equal share; past the width of one screen they would be too small to read
        val shown = tabs.indexOfFirst { it.id == activeId }.let { at ->
            val start = (at - 4).coerceIn(0, (tabs.size - 8).coerceAtLeast(0))
            tabs.drop(start).take(8)
        }
        Row(Modifier.fillMaxSize().padding(2.dp)) {
            shown.forEach { tab ->
                val active = tab.id == activeId
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (active) colors.label.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onSelect(tab.id) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(26.dp).clip(CircleShape).clickable { onClose(tab.id) }, contentAlignment = Alignment.Center) {
                        if (active) SafariGlyph(SafariIcon.Close, colors.secondaryLabel, size = 10.dp)
                    }
                    Text(
                        tab.title.ifBlank { tab.url },
                        modifier = Modifier.weight(1f).padding(end = 26.dp),
                        style = SafariTypography.caption.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (active) colors.label else colors.secondaryLabel,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
