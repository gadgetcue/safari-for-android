package com.ios.safari.ui.screens

import com.ios.safari.ui.theme.popupTint
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.ios.safari.ui.components.iosBounce
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.ClosedTabItem
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.ReadingListItem
import com.ios.safari.data.StartPageConfig
import com.ios.safari.ui.components.LiquidGlassSurface
import com.ios.safari.ui.components.SafariWallpaperBackground
import com.ios.safari.ui.components.SiteMonogramAvatar
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartPageView(
    config: StartPageConfig,
    isPrivate: Boolean,
    groupName: String,
    favorites: List<BookmarkItem>,
    readingList: List<ReadingListItem>,
    history: List<HistoryItem>,
    closedTabs: List<ClosedTabItem>,
    trackersBlocked: Int,
    faviconsByHost: Map<String, Bitmap>,
    bottomContentPadding: Dp,
    topContentPadding: Dp,
    onOpenUrl: (String) -> Unit,
    onAddFavorite: () -> Unit,
    onEditFavorite: (BookmarkItem) -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onOpenBookmarks: () -> Unit = {},
    onOpenReadingList: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onRestoreClosedTab: (ClosedTabItem) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenTabGroups: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    val haptic = LocalHapticFeedback.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val frequentlyVisited = remember(history) {
        history.sortedByDescending { it.visitCount }.take(4)
    }
    val suggestions = remember(history) {
        if (history.isNotEmpty()) history.take(3).map { it.title to it.url }
        else listOf(
            "Apple Newsroom" to "https://www.apple.com/newsroom/",
            "Wikipedia Featured" to "https://en.wikipedia.org/wiki/Main_Page",
            "TechCrunch" to "https://techcrunch.com"
        )
    }
    val highContrastWallpaper = !isPrivate && config.wallpaperId == "obsidian"
    val sectionTitleColor = if (highContrastWallpaper) Color.White else colors.label
    val sectionSubColor = if (highContrastWallpaper) Color(0xB3EBEBF5) else colors.secondaryLabel

    Box(modifier = modifier.fillMaxSize()) {
        SafariWallpaperBackground(
            wallpaperId = config.wallpaperId,
            isPrivate = isPrivate
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .iosBounce(),
            overscrollEffect = null,
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = topContentPadding + 16.dp,
                bottom = bottomContentPadding + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Header / Private Banner
            item {
                if (isPrivate) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x28FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                SafariGlyph(SafariIcon.PrivateMask, Color.White, size = 22.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Private Browsing",
                                style = SafariTypography.largeTitle.copy(fontSize = 28.sp),
                                color = Color.White
                            )
                        }
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            tintColor = com.ios.safari.ui.theme.SafariTheme.colors.popupTint,
                            elevation = 6.dp
                        ) {
                            Text(
                                text = "Safari won’t remember the pages you visited, your search history, or your AutoFill information after you close a tab. Known trackers are automatically blocked from loading.",
                                style = SafariTypography.subheadline,
                                color = Color(0xCCEBEBF5),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Exact iOS 27.3 Start Page top floating Liquid Glass quick-access pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassSurface(shape = CircleShape, elevation = 8.dp) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp).iosBounceClick { onOpenBookmarks() }.clip(CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariGlyph(SafariIcon.Book, colors.label, size = 18.dp)
                                    }
                                    Box(
                                        modifier = Modifier.size(34.dp).iosBounceClick { onOpenReadingList() }.clip(CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariGlyph(SafariIcon.Glasses, colors.label, size = 18.dp)
                                    }
                                    Box(
                                        modifier = Modifier.size(34.dp).iosBounceClick { onOpenHistory() }.clip(CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariGlyph(SafariIcon.Clock, colors.label, size = 18.dp)
                                    }
                                    Box(
                                        modifier = Modifier.size(34.dp).iosBounceClick { onOpenDownloads() }.clip(CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SafariGlyph(SafariIcon.Download, colors.label, size = 17.dp)
                                    }
                                }
                            }
                            LiquidGlassSurface(
                                shape = CircleShape,
                                elevation = 8.dp,
                                modifier = Modifier.iosBounceClick { onOpenTabGroups() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SafariGlyph(SafariIcon.TabGroups, colors.accent, size = 15.dp)
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = groupName,
                                        style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.label
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (groupName == "Tabs") "Favorites" else groupName,
                            style = SafariTypography.largeTitle.copy(fontSize = 31.sp),
                            color = sectionTitleColor
                        )
                    }
                }
            }

            // Favorites Grid (4 columns, iconic iOS rounded squares)
            if (config.showFavorites) {
                item {
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(260)) + slideInVertically { 24 }
                    ) {
                        val tiles = favorites + listOf<BookmarkItem?>(null) // null = '+' tile
                        val rows = tiles.chunked(4)
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        if (item != null) {
                                            val host = BrowserUtils.extractHost(item.url)
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .combinedClickable(
                                                        onClick = { onOpenUrl(item.url) },
                                                        onLongClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            onEditFavorite(item)
                                                        }
                                                    ),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                SiteMonogramAvatar(
                                                    title = item.title,
                                                    url = item.url,
                                                    size = 62.dp,
                                                    cornerRadius = 15.dp,
                                                    favicon = faviconsByHost[host]
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = item.title,
                                                    style = SafariTypography.caption,
                                                    color = sectionTitleColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .iosBounceClick { onAddFavorite() },
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                LiquidGlassSurface(
                                                    shape = RoundedCornerShape(15.dp),
                                                    elevation = 3.dp,
                                                    modifier = Modifier.size(62.dp)
                                                ) {
                                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                        SafariGlyph(SafariIcon.Plus, colors.secondaryLabel, size = 24.dp)
                                                    }
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = "Add",
                                                    style = SafariTypography.caption,
                                                    color = sectionSubColor,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    repeat(4 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Privacy Report Card
            if (config.showPrivacyReport) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Privacy Report",
                            style = SafariTypography.title2,
                            color = sectionTitleColor
                        )
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            elevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosBounceClick { onOpenPrivacyReport() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x1F34C759)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(SafariIcon.LockShield, colors.green, size = 24.dp)
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = trackersBlocked.toString(),
                                    style = SafariTypography.title1.copy(fontSize = 28.sp),
                                    color = colors.label
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = if (trackersBlocked == 0) {
                                        "In the last seven days, Safari has kept trackers from profiling you."
                                    } else {
                                        "In the last seven days, Safari has prevented $trackersBlocked trackers from profiling you."
                                    },
                                    style = SafariTypography.footnote,
                                    color = colors.secondaryLabel,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 3
                                )
                                Spacer(Modifier.width(4.dp))
                                SafariGlyph(SafariIcon.ChevronRight, colors.tertiaryLabel, size = 16.dp)
                            }
                        }
                    }
                }
            }

            // Frequently Visited
            if (config.showFrequentlyVisited && !isPrivate && frequentlyVisited.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Frequently Visited",
                            style = SafariTypography.title2,
                            color = sectionTitleColor
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            frequentlyVisited.forEach { item ->
                                val host = BrowserUtils.extractHost(item.url)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .iosBounceClick { onOpenUrl(item.url) },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    SiteMonogramAvatar(
                                        title = item.title,
                                        url = item.url,
                                        size = 58.dp,
                                        cornerRadius = 14.dp,
                                        favicon = faviconsByHost[host]
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = BrowserUtils.formatDisplayDomain(item.url),
                                        style = SafariTypography.caption,
                                        color = sectionTitleColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat((4 - frequentlyVisited.size).coerceAtLeast(0)) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Suggestions (Siri-style)
            if (config.showSuggestions && !isPrivate) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Suggestions",
                            style = SafariTypography.title2,
                            color = sectionTitleColor
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(suggestions) { (title, url) ->
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = 5.dp,
                                    modifier = Modifier
                                        .width(220.dp)
                                        .iosBounceClick { onOpenUrl(url) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SiteMonogramAvatar(
                                            title = title,
                                            url = url,
                                            size = 42.dp,
                                            cornerRadius = 10.dp,
                                            favicon = faviconsByHost[BrowserUtils.extractHost(url)]
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = BrowserUtils.formatDisplayDomain(url),
                                                style = SafariTypography.caption,
                                                color = colors.secondaryLabel,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reading List Preview
            if (config.showReadingList && readingList.isNotEmpty() && !isPrivate) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reading List",
                                style = SafariTypography.title2,
                                color = sectionTitleColor
                            )
                            Text(
                                text = "Show All",
                                style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium),
                                color = colors.accent,
                                modifier = Modifier.iosBounceClick { onOpenReadingList() }
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(readingList.take(5), key = { it.id }) { item ->
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = 5.dp,
                                    modifier = Modifier
                                        .width(240.dp)
                                        .iosBounceClick { onOpenUrl(item.url) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SiteMonogramAvatar(
                                            title = item.title,
                                            url = item.url,
                                            size = 44.dp,
                                            cornerRadius = 11.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (!item.isRead) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.accent)
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                }
                                                Text(
                                                    text = item.title,
                                                    style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                                    color = colors.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = item.excerpt.ifBlank { BrowserUtils.formatDisplayDomain(item.url) },
                                                style = SafariTypography.caption,
                                                color = colors.secondaryLabel,
                                                maxLines = 2,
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

            // Recently Closed Tabs
            if (config.showRecentlyClosed && closedTabs.isNotEmpty() && !isPrivate) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Recently Closed Tabs",
                            style = SafariTypography.title2,
                            color = sectionTitleColor
                        )
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            elevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                closedTabs.take(3).forEachIndexed { idx, closed ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .iosBounceClick(scalePressed = 0.98f) { onRestoreClosedTab(closed) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SafariGlyph(SafariIcon.Clock, colors.secondaryLabel, size = 18.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = closed.title,
                                                style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium),
                                                color = colors.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = BrowserUtils.formatDisplayDomain(closed.url),
                                                style = SafariTypography.caption,
                                                color = colors.secondaryLabel,
                                                maxLines = 1
                                            )
                                        }
                                        SafariGlyph(SafariIcon.ArrowUpRight, colors.accent, size = 16.dp)
                                    }
                                    if (idx < closedTabs.take(3).lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 44.dp)
                                                .height(0.5.dp)
                                                .background(colors.separator)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Edit Start Page Pill Button
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSurface(
                        shape = CircleShape,
                        elevation = 4.dp,
                        modifier = Modifier.iosBounceClick { onOpenCustomize() }
                    ) {
                        Text(
                            text = "Edit",
                            style = SafariTypography.headline.copy(fontSize = 15.sp),
                            color = colors.label,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
