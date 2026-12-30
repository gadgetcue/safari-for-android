package com.ios.safari.ui.sheets

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
internal fun SheetHeader(
    title: String,
    trailingText: String = "Done",
    onTrailingClick: () -> Unit,
    leadingText: String? = null,
    onLeadingClick: (() -> Unit)? = null,
    // None where the sheet already insets everything in it
    inset: Dp = 16.dp
) {
    val colors = SafariTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (leadingText != null && onLeadingClick != null) {
            val at = Modifier.align(Alignment.CenterStart)
            if (leadingText == "+") SheetIconButton(SafariIcon.Plus, "Add", at, onClick = onLeadingClick)
            else SheetTextButton(leadingText, at, onClick = onLeadingClick)
        }
        Text(title, style = SafariTypography.headline, color = colors.label)
        val at = Modifier.align(Alignment.CenterEnd)
        if (trailingText == "Done") SheetIconButton(SafariIcon.Check, "Done", at, prominent = true, onClick = onTrailingClick)
        else SheetTextButton(trailingText, at, prominent = true, onClick = onTrailingClick)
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
                        .iosBounceClick { onDismiss() }
                        .clip(CircleShape)
                        .background(colors.pillBackground),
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
    onDeleteFolder: (String) -> Unit,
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
                                    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                                    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
                                    BasicTextField(
                                        value = newFolderName,
                                        onValueChange = { newFolderName = it },
                                        singleLine = true,
                                        textStyle = SafariTypography.body.copy(color = colors.label),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.weight(1f).focusRequester(focus),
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
                        // A folder just made has nothing in it yet and still has to show
                        if (items.isNotEmpty() || (q.isEmpty() && !folder.isSystem)) {
                            item {
                                IosInsetGroup(header = com.ios.safari.ui.components.folderTitle(folder)) {
                                    if (items.isEmpty()) {
                                        Text(
                                            "No bookmarks yet",
                                            style = SafariTypography.footnote,
                                            color = colors.secondaryLabel,
                                            modifier = Modifier.fillMaxWidth().padding(14.dp)
                                        )
                                    }
                                    items.forEachIndexed { idx, bm ->
                                        val host = BrowserUtils.extractHost(bm.url)
                                        com.ios.safari.ui.components.HeldBookmark(bm, { onDismiss(); onOpenUrl(bm.url) }) { held ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(held)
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
                                        }
                                        if (idx < items.lastIndex) IosDivider(startIndent = 58.dp)
                                    }
                                    if (!folder.isSystem && q.isEmpty()) {
                                        IosDivider()
                                        com.ios.safari.ui.components.EditFolderRow(folder)
                                        IosDivider()
                                        // All of its bookmarks, not only those a search shows
                                        com.ios.safari.ui.components.DeleteFolderRow(items.size) { onDeleteFolder(folder.id) }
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
                                        SiteMonogramAvatar(rl.title, rl.url, size = 40.dp, cornerRadius = 10.dp, favicon = faviconsByHost[BrowserUtils.extractHost(rl.url)])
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
                    StatCard("Websites Protected", records.distinctBy { it.pageHost }.size.toString(), Modifier.weight(1f))
                    StatCard("Unique Domains", records.distinctBy { it.trackerHost }.size.toString(), Modifier.weight(1f))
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
    onDismiss: () -> Unit,
    profiles: List<com.ios.safari.data.Profile> = emptyList(),
    activeProfileId: String = "",
    onSelectProfile: (String) -> Unit = {}
) {
    val colors = SafariTheme.colors
    var creating by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<TabGroup?>(null) }

    Box(Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(title = "Tab Groups", onTrailingClick = onDismiss)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (profiles.isNotEmpty()) item {
                IosInsetGroup(header = "Profile") {
                    profiles.forEachIndexed { i, profile ->
                        if (i > 0) IosDivider(startIndent = 48.dp)
                        IosRow(
                            title = profile.name,
                            leadingIcon = SafariIcon.Person,
                            leadingIconTint = profileColor(profile.color),
                            trailing = if (profile.id == activeProfileId) {
                                { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                            } else null,
                            onClick = { onSelectProfile(profile.id); onDismiss() }
                        )
                    }
                }
            }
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
                                            modifier = Modifier.clickable { deleting = g }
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
    deleting?.let { group ->
        com.ios.safari.ui.components.IosAlertDialog(
            title = "Delete “${group.name}”?",
            message = "Its tabs are closed too.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = { onDeleteGroup(group.id); deleting = null },
            onDismiss = { deleting = null }
        )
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
                            if (details.isSecure) "Connection is Secure (HTTPS)" else "Connection is Not Secure",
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
        modifier = Modifier.fillMaxSize(),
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
        IosInsetGroup(modifier = Modifier.padding(horizontal = 24.dp)) {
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
        SheetHeader(title = "Reader Options", onTrailingClick = onDismiss, inset = 0.dp)
        // Themes
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple("white", Color.White, Color.Black),
                Triple("sepia", Color(0xFFF6EFE2), Color(0xFF3E3224)),
                Triple("gray", Color(0xFFE5E5EA), Color(0xFF1C1C1E)),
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
        SheetHeader(title = "Clear History", onTrailingClick = onDismiss, inset = 0.dp)
        Text(
            "Clearing removes history from Safari. Cookies and website data are removed only with All Time.",
            style = SafariTypography.footnote,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        IosInsetGroup {
            IosRow("The Last Hour", titleColor = colors.destructive, onClick = { onClear(now - 3600_000L, false); onDismiss() })
            IosDivider()
            IosRow("Today", titleColor = colors.destructive, onClick = { onClear(BrowserUtils.startOfDay(now), false); onDismiss() })
            IosDivider()
            IosRow("Today and Yesterday", titleColor = colors.destructive, onClick = { onClear(BrowserUtils.startOfDay(BrowserUtils.startOfDay(now) - 1), false); onDismiss() })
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
 * Safari's "Add Bookmark": the page, then where to keep it. The location list unfolds in place, with
 * the tab groups' own favorites and a New Folder page.
 */
@Composable
fun BookmarkEditorSheetContent(
    initialTitle: String,
    initialUrl: String,
    favicon: Bitmap?,
    folders: List<BookmarkFolder>,
    groups: List<TabGroup>,
    initialFolderId: String,
    isEditing: Boolean,
    onNewFolder: (String) -> String,
    onSave: (title: String, url: String, folderId: String, isFav: Boolean) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var selected by remember(initialFolderId) { mutableStateOf(initialFolderId) }
    var unfolded by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<String?>(null) }

    val favorites = BookmarkItem.FAVORITES_FOLDER_ID
    fun nameOf(id: String): String = when {
        id == favorites -> "Favorites"
        id == BookmarkItem.ROOT_FOLDER_ID -> "Bookmarks"
        id.startsWith(BookmarkItem.GROUP_PREFIX) ->
            groups.firstOrNull { BookmarkItem.GROUP_PREFIX + it.id == id }?.name ?: "Tab Group"
        else -> folders.firstOrNull { it.id == id }?.let { com.ios.safari.ui.components.folderTitle(it) } ?: "Bookmarks"
    }
    fun iconOf(id: String) = when {
        id == favorites -> SafariIcon.Star
        id.startsWith(BookmarkItem.GROUP_PREFIX) -> SafariIcon.TabGroups
        else -> SafariIcon.Folder
    }

    @Composable
    fun place(id: String, indent: Boolean = false) {
        IosRow(
            title = nameOf(id),
            modifier = if (indent) Modifier.padding(start = 14.dp) else Modifier,
            leadingIcon = iconOf(id),
            leadingIconTint = colors.accent,
            trailing = if (unfolded && selected == id) {
                { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
            } else null,
            onClick = {
                if (unfolded) selected = id
                unfolded = !unfolded
            }
        )
    }

    val folderName = naming
    if (folderName != null) {
        BackHandler { naming = null }
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            EditorHeader("New Folder", folderName.isNotBlank(), onClose = { naming = null }) {
                selected = onNewFolder(folderName.trim())
                naming = null
                unfolded = false
            }
            IosInsetGroup {
                EditorField(folderName, "Title", focused = true) { naming = it }
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        EditorHeader(if (isEditing) "Edit Bookmark" else "Add Bookmark", url.isNotBlank(), onClose = onDismiss) {
            onSave(title.ifBlank { BrowserUtils.formatDisplayDomain(url) }, url, selected, selected == favorites)
            onDismiss()
        }
        IosInsetGroup {
            Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                SiteMonogramAvatar(title = title, url = url, size = 48.dp, cornerRadius = 11.dp, favicon = favicon)
                Column {
                    EditorField(title, "Title") { title = it }
                    IosDivider()
                    EditorField(url, "Address") { url = it }
                }
            }
        }
        IosInsetGroup(header = "Location") {
            Column(Modifier.animateContentSize()) {
                if (!unfolded) {
                    place(selected)
                } else {
                    place(favorites)
                    if (groups.isNotEmpty()) {
                        IosDivider()
                        IosRow("Tab Group Favorites", leadingIcon = SafariIcon.TabGroups, leadingIconTint = colors.tertiaryLabel, titleColor = colors.tertiaryLabel)
                        groups.forEach {
                            IosDivider()
                            place(BookmarkItem.GROUP_PREFIX + it.id, indent = true)
                        }
                    }
                    IosDivider()
                    place(BookmarkItem.ROOT_FOLDER_ID)
                    folders.filter { !it.isSystem && !it.id.startsWith(BookmarkItem.GROUP_PREFIX) }.forEach {
                        IosDivider()
                        place(it.id)
                    }
                    IosDivider()
                    IosRow("New Folder", leadingIcon = SafariIcon.Plus, leadingIconTint = colors.accent, titleColor = colors.accent, showChevron = true, onClick = { naming = "" })
                }
            }
        }
        if (isEditing && onDelete != null) {
            IosInsetGroup {
                IosRow("Delete Bookmark", titleColor = colors.destructive, onClick = { onDelete(); onDismiss() })
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EditorHeader(title: String, canSave: Boolean, onClose: () -> Unit, onSave: () -> Unit) {
    val colors = SafariTheme.colors
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.align(Alignment.CenterStart).size(38.dp).clip(CircleShape).background(colors.pillBackground).clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) { SafariGlyph(SafariIcon.Close, colors.label, size = 16.dp, strokeWidth = 2f) }
        Text(title, style = SafariTypography.headline, color = colors.label)
        Text(
            "Save",
            style = SafariTypography.body.copy(fontWeight = FontWeight.SemiBold),
            color = if (canSave) Color.White else colors.tertiaryLabel,
            modifier = Modifier.align(Alignment.CenterEnd).clip(CircleShape)
                .background(if (canSave) colors.accent else colors.pillBackground)
                .clickable(enabled = canSave, onClick = onSave)
                .padding(horizontal = 18.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun EditorField(value: String, hint: String, focused: Boolean = false, onChange: (String) -> Unit) {
    val colors = SafariTheme.colors
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (focused) androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = SafariTypography.body.copy(color = colors.label),
        cursorBrush = SolidColor(colors.accent),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).padding(horizontal = 14.dp, vertical = 13.dp),
        decorationBox = { inner -> if (value.isEmpty()) Text(hint, color = colors.tertiaryLabel); inner() }
    )
}
