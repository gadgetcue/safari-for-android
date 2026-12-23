package com.ios.safari.ui.sheets

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.PrivacyRecord
import com.ios.safari.data.ReadingListItem
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SslDetails
import com.ios.safari.data.StartPageConfig
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosSegmentedControl
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.SafariWallpapers
import com.ios.safari.ui.components.SiteMonogramAvatar
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils

@Composable
private fun SheetHeader(
    title: String,
    trailingText: String = "Done",
    onTrailingClick: () -> Unit,
    leadingText: String? = null,
    onLeadingClick: (() -> Unit)? = null
) {
    val colors = SafariTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingText != null && onLeadingClick != null) {
            Text(
                text = leadingText,
                style = SafariTypography.body,
                color = colors.accent,
                modifier = Modifier.iosBounceClick { onLeadingClick() }
            )
        } else {
            Spacer(Modifier.width(48.dp))
        }
        Text(title, style = SafariTypography.headline.copy(fontSize = 17.sp), color = colors.label)
        Text(
            text = trailingText,
            style = SafariTypography.headline.copy(fontSize = 16.sp),
            color = colors.accent,
            modifier = Modifier.iosBounceClick { onTrailingClick() }
        )
    }
}

/**
 * iOS 18 Safari Page Menu (aA / Website Highlights Sheet)
 */
@Composable
fun PageMenuSheetContent(
    tab: TabItem,
    favicon: Bitmap?,
    zoomPercent: Int,
    hiddenItemsCount: Int,
    blockedOnPageCount: Int = 0,
    isAdBlockPaused: Boolean = false,
    isAdaptiveDarkActive: Boolean = false,
    isBookmarked: Boolean,
    onToggleReader: () -> Unit,
    onHideDistractions: () -> Unit,
    onRestoreDistractions: () -> Unit,
    onFindOnPage: () -> Unit,
    onTranslate: (String) -> Unit,
    onAdjustZoom: (Int) -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleAdBlockSite: () -> Unit = {},
    onToggleAdaptiveDarkSite: () -> Unit = {},
    onListenToPage: () -> Unit,
    onPrivacyReport: () -> Unit,
    onSslInfo: () -> Unit,
    onAddBookmark: () -> Unit,
    onAddReadingList: () -> Unit,
    onPrint: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var showTranslateLangs by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SiteMonogramAvatar(title = tab.title, url = tab.url, size = 40.dp, cornerRadius = 10.dp, favicon = favicon)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tab.title, style = SafariTypography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(BrowserUtils.formatDisplayDomain(tab.url), style = SafariTypography.footnote, color = colors.secondaryLabel, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.pillBackground)
                        .iosBounceClick { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    SafariGlyph(SafariIcon.Close, colors.secondaryLabel, size = 15.dp)
                }
            }
        }

        // Quick 4-button action tiles
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickMenuTile(
                    icon = SafariIcon.Reader,
                    label = if (tab.isReaderMode) "Hide Reader" else "Reader",
                    active = tab.isReaderMode,
                    onClick = { onDismiss(); onToggleReader() },
                    modifier = Modifier.weight(1f)
                )
                QuickMenuTile(
                    icon = SafariIcon.Sparkles,
                    label = "Hide Items",
                    onClick = onHideDistractions,
                    modifier = Modifier.weight(1f)
                )
                QuickMenuTile(
                    icon = SafariIcon.Search,
                    label = "Find",
                    onClick = onFindOnPage,
                    modifier = Modifier.weight(1f)
                )
                QuickMenuTile(
                    icon = SafariIcon.Waveform,
                    label = "Listen",
                    onClick = { onDismiss(); onListenToPage() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Ad & Tracker Blocker per-site Shield Card
        item {
            IosInsetGroup {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background((if (isAdBlockPaused) colors.orange else colors.green).copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SafariGlyph(
                            SafariIcon.ShieldBan,
                            if (isAdBlockPaused) colors.orange else colors.green,
                            size = 20.dp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAdBlockPaused) "Ad Blocker Paused" else "Ad & Tracker Blocker",
                            style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.label
                        )
                        Text(
                            text = if (isAdBlockPaused) "Paused for this website" else "$blockedOnPageCount ads & trackers blocked",
                            style = SafariTypography.caption,
                            color = colors.secondaryLabel
                        )
                    }
                    IosToggleSwitch(
                        checked = !isAdBlockPaused,
                        onCheckedChange = { onToggleAdBlockSite() },
                        activeColor = colors.green
                    )
                }
                IosDivider(startIndent = 62.dp)
                IosRow(
                    title = "Adaptive Dark Mode",
                    subtitle = "iOS 27.3 smart dark styling",
                    leadingIcon = SafariIcon.MoonStars,
                    leadingIconTint = if (isAdaptiveDarkActive) colors.purple else colors.secondaryLabel,
                    trailing = {
                        IosToggleSwitch(
                            checked = isAdaptiveDarkActive,
                            onCheckedChange = { onToggleAdaptiveDarkSite() },
                            activeColor = colors.purple
                        )
                    }
                )
            }
        }

        // Page Zoom Controls (- | 100% | +)
        item {
            IosInsetGroup {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Page Zoom", style = SafariTypography.body, color = colors.label)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.pillBackground),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "A",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.label,
                            modifier = Modifier.clickable { onAdjustZoom(-15) }.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                        Box(Modifier.width(0.6.dp).height(20.dp).background(colors.separator))
                        Text(
                            text = "$zoomPercent%",
                            style = SafariTypography.footnote.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.label,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Box(Modifier.width(0.6.dp).height(20.dp).background(colors.separator))
                        Text(
                            text = "A",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.label,
                            modifier = Modifier.clickable { onAdjustZoom(15) }.padding(horizontal = 16.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Main Website Controls
        item {
            IosInsetGroup {
                IosRow(
                    title = if (tab.isDesktopMode) "Request Mobile Website" else "Request Desktop Website",
                    leadingIcon = if (tab.isDesktopMode) SafariIcon.Mobile else SafariIcon.Desktop,
                    leadingIconTint = colors.label,
                    onClick = { onDismiss(); onToggleDesktop() }
                )
                IosDivider(startIndent = 48.dp)
                IosRow(
                    title = "Translate Website",
                    leadingIcon = SafariIcon.Translate,
                    leadingIconTint = colors.label,
                    showChevron = true,
                    onClick = { showTranslateLangs = !showTranslateLangs }
                )
                if (showTranslateLangs) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val langs = listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French", "de" to "German", "ja" to "Japanese")
                        items(langs) { (code, label) ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent.copy(alpha = 0.14f))
                                    .clickable { onTranslate(code) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(label, style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
                            }
                        }
                    }
                }
                if (hiddenItemsCount > 0) {
                    IosDivider(startIndent = 48.dp)
                    IosRow(
                        title = "Show Hidden Items ($hiddenItemsCount)",
                        leadingIcon = SafariIcon.Eye,
                        leadingIconTint = colors.accent,
                        onClick = { onDismiss(); onRestoreDistractions() }
                    )
                }
            }
        }

        item {
            IosInsetGroup {
                IosRow(
                    title = if (isBookmarked) "Bookmarked" else "Add Bookmark",
                    leadingIcon = if (isBookmarked) SafariIcon.StarFilled else SafariIcon.AddBookmark,
                    leadingIconTint = if (isBookmarked) colors.orange else colors.label,
                    onClick = onAddBookmark
                )
                IosDivider(startIndent = 48.dp)
                IosRow(
                    title = "Add to Reading List",
                    leadingIcon = SafariIcon.Glasses,
                    leadingIconTint = colors.label,
                    onClick = { onDismiss(); onAddReadingList() }
                )
                IosDivider(startIndent = 48.dp)
                IosRow(
                    title = "Print / Save as PDF",
                    leadingIcon = SafariIcon.Print,
                    leadingIconTint = colors.label,
                    onClick = onPrint
                )
            }
        }

        item {
            IosInsetGroup {
                IosRow(
                    title = "Connection Security",
                    leadingIcon = SafariIcon.Lock,
                    leadingIconTint = if (BrowserUtils.isSecureUrl(tab.url)) colors.green else colors.orange,
                    showChevron = true,
                    onClick = onSslInfo
                )
                IosDivider(startIndent = 48.dp)
                IosRow(
                    title = "Privacy Report",
                    leadingIcon = SafariIcon.LockShield,
                    leadingIconTint = colors.green,
                    showChevron = true,
                    onClick = onPrivacyReport
                )
                IosDivider(startIndent = 48.dp)
                IosRow(
                    title = "Safari Settings",
                    leadingIcon = SafariIcon.Gear,
                    leadingIconTint = colors.secondaryLabel,
                    showChevron = true,
                    onClick = onOpenSettings
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickMenuTile(
    icon: SafariIcon,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) colors.accent else colors.cardBackground)
            .iosBounceClick(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        SafariGlyph(icon, if (active) Color.White else colors.label, size = 20.dp)
        Text(
            text = label,
            style = SafariTypography.caption,
            color = if (active) Color.White else colors.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Authentic iOS Share Sheet
 */
@Composable
fun ShareSheetContent(
    tab: TabItem,
    favicon: Bitmap?,
    onCopyLink: () -> Unit,
    onAddReadingList: () -> Unit,
    onAddBookmark: () -> Unit,
    onFindOnPage: () -> Unit,
    onCreateQrCode: () -> Unit,
    onPrint: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onOpenExternal: () -> Unit,
    onSystemShare: () -> Unit,
    onToggleDesktop: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SiteMonogramAvatar(title = tab.title, url = tab.url, size = 48.dp, cornerRadius = 11.dp, favicon = favicon)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tab.title, style = SafariTypography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(BrowserUtils.formatDisplayDomain(tab.url), style = SafariTypography.footnote, color = colors.secondaryLabel)
                }
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(colors.pillBackground).clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    SafariGlyph(SafariIcon.Close, colors.secondaryLabel, size = 15.dp)
                }
            }
        }

        // Quick Share Icons Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val actions = listOf(
                    Triple(SafariIcon.Share, "Share", Color(0xFF007AFF)) to onSystemShare,
                    Triple(SafariIcon.Copy, "Copy", Color(0xFF5856D6)) to onCopyLink,
                    Triple(SafariIcon.QrCode, "QR Code", Color(0xFF1C1C1E)) to onCreateQrCode,
                    Triple(SafariIcon.HomeAdd, "Home", Color(0xFF34C759)) to onAddToHomeScreen,
                    Triple(SafariIcon.ExternalLink, "Browser", Color(0xFFFF9500)) to onOpenExternal
                )
                items(actions) { (meta, action) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(64.dp).iosBounceClick { action() }
                    ) {
                        Box(
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(meta.third),
                            contentAlignment = Alignment.Center
                        ) {
                            SafariGlyph(meta.first, Color.White, size = 24.dp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(meta.second, style = SafariTypography.caption, color = colors.label, maxLines = 1)
                    }
                }
            }
        }

        item {
            IosInsetGroup {
                IosRow("Copy Link", leadingIcon = SafariIcon.Copy, leadingIconTint = colors.label, onClick = { onDismiss(); onCopyLink() })
                IosDivider()
                IosRow("Add to Reading List", leadingIcon = SafariIcon.Glasses, leadingIconTint = colors.label, onClick = { onDismiss(); onAddReadingList() })
                IosDivider()
                IosRow("Add Bookmark", leadingIcon = SafariIcon.Book, leadingIconTint = colors.label, onClick = onAddBookmark)
                IosDivider()
                IosRow("Add to Home Screen", leadingIcon = SafariIcon.HomeAdd, leadingIconTint = colors.label, onClick = { onDismiss(); onAddToHomeScreen() })
                IosDivider()
                IosRow("Find on Page", leadingIcon = SafariIcon.Search, leadingIconTint = colors.label, onClick = onFindOnPage)
                IosDivider()
                IosRow("Print / Export PDF", leadingIcon = SafariIcon.Print, leadingIconTint = colors.label, onClick = onPrint)
                IosDivider()
                IosRow(
                    if (tab.isDesktopMode) "Request Mobile Website" else "Request Desktop Website",
                    leadingIcon = SafariIcon.Desktop,
                    leadingIconTint = colors.label,
                    onClick = { onDismiss(); onToggleDesktop() }
                )
            }
        }
    }
}

/**
 * Bookmarks, Reading List, and History unified sheet with animated iOS segmented pill.
 */
@Composable
fun BookmarksSheetContent(
    initialSegment: Int,
    bookmarks: List<BookmarkItem>,
    folders: List<BookmarkFolder>,
    readingList: List<ReadingListItem>,
    history: List<HistoryItem>,
    faviconsByHost: Map<String, Bitmap>,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onAddBookmarkHere: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onToggleReadingRead: (String) -> Unit,
    onDeleteReadingItem: (String) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onOpenClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var segment by remember(initialSegment) { mutableIntStateOf(initialSegment) }
    var search by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showNewFolder by remember { mutableStateOf(false) }

    val titles = listOf("Bookmarks", "Reading List", "History")

    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(
            title = titles[segment],
            onTrailingClick = onDismiss,
            leadingText = if (segment == 0) "+" else null,
            onLeadingClick = if (segment == 0) onAddBookmarkHere else null
        )

        IosSegmentedControl(
            items = titles,
            selectedIndex = segment,
            onSelected = { segment = it; search = "" },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // Search input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.pillBackground)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 15.dp)
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                textStyle = SafariTypography.subheadline.copy(color = colors.label),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (search.isEmpty()) Text("Search ${titles[segment]}", style = SafariTypography.subheadline, color = colors.tertiaryLabel)
                    inner()
                }
            )
        }

        val q = search.trim().lowercase()

        when (segment) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (showNewFolder) {
                        item {
                            IosInsetGroup {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = newFolderName,
                                        onValueChange = { newFolderName = it },
                                        singleLine = true,
                                        textStyle = SafariTypography.body.copy(color = colors.label),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.weight(1f),
                                        decorationBox = { inner ->
                                            if (newFolderName.isEmpty()) Text("Folder name", color = colors.tertiaryLabel)
                                            inner()
                                        }
                                    )
                                    Text(
                                        "Create",
                                        color = colors.accent,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable {
                                            if (newFolderName.isNotBlank()) {
                                                onCreateFolder(newFolderName)
                                                newFolderName = ""
                                                showNewFolder = false
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    folders.forEach { folder ->
                        val items = bookmarks.filter {
                            it.folderId == folder.id &&
                                (q.isEmpty() || it.title.lowercase().contains(q) || it.url.lowercase().contains(q))
                        }
                        if (items.isNotEmpty()) {
                            item {
                                IosInsetGroup(header = folder.name) {
                                    items.forEachIndexed { idx, bm ->
                                        val host = BrowserUtils.extractHost(bm.url)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onDismiss(); onOpenUrl(bm.url) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SiteMonogramAvatar(bm.title, bm.url, size = 32.dp, cornerRadius = 8.dp, favicon = faviconsByHost[host])
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(bm.title, style = SafariTypography.body, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(BrowserUtils.formatDisplayDomain(bm.url), style = SafariTypography.caption, color = colors.secondaryLabel)
                                            }
                                            SafariGlyph(
                                                SafariIcon.Trash,
                                                colors.secondaryLabel,
                                                size = 17.dp,
                                                modifier = Modifier.clickable { onDeleteBookmark(bm.id) }.padding(6.dp)
                                            )
                                        }
                                        if (idx < items.lastIndex) IosDivider(startIndent = 58.dp)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "New Folder",
                                color = colors.accent,
                                style = SafariTypography.headline,
                                modifier = Modifier.iosBounceClick { showNewFolder = !showNewFolder }.padding(8.dp)
                            )
                        }
                    }
                }
            }

            1 -> {
                val filtered = readingList.filter {
                    (!unreadOnly || !it.isRead) &&
                        (q.isEmpty() || it.title.lowercase().contains(q) || it.url.lowercase().contains(q))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text(
                                text = if (unreadOnly) "Show All" else "Show Unread",
                                color = colors.accent,
                                style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier.clickable { unreadOnly = !unreadOnly }
                            )
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                "No articles in your Reading List.",
                                style = SafariTypography.subheadline,
                                color = colors.secondaryLabel,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        item {
                            IosInsetGroup {
                                filtered.forEachIndexed { idx, rl ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onDismiss(); onOpenUrl(rl.url) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SiteMonogramAvatar(rl.title, rl.url, size = 40.dp, cornerRadius = 10.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (!rl.isRead) {
                                                    Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                                                    Spacer(Modifier.width(6.dp))
                                                }
                                                Text(rl.title, style = SafariTypography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text(rl.excerpt.ifBlank { BrowserUtils.formatDisplayDomain(rl.url) }, style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 2)
                                        }
                                        SafariGlyph(
                                            if (rl.isRead) SafariIcon.Check else SafariIcon.Eye,
                                            colors.accent,
                                            size = 18.dp,
                                            modifier = Modifier.clickable { onToggleReadingRead(rl.id) }.padding(6.dp)
                                        )
                                        SafariGlyph(
                                            SafariIcon.Trash,
                                            colors.secondaryLabel,
                                            size = 17.dp,
                                            modifier = Modifier.clickable { onDeleteReadingItem(rl.id) }.padding(6.dp)
                                        )
                                    }
                                    if (idx < filtered.lastIndex) IosDivider(startIndent = 66.dp)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val grouped = remember(history, q) {
                    history
                        .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
                        .groupBy { BrowserUtils.formatDayBucket(it.visitedAt) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (grouped.isEmpty()) {
                            item {
                                Text(
                                    "Your browsing history will appear here.",
                                    style = SafariTypography.subheadline,
                                    color = colors.secondaryLabel,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        grouped.forEach { (day, items) ->
                            item {
                                IosInsetGroup(header = day) {
                                    items.forEachIndexed { idx, h ->
                                        val host = BrowserUtils.extractHost(h.url)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onDismiss(); onOpenUrl(h.url) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SiteMonogramAvatar(h.title, h.url, size = 30.dp, cornerRadius = 7.dp, favicon = faviconsByHost[host])
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(h.title, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(BrowserUtils.formatDisplayDomain(h.url), style = SafariTypography.caption, color = colors.secondaryLabel)
                                            }
                                            SafariGlyph(
                                                SafariIcon.Close,
                                                colors.secondaryLabel,
                                                size = 14.dp,
                                                modifier = Modifier.clickable { onDeleteHistoryItem(h.id) }.padding(8.dp)
                                            )
                                        }
                                        if (idx < items.lastIndex) IosDivider(startIndent = 56.dp)
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.barBackdrop)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            "Clear",
                            style = SafariTypography.headline,
                            color = colors.destructive,
                            modifier = Modifier.iosBounceClick { onOpenClearHistory() }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Safari Privacy Report Sheet with bar charts
 */
@Composable
fun PrivacyReportSheetContent(
    records: List<PrivacyRecord>,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val topTrackers = remember(records) {
        records.groupingBy { it.trackerHost }.eachCount().entries.sortedByDescending { it.value }.take(8)
    }
    val topSites = remember(records) {
        records.groupingBy { it.pageHost }.eachCount().entries.sortedByDescending { it.value }.take(6)
    }
    val adsBlocked = remember(records) { records.count { it.category == "ad" } }
    val trackersBlocked = remember(records) { records.count { it.category == "tracker" } }
    val maxTrackerCount = topTrackers.firstOrNull()?.value?.coerceAtLeast(1) ?: 1

    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(title = "Privacy & Ad Blocker", onTrailingClick = onDismiss)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                IosInsetGroup {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x1F34C759)),
                            contentAlignment = Alignment.Center
                        ) {
                            SafariGlyph(SafariIcon.ShieldBan, colors.green, size = 30.dp)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = records.size.toString(),
                                style = SafariTypography.largeTitle.copy(fontSize = 36.sp),
                                color = colors.label
                            )
                            Text(
                                text = "Ads, pop-ups & trackers blocked in the last 7 days",
                                style = SafariTypography.footnote,
                                color = colors.secondaryLabel
                            )
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Ads Blocked", adsBlocked.toString(), Modifier.weight(1f))
                    StatCard("Trackers Blocked", trackersBlocked.toString(), Modifier.weight(1f))
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Websites Protected", topSites.size.toString(), Modifier.weight(1f))
                    StatCard("Unique Domains", topTrackers.size.toString(), Modifier.weight(1f))
                }
            }

            item {
                IosInsetGroup(header = "Most Contacted Trackers") {
                    if (topTrackers.isEmpty()) {
                        Text(
                            "Browse websites to see blocked cross-site trackers and analytics domains here.",
                            style = SafariTypography.footnote,
                            color = colors.secondaryLabel,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        topTrackers.forEachIndexed { idx, (host, count) ->
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(host, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.label, maxLines = 1, modifier = Modifier.weight(1f))
                                    Text("$count", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryLabel)
                                }
                                Spacer(Modifier.height(6.dp))
                                Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(colors.pillBackground)) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth((count.toFloat() / maxTrackerCount).coerceIn(0.06f, 1f))
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .background(colors.green)
                                    )
                                }
                            }
                            if (idx < topTrackers.lastIndex) IosDivider()
                        }
                    }
                }
            }

            if (topSites.isNotEmpty()) {
                item {
                    IosInsetGroup(header = "Websites") {
                        topSites.forEachIndexed { idx, (host, count) ->
                            IosRow(
                                title = host,
                                value = "$count blocked",
                                leadingIcon = SafariIcon.Globe,
                                leadingIconTint = colors.accent
                            )
                            if (idx < topSites.lastIndex) IosDivider(startIndent = 48.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = SafariTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardBackground)
            .padding(14.dp)
    ) {
        Text(value, style = SafariTypography.title1, color = colors.label)
        Spacer(Modifier.height(2.dp))
        Text(label, style = SafariTypography.caption, color = colors.secondaryLabel)
    }
}

/**
 * Downloads Manager Sheet
 */
@Composable
fun DownloadsSheetContent(
    downloads: List<DownloadItem>,
    onOpenDownload: (DownloadItem) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(
            title = "Downloads",
            onTrailingClick = onDismiss,
            leadingText = if (downloads.isNotEmpty()) "Clear" else null,
            onLeadingClick = if (downloads.isNotEmpty()) onClearAll else null
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (downloads.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SafariGlyph(SafariIcon.Download, colors.tertiaryLabel, size = 48.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("No Downloads", style = SafariTypography.title3, color = colors.label)
                        Text("Files you download in Safari will appear here.", style = SafariTypography.footnote, color = colors.secondaryLabel)
                    }
                }
            } else {
                item {
                    IosInsetGroup {
                        downloads.forEachIndexed { idx, dl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDownload(dl) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(colors.accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SafariGlyph(SafariIcon.Download, colors.accent, size = 20.dp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.fileName, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        BrowserUtils.describeDownload(dl),
                                        style = SafariTypography.caption,
                                        color = colors.secondaryLabel
                                    )
                                    if (dl.isActive && dl.sizeBytes > 0L) {
                                        val fraction = (dl.downloadedBytes.toFloat() / dl.sizeBytes).coerceIn(0f, 1f)
                                        Spacer(Modifier.height(6.dp))
                                        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.18f))) {
                                            Box(Modifier.fillMaxWidth(fraction).height(3.dp).background(colors.accent))
                                        }
                                    }
                                }
                                SafariGlyph(
                                    SafariIcon.Trash,
                                    colors.secondaryLabel,
                                    size = 17.dp,
                                    modifier = Modifier.clickable { onDeleteDownload(dl.id) }.padding(6.dp)
                                )
                            }
                            if (idx < downloads.lastIndex) IosDivider(startIndent = 64.dp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Customize Start Page Sheet (Wallpapers + Section Toggles)
 */
@Composable
fun CustomizeStartPageSheetContent(
    config: StartPageConfig,
    onUpdate: ((StartPageConfig) -> StartPageConfig) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val pickPhoto = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val id = uri?.let { com.ios.safari.ui.components.PhotoWallpaper.save(context, it) }
        if (id != null) onUpdate { it.copy(wallpaperId = id) }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(title = "Customize Start Page", onTrailingClick = onDismiss)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                IosInsetGroup {
                    IosRow("Favorites", trailing = { IosToggleSwitch(config.showFavorites, { v -> onUpdate { it.copy(showFavorites = v) } }) })
                    IosDivider()
                    IosRow("Frequently Visited", trailing = { IosToggleSwitch(config.showFrequentlyVisited, { v -> onUpdate { it.copy(showFrequentlyVisited = v) } }) })
                    IosDivider()
                    IosRow("Suggestions", trailing = { IosToggleSwitch(config.showSuggestions, { v -> onUpdate { it.copy(showSuggestions = v) } }) })
                    IosDivider()
                    IosRow("Privacy Report", trailing = { IosToggleSwitch(config.showPrivacyReport, { v -> onUpdate { it.copy(showPrivacyReport = v) } }) })
                    IosDivider()
                    IosRow("Reading List", trailing = { IosToggleSwitch(config.showReadingList, { v -> onUpdate { it.copy(showReadingList = v) } }) })
                    IosDivider()
                    IosRow("Recently Closed Tabs", trailing = { IosToggleSwitch(config.showRecentlyClosed, { v -> onUpdate { it.copy(showRecentlyClosed = v) } }) })
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BACKGROUND IMAGE", style = SafariTypography.caption, color = colors.secondaryLabel, modifier = Modifier.padding(start = 16.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            val selected = com.ios.safari.ui.components.PhotoWallpaper.isPhoto(config.wallpaperId)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.iosBounceClick {
                                    pickPhoto.launch(
                                        androidx.activity.result.PickVisualMediaRequest(
                                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 104.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.cardBackground)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) colors.accent else colors.glassBorder,
                                            shape = RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) com.ios.safari.ui.components.PhotoWallpaperBackground(config.wallpaperId)
                                    SafariGlyph(SafariIcon.Plus, if (selected) Color.White else colors.accent, size = 24.dp, strokeWidth = 2.2f)
                                }
                                Spacer(Modifier.height(5.dp))
                                Text("Your Photo", style = SafariTypography.caption, color = colors.label)
                            }
                        }
                        items(SafariWallpapers.all) { (id, label) ->
                            val selected = config.wallpaperId == id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.iosBounceClick { onUpdate { it.copy(wallpaperId = id) } }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 104.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) colors.accent else colors.glassBorder,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                ) {
                                    com.ios.safari.ui.components.SafariWallpaperBackground(wallpaperId = id, isPrivate = false)
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(colors.accent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SafariGlyph(SafariIcon.Check, Color.White, size = 12.dp, strokeWidth = 2.4f)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(label, style = SafariTypography.caption, color = colors.label)
                            }
                        }
                    }
                }
            }
            item {
                IosInsetGroup {
                    IosRow(title = "Reset to Defaults", titleColor = colors.destructive, onClick = onReset)
                }
            }
        }
    }
}

/**
 * Tab Groups Switcher & Manager Sheet
 */
@Composable
fun TabGroupsSheetContent(
    groups: List<TabGroup>,
    activeGroupId: String,
    isPrivateMode: Boolean,
    allTabs: List<TabItem>,
    onSelectPrivate: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var creating by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(title = "Tab Groups", onTrailingClick = onDismiss)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                IosInsetGroup {
                    val privateCount = allTabs.count { it.isPrivate }
                    IosRow(
                        title = "Private",
                        value = if (privateCount > 0) "$privateCount" else "",
                        leadingIcon = SafariIcon.PrivateMask,
                        leadingIconTint = if (isPrivateMode) colors.accent else colors.label,
                        trailing = if (isPrivateMode) {
                            { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                        } else null,
                        onClick = { onSelectPrivate(); onDismiss() }
                    )
                    groups.forEach { g ->
                        IosDivider(startIndent = 48.dp)
                        val count = allTabs.count { !it.isPrivate && it.groupId == g.id }
                        val selected = !isPrivateMode && activeGroupId == g.id
                        IosRow(
                            title = g.name,
                            value = "$count",
                            leadingIcon = SafariIcon.TabGroups,
                            leadingIconTint = if (selected) colors.accent else colors.label,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (selected) SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f)
                                    if (!g.isBuiltIn) {
                                        Spacer(Modifier.width(10.dp))
                                        SafariGlyph(
                                            SafariIcon.Trash,
                                            colors.destructive,
                                            size = 16.dp,
                                            modifier = Modifier.clickable { onDeleteGroup(g.id) }
                                        )
                                    }
                                }
                            },
                            onClick = { onSelectGroup(g.id) }
                        )
                    }
                }
            }

            item {
                if (creating) {
                    IosInsetGroup {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = draftName,
                                onValueChange = { draftName = it },
                                singleLine = true,
                                textStyle = SafariTypography.body.copy(color = colors.label),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    if (draftName.isEmpty()) Text("Group Name (e.g. Travel)", color = colors.tertiaryLabel)
                                    inner()
                                }
                            )
                            Text(
                                "Create",
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    onCreateGroup(draftName)
                                    draftName = ""
                                    creating = false
                                }
                            )
                        }
                    }
                } else {
                    IosInsetGroup {
                        IosRow(
                            title = "New Empty Tab Group",
                            leadingIcon = SafariIcon.Plus,
                            leadingIconTint = colors.accent,
                            titleColor = colors.accent,
                            onClick = { creating = true }
                        )
                    }
                }
            }
        }
    }
}

/**
 * SSL Security / Certificate Details Sheet
 */
@Composable
fun SslInfoSheetContent(details: SslDetails, onDismiss: () -> Unit) {
    val colors = SafariTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(title = "Connection Security", onTrailingClick = onDismiss)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                IosInsetGroup {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background((if (details.isSecure) colors.green else colors.orange).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            SafariGlyph(
                                if (details.isSecure) SafariIcon.Lock else SafariIcon.Warning,
                                if (details.isSecure) colors.green else colors.orange,
                                size = 26.dp
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(details.host, style = SafariTypography.title3, color = colors.label)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (details.isSecure) "Connection is Secure (HTTPS)" else "Connection is Not Secure (HTTP)",
                            style = SafariTypography.footnote,
                            color = if (details.isSecure) colors.green else colors.orange
                        )
                    }
                }
            }
            item {
                IosInsetGroup(header = "Privacy") {
                    IosRow("Trackers Blocked on Page", value = details.trackersBlockedOnPage.toString())
                }
            }
            if (details.issuedBy.isNotBlank() || details.validUntil.isNotBlank()) {
                item {
                    IosInsetGroup(header = "Certificate Details") {
                        if (details.issuedTo.isNotBlank()) { IosRow("Issued To", value = details.issuedTo); IosDivider() }
                        if (details.issuedBy.isNotBlank()) { IosRow("Issuer", value = details.issuedBy); IosDivider() }
                        if (details.validFrom.isNotBlank()) { IosRow("Valid From", value = details.validFrom); IosDivider() }
                        if (details.validUntil.isNotBlank()) { IosRow("Expires", value = details.validUntil) }
                    }
                }
            }
        }
    }
}

/**
 * QR Code Sharing Sheet
 */
@Composable
fun QrCodeSheetContent(url: String, title: String, onCopyLink: () -> Unit, onDismiss: () -> Unit) {
    val colors = SafariTheme.colors
    val qrBitmap = remember(url) { BrowserUtils.generateQrCodeBitmap(url, 560) }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SheetHeader(title = "Share QR Code", onTrailingClick = onDismiss)
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .size(240.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            if (qrBitmap != null) {
                Image(qrBitmap.asImageBitmap(), contentDescription = "QR Code", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = SafariTypography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(BrowserUtils.formatDisplayDomain(url), style = SafariTypography.footnote, color = colors.secondaryLabel)
        Spacer(Modifier.height(20.dp))
        IosInsetGroup {
            IosRow("Copy Link", leadingIcon = SafariIcon.Copy, leadingIconTint = colors.accent, onClick = { onCopyLink(); onDismiss() })
        }
    }
}

/**
 * Reader Options Sheet (Font, Size, Theme)
 */
@Composable
fun ReaderOptionsSheetContent(
    settings: SafariSettings,
    onUpdateSettings: ((SafariSettings) -> SafariSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SheetHeader(title = "Reader Options", onTrailingClick = onDismiss)
        // Themes
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple("white", Color.White, Color.Black),
                Triple("sepia", Color(0xFFF6EFE2), Color(0xFF3E3224)),
                Triple("gray", Color(0xFF5A5A5E), Color.White),
                Triple("dark", Color(0xFF141416), Color.White)
            ).forEach { (id, bg, fg) ->
                val selected = settings.readerTheme == id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(if (selected) 2.5.dp else 1.dp, if (selected) colors.accent else colors.glassBorder, RoundedCornerShape(12.dp))
                        .iosBounceClick { onUpdateSettings { it.copy(readerTheme = id) } },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Aa", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = fg)
                }
            }
        }
        // Font Size
        IosInsetGroup {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Text Size", style = SafariTypography.body, color = colors.label)
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(colors.pillBackground),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("a", fontSize = 15.sp, color = colors.label, modifier = Modifier.clickable { onUpdateSettings { it.copy(readerFontSizeSp = (it.readerFontSizeSp - 2).coerceAtLeast(13)) } }.padding(horizontal = 20.dp, vertical = 8.dp))
                    Box(Modifier.width(0.6.dp).height(20.dp).background(colors.separator))
                    Text("${settings.readerFontSizeSp}pt", style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.label, modifier = Modifier.padding(horizontal = 10.dp))
                    Box(Modifier.width(0.6.dp).height(20.dp).background(colors.separator))
                    Text("A", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.label, modifier = Modifier.clickable { onUpdateSettings { it.copy(readerFontSizeSp = (it.readerFontSizeSp + 2).coerceAtMost(30)) } }.padding(horizontal = 20.dp, vertical = 6.dp))
                }
            }
        }
        // Fonts
        IosInsetGroup(header = "Font") {
            listOf("serif" to "New York (Serif)", "sans" to "San Francisco (Sans)", "charter" to "Charter", "mono" to "SF Mono").forEachIndexed { idx, (id, name) ->
                IosRow(
                    title = name,
                    trailing = if (settings.readerFont == id) {
                        { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                    } else null,
                    onClick = { onUpdateSettings { it.copy(readerFont = id) } }
                )
                if (idx < 3) IosDivider()
            }
        }
    }
}

/**
 * Clear History & Website Data Action Sheet
 */
@Composable
fun ClearHistorySheetContent(
    onClear: (cutoffMillis: Long, clearData: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val now = System.currentTimeMillis()
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SheetHeader(title = "Clear History", onTrailingClick = onDismiss)
        Text(
            "Clearing removes history, cookies, and other browsing data from Safari.",
            style = SafariTypography.footnote,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        IosInsetGroup {
            IosRow("The Last Hour", titleColor = colors.destructive, onClick = { onClear(now - 3600_000L, false); onDismiss() })
            IosDivider()
            IosRow("Today", titleColor = colors.destructive, onClick = { onClear(now - 24 * 3600_000L, false); onDismiss() })
            IosDivider()
            IosRow("Today and Yesterday", titleColor = colors.destructive, onClick = { onClear(now - 48 * 3600_000L, false); onDismiss() })
            IosDivider()
            IosRow("All Time & Website Data", titleColor = colors.destructive, onClick = { onClear(0L, true); onDismiss() })
        }
    }
}

/**
 * Back/Forward History Stack Sheet
 */
@Composable
fun HistoryStackSheetContent(
    isForward: Boolean,
    items: List<Pair<String, String>>,
    onJumpSteps: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(title = if (isForward) "Forward" else "History", onTrailingClick = onDismiss)
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            item {
                IosInsetGroup {
                    items.forEachIndexed { idx, (title, url) ->
                        IosRow(
                            title = title,
                            subtitle = BrowserUtils.formatDisplayDomain(url),
                            leadingIcon = SafariIcon.Globe,
                            leadingIconTint = colors.accent,
                            onClick = {
                                val steps = if (isForward) idx + 1 else -(idx + 1)
                                onJumpSteps(steps)
                                onDismiss()
                            }
                        )
                        if (idx < items.lastIndex) IosDivider(startIndent = 48.dp)
                    }
                }
            }
        }
    }
}

/**
 * Add or Edit Bookmark / Favorite Sheet
 */
@Composable
fun BookmarkEditorSheetContent(
    initialTitle: String,
    initialUrl: String,
    folders: List<BookmarkFolder>,
    initialFolderId: String,
    isFavoriteInitially: Boolean,
    isEditing: Boolean,
    onSave: (title: String, url: String, folderId: String, isFav: Boolean) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var selectedFolder by remember(initialFolderId) { mutableStateOf(initialFolderId) }
    var isFav by remember(isFavoriteInitially) { mutableStateOf(isFavoriteInitially) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SheetHeader(
            title = if (isEditing) "Edit Bookmark" else "Add Bookmark",
            trailingText = "Save",
            onTrailingClick = {
                if (url.isNotBlank()) onSave(title.ifBlank { BrowserUtils.formatDisplayDomain(url) }, url, selectedFolder, isFav)
                onDismiss()
            },
            leadingText = "Cancel",
            onLeadingClick = onDismiss
        )
        IosInsetGroup {
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                textStyle = SafariTypography.body.copy(color = colors.label),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                decorationBox = { inner -> if (title.isEmpty()) Text("Title", color = colors.tertiaryLabel); inner() }
            )
            IosDivider()
            BasicTextField(
                value = url,
                onValueChange = { url = it },
                singleLine = true,
                textStyle = SafariTypography.subheadline.copy(color = colors.secondaryLabel),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                decorationBox = { inner -> if (url.isEmpty()) Text("https://example.com", color = colors.tertiaryLabel); inner() }
            )
        }
        IosInsetGroup {
            IosRow("Show in Start Page Favorites", trailing = { IosToggleSwitch(isFav, { isFav = it }) })
        }
        IosInsetGroup(header = "Location") {
            folders.forEachIndexed { idx, f ->
                IosRow(
                    title = f.name,
                    trailing = if (selectedFolder == f.id) {
                        { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                    } else null,
                    onClick = { selectedFolder = f.id; if (f.id == BookmarkItem.FAVORITES_FOLDER_ID) isFav = true }
                )
                if (idx < folders.lastIndex) IosDivider()
            }
        }
        if (isEditing && onDelete != null) {
            IosInsetGroup {
                IosRow("Delete Bookmark", titleColor = colors.destructive, onClick = { onDelete(); onDismiss() })
            }
        }
    }
}
