package com.ios.safari.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.ios.safari.data.Profiles
import com.ios.safari.data.SafariExchange
import com.ios.safari.engine.DownloadFolder
import com.ios.safari.engine.SafariController
import com.ios.safari.engine.SafariSheet
import com.ios.safari.engine.Vpn
import com.ios.safari.engine.VpnStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.ios.safari.ui.components.LocalPageTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.ios.safari.BuildConfig
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SearchEngine
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosGlassSlider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosSegmentedControl
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariCompassLogo
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.DisplaySize
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

@Composable
fun SafariSettingsSheetContent(
    settings: SafariSettings,
    allowlistedDomains: List<String> = emptyList(),
    customBlockedDomains: List<String> = emptyList(),
    onUpdateSettings: ((SafariSettings) -> SafariSettings) -> Unit,
    onRemoveAllowlistedDomain: (String) -> Unit = {},
    onAddCustomBlockedDomain: (String) -> Unit = {},
    onRemoveCustomBlockedDomain: (String) -> Unit = {},
    onOpenCustomizeStart: () -> Unit,
    onOpenPasswords: () -> Unit = {},
    onOpenLink: (String) -> Unit = {},
    onOpenClearHistory: () -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onOpenExtensions: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    controller: SafariController,
    backupGroup: @Composable () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var homepageDraft by remember(settings.homepageUrl) { mutableStateOf(settings.homepageUrl) }
    var customBlockDraft by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    fun setHomepage() {
        if (homepageDraft.isBlank()) return
        onUpdateSettings { it.copy(homepageUrl = homepageDraft.trim()) }
        focus.clearFocus()
        android.widget.Toast.makeText(context, "Homepage set", android.widget.Toast.LENGTH_SHORT).show()
    }

    // The page inside Settings being shown; blank is the list itself, and "/" leads deeper
    var page by remember { mutableStateOf(SettingsPlace.page) }
    var query by rememberSaveable { mutableStateOf("") }
    // The group a search result points at, to be scrolled to
    var jumpTo by remember { mutableStateOf("") }
    fun back() { focus.clearFocus(); page = page.substringBeforeLast('/', "") }
    BackHandler(enabled = page.isNotEmpty()) { back() }
    BackHandler(enabled = page.isEmpty() && query.isNotEmpty()) { focus.clearFocus(); query = "" }
    val list = rememberLazyListState(SettingsPlace.index, SettingsPlace.offset)
    val pageList = rememberLazyListState()
    LaunchedEffect(page) { pageList.scrollToItem(0) }
    // On its side Settings has two panes, as on iPad: the sections, and the one that is chosen
    val wide = com.ios.safari.ui.theme.screenConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
    var section by remember { mutableStateOf(SettingsPlace.section) }
    val open = controller.activeSheet == SafariSheet.SETTINGS
    LaunchedEffect(open) {
        if (open) androidx.compose.runtime.snapshotFlow { page to section }
            .collect { (at, chosen) -> SettingsPlace.page = at; SettingsPlace.section = chosen }
    }
    LaunchedEffect(list, open) {
        if (open) androidx.compose.runtime.snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> SettingsPlace.index = index; SettingsPlace.offset = offset }
    }
    LaunchedEffect(section) { if (wide) list.scrollToItem(0) }
    LaunchedEffect(jumpTo, query) {
        if (jumpTo.isEmpty() || query.isNotEmpty()) return@LaunchedEffect
        // The header card is first, then the groups in this order
        val at = listOf("default", "search", "general", "tabs", "profiles", "privacy", "history", "websites", "reading", "advanced").indexOf(jumpTo)
        if (!wide && at >= 0) list.animateScrollToItem(at + 1)
        jumpTo = ""
    }
    val downloadOptions: @Composable () -> Unit = {
        IosInsetGroup(footer = "Combining only speeds up sites that allow split downloads. It uses mobile data.") {
            IosRow(title = "Download Manager", showChevron = true, onClick = onOpenDownloads)
            IosDivider()
            IosRow(
                title = "Download Button",
                subtitle = "Shows on websites with a video",
                trailing = { IosToggleSwitch(settings.showDownloadButton, { v -> onUpdateSettings { it.copy(showDownloadButton = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Wi-Fi Only",
                subtitle = "Waits for Wi-Fi before downloading",
                trailing = { IosToggleSwitch(settings.downloadWifiOnly, { v -> onUpdateSettings { it.copy(downloadWifiOnly = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Combine Wi-Fi and Mobile",
                subtitle = "Uses both at once",
                trailing = { IosToggleSwitch(settings.downloadCombine, { v -> onUpdateSettings { it.copy(downloadCombine = v) } }) }
            )
        }
    }

    val layoutGroup: @Composable () -> Unit = {
        IosInsetGroup(footer = "iPad and Vertical are this app's own tab layouts.") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
                listOf("ipad" to "iPad", "vertical" to "Vertical").forEach { (mode, label) ->
                    TabLayoutOption(
                        label = label,
                        mode = mode,
                        selected = settings.tabBarPosition == mode,
                        onClick = { onUpdateSettings { it.withTabBar(mode) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            IosDivider()
            IosRow(
                title = "Sidebar in Landscape",
                trailing = { IosToggleSwitch(settings.landscapeSidebarEnabled, { v -> onUpdateSettings { it.copy(landscapeSidebarEnabled = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Hide Tab Bar While Scrolling",
                trailing = { IosToggleSwitch(settings.compactOnScroll, { v -> onUpdateSettings { it.copy(compactOnScroll = v) } }) }
            )
        }
    }
    val startPageGroup: @Composable () -> Unit = {
        IosInsetGroup {
            IosRow(
                title = "Show Favorites Bar",
                trailing = { IosToggleSwitch(settings.showFavoritesBar, { v -> onUpdateSettings { it.copy(showFavoritesBar = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Favorites Bar Appearance",
                subtitle = BAR_STYLES.firstOrNull { it.first == settings.favoritesBarStyle }?.second,
                showChevron = true,
                onClick = { page = "barstyle" }
            )
            IosDivider()
            IosRow(
                title = "Favorites Bar Position",
                subtitle = if (settings.favoritesBarPosition == "bottom") "Bottom" else "Top",
                showChevron = true,
                onClick = { page = "barplace" }
            )
            IosDivider()
            IosRow(
                title = "Show Links on Hover",
                subtitle = "With a mouse or trackpad",
                trailing = { IosToggleSwitch(settings.showLinksOnHover, { v -> onUpdateSettings { it.copy(showLinksOnHover = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "New Tab Opens With",
                value = if (settings.newTabOpens == "homepage") "Homepage" else "Start Page",
                onClick = {
                    onUpdateSettings {
                        it.copy(newTabOpens = if (it.newTabOpens == "start") "homepage" else "start")
                    }
                }
            )
            IosDivider()
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Homepage URL", style = SafariTypography.caption, color = colors.secondaryLabel)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = homepageDraft,
                        onValueChange = { homepageDraft = it },
                        singleLine = true,
                        textStyle = SafariTypography.subheadline.copy(color = colors.label),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.weight(1f),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { setHomepage() })
                    )
                    Text(
                        "Set",
                        style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                        modifier = Modifier.clickable { setHomepage() }
                    )
                }
            }
            IosDivider()
            IosRow(
                title = "Customize Start Page",
                showChevron = true,
                onClick = onOpenCustomizeStart
            )
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                IosDivider()
                IosRow(
                    title = "Start PiP Automatically",
                    subtitle = "Video floats when you leave",
                    trailing = { IosToggleSwitch(settings.autoPictureInPicture, { v -> onUpdateSettings { it.copy(autoPictureInPicture = v) } }) }
                )
            }
        }
    }

    val appearanceGroup: @Composable () -> Unit = {
        IosInsetGroup(
            header = "Appearance & Liquid Glass",
            footer = "Left is clearer, right is more tinted."
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Appearance", style = SafariTypography.body, color = colors.label)
                Spacer(Modifier.height(8.dp))
                val modes = listOf("auto", "light", "dark")
                IosSegmentedControl(
                    items = listOf("Automatic", "Light", "Dark"),
                    selectedIndex = modes.indexOf(settings.appearanceMode).coerceAtLeast(0),
                    onSelected = { idx -> onUpdateSettings { it.copy(appearanceMode = modes[idx]) } }
                )
            }
            IosDivider()
            DisplaySizeRow(settings.displaySize) { size -> onUpdateSettings { it.copy(displaySize = size) } }
            IosDivider()
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Liquid Glass", style = SafariTypography.body, color = colors.label)
                    Text(
                        text = when {
                            settings.liquidGlassTint < 0.25f -> "Clear"
                            settings.liquidGlassTint > 0.72f -> "Tinted"
                            else -> "Balanced"
                        },
                        style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear", style = SafariTypography.caption, color = colors.secondaryLabel)
                    IosGlassSlider(
                        value = settings.liquidGlassTint,
                        onValueChange = { v -> onUpdateSettings { it.copy(liquidGlassTint = v) } },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Text("Tinted", style = SafariTypography.caption, color = colors.secondaryLabel)
                }
            }
            IosDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Glass Style", style = SafariTypography.body, color = colors.label)
                Spacer(Modifier.height(8.dp))
                // Glasmio needs Android 12
                val styles = if (android.os.Build.VERSION.SDK_INT >= 31) {
                    listOf("liquid", "frosted", "glasmio")
                } else listOf("liquid", "frosted")
                IosSegmentedControl(
                    items = styles.map { it.replaceFirstChar(Char::uppercase) },
                    selectedIndex = styles.indexOf(settings.glassStyle).coerceAtLeast(0),
                    onSelected = { i -> onUpdateSettings { it.copy(glassStyle = styles[i]) } }
                )
            }
            IosDivider()
            IosRow(
                title = "Blur Inside Pop-ups",
                subtitle = "Menus, alerts. Android 12+",
                trailing = { IosToggleSwitch(settings.frostedPopups, { v -> onUpdateSettings { it.copy(frostedPopups = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Real-Time Glass Blur",
                subtitle = "Bars, buttons. Android 12+",
                trailing = { IosToggleSwitch(settings.glassBlurEnabled, { v -> onUpdateSettings { it.copy(glassBlurEnabled = v) } }) }
            )
        }
    }

    val iconGroup: @Composable () -> Unit = {
        IosInsetGroup(header = "App Icon", footer = "The new icon appears when you leave Safari.") {
            AppIconPicker()
        }
    }

    val widgetsGroup: @Composable () -> Unit = {
        WidgetSettingsGroup()
    }

    val vpnGroup: @Composable () -> Unit = {
        VpnSettingsGroup(onOpenLink)
    }

    val blockersGroup: @Composable () -> Unit = {
        Column {
        IosInsetGroup(
            header = "Content Blockers",
            footer = "Blocks ads, trackers and crypto-miners."
        ) {
            IosRow(
                title = "Block Ads & Pop-ups",
                trailing = { IosToggleSwitch(settings.contentBlockerEnabled, { v -> onUpdateSettings { it.copy(contentBlockerEnabled = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Cosmetic Ad Hiding",
                subtitle = "Collapse empty ad slots",
                trailing = { IosToggleSwitch(settings.cosmeticAdBlockEnabled, { v -> onUpdateSettings { it.copy(cosmeticAdBlockEnabled = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Block Cookie Banners",
                subtitle = "Hide consent pop-ups",
                trailing = { IosToggleSwitch(settings.blockCookieBanners, { v -> onUpdateSettings { it.copy(blockCookieBanners = v) } }) }
            )
            IosDivider()
            // Custom Blocked Domain input
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Add Custom Blocked Domain", style = SafariTypography.caption, color = colors.secondaryLabel)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = customBlockDraft,
                        onValueChange = { customBlockDraft = it },
                        singleLine = true,
                        textStyle = SafariTypography.subheadline.copy(color = colors.label),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (customBlockDraft.isEmpty()) Text("ads.example.com", color = colors.tertiaryLabel, style = SafariTypography.subheadline)
                            inner()
                        }
                    )
                    Text(
                        "Block",
                        style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                        modifier = Modifier.clickable {
                            if (customBlockDraft.isNotBlank()) {
                                onAddCustomBlockedDomain(customBlockDraft)
                                // What was mistyped stays, to be corrected
                                val typed = customBlockDraft.trim()
                                if ('.' in typed && typed.none { it.isWhitespace() }) customBlockDraft = ""
                            }
                        }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (customBlockedDomains.isNotEmpty()) {
                customBlockedDomains.forEach { d ->
                    IosDivider(startIndent = 24.dp)
                    IosRow(
                        title = d,
                        subtitle = "Custom blocked domain",
                        trailing = {
                            SafariGlyph(SafariIcon.Trash, colors.destructive, size = 16.dp, modifier = Modifier.clickable { onRemoveCustomBlockedDomain(d) })
                        }
                    )
                }
            }
            if (allowlistedDomains.isNotEmpty()) {
                IosDivider()
                Text(
                    "PAUSED WEBSITES",
                    style = SafariTypography.caption,
                    color = colors.secondaryLabel,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp)
                )
                allowlistedDomains.forEach { d ->
                    IosRow(
                        title = d,
                        subtitle = "Blocker paused",
                        trailing = {
                            Text("Resume", style = SafariTypography.caption.copy(fontWeight = FontWeight.Bold), color = colors.green, modifier = Modifier.clickable { onRemoveAllowlistedDomain(d) })
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        IosInsetGroup(header = "Privacy") {
            IosRow(
                title = "Upgrade HTTP to HTTPS",
                subtitle = "Addresses you type",
                trailing = { IosToggleSwitch(settings.httpsUpgrade, { v -> onUpdateSettings { it.copy(httpsUpgrade = v) } }) }
            )
            IosDivider()
            IosRow(
                title = "Fix Sign-In and Captchas",
                subtitle = "Allow cross-site cookies",
                trailing = { IosToggleSwitch(settings.fixSignIn, { v -> onUpdateSettings { it.copy(fixSignIn = v) } }) }
            )
            IosDivider()
            IosRow(title = "Privacy & Ad Blocker Report", showChevron = true, onClick = onOpenPrivacyReport)
        }
        }
    }

    val aboutGroup: @Composable () -> Unit = {
        IosInsetGroup(
            header = "About",
            footer = "Unofficial. Not affiliated with Apple."
        ) {
            IosRow(title = "Made by GadgetCue", subtitle = "Version ${BuildConfig.VERSION_NAME}")
            IosDivider()
            IosRow(
                title = "YouTube",
                subtitle = "@gadgetcue",
                leadingIcon = SafariIcon.Play,
                leadingIconBg = Color(0xFFFF0000),
                showChevron = true,
                onClick = { onOpenLink("https://www.youtube.com/@gadgetcue") }
            )
            IosDivider(startIndent = 56.dp)
            IosRow(
                title = "Instagram",
                subtitle = "@gadgetcue",
                leadingIcon = SafariIcon.Camera,
                leadingIconBg = Color(0xFFE1306C),
                showChevron = true,
                onClick = { onOpenLink("https://www.instagram.com/gadgetcue/") }
            )
        }
    }

    val extras: Map<String, @Composable () -> Unit> = mapOf(
        "appearance" to appearanceGroup, "icon" to iconGroup, "layout" to layoutGroup, "startpage" to startPageGroup,
        "widgets" to widgetsGroup, "vpn" to vpnGroup, "blockers" to blockersGroup, "backup" to backupGroup, "about" to aboutGroup
    )
    val frame: @Composable () -> Unit = { SheetFrame(
        title = if (wide && page.isEmpty() && query.isEmpty()) SettingsSection.entries.first { it.id == section }.title else settingsPageTitle(page),
        scrolled = if (page.isEmpty()) list.canScrollBackward else pageList.canScrollBackward,
        // As on iPhone there is only the way back. On its side, with no list to go back to, it is Done
        button = { place -> if (wide) SheetIconButton(SafariIcon.Check, "Done", place, prominent = true, onClick = onDismiss) },
        leading = if (wide && page.isEmpty()) null else { place ->
            SheetIconButton(SafariIcon.Back, "Back", place, onClick = { if (page.isEmpty()) onDismiss() else back() })
        },
        floating = if (page.isNotEmpty()) null else { glass ->
            Box(Modifier.align(Alignment.BottomCenter).imePadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                SettingsSearchPill(query, { query = it }, glass)
            }
        }
    ) { behind, top ->
        AnimatedContent(
            targetState = page,
            // A page slides in over the list and back off it, as in iOS
            transitionSpec = {
                fun depth(id: String) = if (id.isEmpty()) 0 else 1 + id.count { it == '/' }
                val forward = depth(targetState) > depth(initialState)
                slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 380f)) { if (forward) it else -it / 4 } togetherWith
                    slideOutHorizontally(spring(dampingRatio = 0.9f, stiffness = 380f)) { if (forward) -it / 4 else it }
            },
            modifier = behind,
            label = "settings page"
        ) { shown ->
        if (shown.isNotEmpty()) {
            LazyColumn(
                state = pageList,
                modifier = Modifier.fillMaxSize().background(colors.groupedBackground),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 4.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val extra = extras[shown]
                // The bar already names the page, so its group needs no heading of the same words
                if (extra != null) item { CompositionLocalProvider(LocalPageTitle provides settingsPageTitle(shown)) { extra() } }
                else {
                    if (shown == "downloads") item { downloadOptions() }
                    settingsPage(shown, controller, { page = it }, onOpenPasswords)
                }
            }
        } else LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().background(colors.groupedBackground),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 4.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            fun part(id: String, content: @Composable () -> Unit) {
                if (!wide) item(key = id) { content() }
                else if (section == id) item(key = id) {
                    CompositionLocalProvider(LocalPageTitle provides SettingsSection.entries.first { it.id == id }.title) { content() }
                }
            }
            if (query.isNotEmpty()) {
                item {
                    SettingsSearchResults(query) { entry ->
                        focus.clearFocus()
                        query = ""
                        if (wide) section = entry.section
                        // On its side a section's own page is what the right pane already shows
                        if (entry.page.isNotEmpty() && !(wide && entry.page == entry.section)) page = entry.page
                        else jumpTo = entry.section
                    }
                }
                return@LazyColumn
            }
            // Header card, as iOS shows at the top of a settings page. On its side it heads the sidebar
            if (!wide) item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground).padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SafariCompassLogo(size = 60.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Safari by @gadgetcue", style = SafariTypography.title3, color = colors.label)
                }
            }

            part("default") { DefaultBrowserGroup() }

            // Search
            part("search") {
                IosInsetGroup(
                    header = "Search",
                    footer = "Private Browsing uses only what is on this phone for suggestions.",
                    footerLink = "About Search & Privacy…",
                    onFooterLink = { page = "searchinfo" }
                ) {
                    IosRow(title = "Search Engine", value = settings.searchEngine.displayName, showChevron = true, onClick = { page = "engine" })
                    IosDivider()
                    IosRow(
                        title = "Also Use in Private Browsing",
                        trailing = { IosToggleSwitch(settings.searchInPrivate, { v -> onUpdateSettings { it.copy(searchInPrivate = v) } }) }
                    )
                    if (!settings.searchInPrivate) {
                        IosDivider()
                        IosRow(title = "Private Search Engine", value = settings.privateSearchEngine.displayName, showChevron = true, onClick = { page = "privateengine" })
                    }
                    IosDivider()
                    IosRow(
                        title = "Search Engine Suggestions",
                        trailing = { IosToggleSwitch(settings.searchSuggestions, { v -> onUpdateSettings { it.copy(searchSuggestions = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Safari Suggestions",
                        trailing = { IosToggleSwitch(settings.safariSuggestions, { v -> onUpdateSettings { it.copy(safariSuggestions = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Show Recent Searches",
                        trailing = { IosToggleSwitch(settings.showRecentSearches, { v -> onUpdateSettings { it.copy(showRecentSearches = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Quick Website Search",
                        value = if (settings.quickWebsiteSearch) "On" else "Off",
                        showChevron = true,
                        onClick = { page = "quicksearch" }
                    )
                    IosDivider()
                    IosRow(
                        title = "Preload Top Hit",
                        trailing = { IosToggleSwitch(settings.preloadTopHit, { v -> onUpdateSettings { it.copy(preloadTopHit = v) } }) }
                    )
                }
            }

            // General
            part("general") {
                IosInsetGroup(header = "General") {
                    IosRow(title = "AutoFill", showChevron = true, onClick = { page = "autofill" })
                    IosDivider()
                    IosRow(
                        title = "Start Page Favorites",
                        value = controller.persistedState.bookmarkFolders.firstOrNull { it.id == settings.startFavoritesFolder }?.name ?: "Favorites",
                        showChevron = true,
                        onClick = { page = "favorites" }
                    )
                    IosDivider()
                    IosRow(
                        title = "Block Pop-ups",
                        trailing = { IosToggleSwitch(settings.blockPopups, { v -> onUpdateSettings { it.copy(blockPopups = v) } }) }
                    )
                    IosDivider()
                    IosRow(title = "Extensions", showChevron = true, onClick = onOpenExtensions)
                    IosDivider()
                    IosRow(title = "Downloads", value = DownloadFolder.label(settings.downloadFolder), showChevron = true, onClick = { page = "downloads" })
                }
            }

            // Tabs
            part("tabs") {
                IosInsetGroup(header = "Tabs", footer = "Allow Safari to automatically close tabs that haven't recently been viewed.") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
                        listOf("compact" to "Compact", "bottom" to "Bottom", "top" to "Top").forEach { (mode, label) ->
                            TabLayoutOption(
                                label = label,
                                mode = mode,
                                selected = settings.tabBarPosition == mode,
                                onClick = { onUpdateSettings { it.withTabBar(mode) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    IosDivider()
                    IosRow(
                        title = "Landscape Tab Bar",
                        trailing = { IosToggleSwitch(settings.landscapeTabBar, { v -> onUpdateSettings { it.copy(landscapeTabBar = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Allow Website Tinting",
                        trailing = { IosToggleSwitch(settings.websiteTinting, { v -> onUpdateSettings { it.copy(websiteTinting = v) } }) }
                    )
                    IosDivider()
                    IosRow(title = "Open Links", value = if (settings.openTabsInBackground) "In Background" else "In New Tab", showChevron = true, onClick = { page = "links" })
                    IosDivider()
                    IosRow(title = "Close Tabs", value = CLOSE_TABS.firstOrNull { it.first == settings.closeTabsPolicy }?.second ?: "Manually", showChevron = true, onClick = { page = "closetabs" })
                    IosDivider()
                    IosRow(
                        title = "Shake to Undo",
                        subtitle = "Reopens a closed tab",
                        trailing = { IosToggleSwitch(settings.shakeToUndo, { v -> onUpdateSettings { it.copy(shakeToUndo = v) } }) }
                    )
                }
            }

            // Profiles
            part("profiles") {
                val state = controller.persistedState
                IosInsetGroup(
                    header = "Profiles",
                    footer = if (controller.supportsProfiles) "Each profile keeps its own tabs, history, cookies, website data and Favorites."
                    else "Profiles need a newer Android System WebView."
                ) {
                    Profiles.all(state).forEach { profile ->
                        IosRow(
                            title = profile.name,
                            value = if (profile.id == state.activeProfileId) "In use" else null,
                            leading = { ProfileAvatar(profile) },
                            showChevron = true,
                            onClick = { page = "profile:${profile.id}" }
                        )
                        IosDivider()
                    }
                    IosRow(
                        title = "New Profile",
                        titleColor = if (controller.supportsProfiles) colors.accent else colors.tertiaryLabel,
                        onClick = if (controller.supportsProfiles) ({ page = "newprofile" }) else null
                    )
                }
            }

            // Privacy & Security
            part("privacy") {
                IosInsetGroup(header = "Privacy & Security", footerLink = "About Safari & Privacy…", onFooterLink = { page = "privacyinfo" }) {
                    IosRow(
                        title = "Prevent Cross-Site Tracking",
                        trailing = { IosToggleSwitch(settings.preventCrossSiteTracking, { v -> onUpdateSettings { it.copy(preventCrossSiteTracking = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Hide IP Address",
                        value = if (Vpn.status != VpnStatus.OFF) "Everywhere" else if (settings.hideIpFromTrackers) "From Trackers" else "Off",
                        showChevron = true,
                        onClick = { page = "hideip" }
                    )
                    IosDivider()
                    IosRow(
                        title = "Require Unlock for Private Browsing",
                        trailing = { IosToggleSwitch(settings.requireBiometricForPrivate, { v -> onUpdateSettings { it.copy(requireBiometricForPrivate = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Fraudulent Website Warning",
                        trailing = { IosToggleSwitch(settings.fraudWarning, { v -> onUpdateSettings { it.copy(fraudWarning = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Not Secure Connection Warning",
                        trailing = { IosToggleSwitch(settings.insecureWarning, { v -> onUpdateSettings { it.copy(insecureWarning = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Highlights in Reader",
                        trailing = { IosToggleSwitch(settings.readerHighlights, { v -> onUpdateSettings { it.copy(readerHighlights = v) } }) }
                    )
                }
            }

            // History and Website Data
            part("history") {
                IosInsetGroup(header = "History and Website Data") {
                    IosRow(title = "Import", titleColor = colors.accent, onClick = { page = "import" })
                    IosDivider()
                    IosRow(title = "Export", titleColor = colors.accent, onClick = { page = "export" })
                    IosDivider()
                    IosRow(title = "Clear History and Website Data", titleColor = colors.destructive, onClick = onOpenClearHistory)
                }
            }

            // Settings for Websites
            part("websites") {
                IosInsetGroup(header = "Settings for Websites") {
                    val rows = listOf(
                        "notify" to "Notify Me", "zoom" to "Page Zoom", "desktop" to "Request Desktop Website",
                        "reader" to "Reader", "dark" to "Adaptive Dark Mode", "camera" to "Camera",
                        "microphone" to "Microphone", "location" to "Location"
                    )
                    rows.forEachIndexed { i, (id, title) ->
                        if (i > 0) IosDivider()
                        IosRow(title = title, showChevron = true, onClick = { page = id })
                    }
                }
            }

            // Reading List
            part("reading") {
                IosInsetGroup(header = "Reading List", footer = "Saves Reading List pages to this phone, to read with no connection.") {
                    IosRow(
                        title = "Automatically Save Offline",
                        trailing = {
                            IosToggleSwitch(settings.saveReadingOffline, { v ->
                                onUpdateSettings { it.copy(saveReadingOffline = v) }
                                controller.syncOfflineReading()
                            })
                        }
                    )
                }
            }

            // Advanced
            if (!wide) item(key = "advanced") {
                IosInsetGroup { IosRow(title = "Advanced", showChevron = true, onClick = { page = "advanced" }) }
            } else part("advanced") { AdvancedPage(controller) { page = "advanced/$it" } }

            // What this app has beyond Safari's own settings, each on a page of its own
            if (!wide) item(key = "more") {
                IosInsetGroup(header = "More") {
                    val rows = SettingsSection.entries.filter { it.id in extras }
                    rows.forEachIndexed { i, entry ->
                        if (i > 0) IosDivider(startIndent = 56.dp)
                        IosRow(
                            title = entry.title,
                            leadingIcon = entry.icon,
                            leadingIconBg = Color(entry.color),
                            showChevron = true,
                            onClick = { page = entry.id }
                        )
                    }
                }
            } else extras[section]?.let { content -> part(section) { content() } }
            item { Spacer(Modifier.height(24.dp)) }
        }
        }
    } }
    if (!wide) frame() else Row(
        // Clear of a camera cut-out, which sits at one end when the phone is on its side
        Modifier.fillMaxSize().background(colors.groupedBackground)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        Box(Modifier.width(SIDEBAR).fillMaxHeight()) {
            SettingsSidebar(section) { chosen -> focus.clearFocus(); page = ""; section = chosen }
        }
        Box(Modifier.width(0.5.dp).fillMaxHeight().background(colors.separator))
        Box(Modifier.weight(1f).fillMaxHeight()) { frame() }
    }
}

/** Resizes the whole app, so only once the slider is let go. */
@Composable
private fun DisplaySizeRow(current: Int, onChange: (Int) -> Unit) {
    val colors = SafariTheme.colors
    var chosen by remember(current) { mutableStateOf(DisplaySize.clean(current)) }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Display Size", style = SafariTypography.body, color = colors.label)
            Text(
                if (chosen == DisplaySize.DEFAULT) "Default" else "$chosen%",
                style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Smaller", style = SafariTypography.caption, color = colors.secondaryLabel)
            IosGlassSlider(
                value = DisplaySize.toSlider(chosen),
                onValueChange = { chosen = DisplaySize.fromSlider(it) },
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                onValueChangeFinished = { if (chosen != current) onChange(chosen) }
            )
            Text("Larger", style = SafariTypography.caption, color = colors.secondaryLabel)
        }
    }
}

/**
 * Where Settings was left. Some changes build the screen again (Display Size builds the whole activity),
 * and the person should still be on the page they were changing. Forgotten when Settings is closed.
 */
internal object SettingsPlace {
    var page = ""
    var section = "general"
    var index = 0
    var offset = 0

    fun clear() { page = ""; section = "general"; index = 0; offset = 0 }
}

private val SIDEBAR = 270.dp

/** The sections of Settings, in the order of the list. */
private enum class SettingsSection(val id: String, val title: String, val icon: SafariIcon, val color: Long) {
    DEFAULT("default", "Default Browser", SafariIcon.Globe, 0xFF0A84FF),
    SEARCH("search", "Search", SafariIcon.Search, 0xFF8E8E93),
    GENERAL("general", "General", SafariIcon.Gear, 0xFF8E8E93),
    TABS("tabs", "Tabs", SafariIcon.Tabs, 0xFF0A84FF),
    PROFILES("profiles", "Profiles", SafariIcon.Person, 0xFF30B0C7),
    PRIVACY("privacy", "Privacy & Security", SafariIcon.LockShield, 0xFF0A84FF),
    HISTORY("history", "History & Website Data", SafariIcon.History, 0xFF5E5CE6),
    WEBSITES("websites", "Settings for Websites", SafariIcon.Sliders, 0xFF34C759),
    READING("reading", "Reading List", SafariIcon.Glasses, 0xFFFF9F0A),
    ADVANCED("advanced", "Advanced", SafariIcon.FilterLines, 0xFF8E8E93),
    APPEARANCE("appearance", "Appearance & Liquid Glass", SafariIcon.Palette, 0xFFAF52DE),
    ICON("icon", "App Icon", SafariIcon.Sparkles, 0xFF5E5CE6),
    LAYOUT("layout", "Tabs & Layout", SafariIcon.VerticalTabs, 0xFF0A84FF),
    STARTPAGE("startpage", "Start Page", SafariIcon.Star, 0xFFFF9F0A),
    WIDGETS("widgets", "Widgets", SafariIcon.Grid3x3, 0xFF30B0C7),
    VPN("vpn", "VPN", SafariIcon.Shield, 0xFF34C759),
    BLOCKERS("blockers", "Content Blockers", SafariIcon.ShieldBan, 0xFFFF453A),
    BACKUP("backup", "Backup & Restore", SafariIcon.ArrowDownLeftCircle, 0xFF34C759),
    ABOUT("about", "About", SafariIcon.Info, 0xFF8E8E93)
}

@Composable
private fun SettingsSidebar(selected: String, onSelect: (String) -> Unit) {
    val colors = SafariTheme.colors
    val list = rememberLazyListState()
    SheetFrame(title = "Settings", button = {}, scrolled = list.canScrollBackward) { behind, top ->
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides com.ios.safari.ui.components.IosIndication.SidebarRow) {
        LazyColumn(
            state = list,
            modifier = behind,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SafariCompassLogo(size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Safari by @gadgetcue", style = SafariTypography.headline, color = colors.label)
                }
            }
            items(SettingsSection.entries, key = { it.id }) { entry ->
                Row(
                    Modifier.fillMaxWidth().clip(CircleShape)
                        .background(if (entry.id == selected) colors.label.copy(alpha = 0.1f) else Color.Transparent)
                        .clickable { onSelect(entry.id) }
                        .semantics { this.selected = entry.id == selected }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Color(entry.color)), contentAlignment = Alignment.Center) {
                        SafariGlyph(entry.icon, Color.White, size = 17.dp, strokeWidth = 2f)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(entry.title, style = SafariTypography.body, color = colors.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        }
    }
}

@Composable
private fun TabLayoutOption(
    label: String,
    mode: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    Column(
        modifier = modifier.iosBounceClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // A phone drawn in outline with its bars, and the choice marked under the name, as on iPhone
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(78.dp)
                .border(2.dp, if (selected) colors.accent else colors.secondaryLabel.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                .padding(5.dp)
        ) {
            val activeTint = if (selected) colors.accent else colors.secondaryLabel.copy(alpha = 0.55f)
            when (mode) {
                "compact" -> {
                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(activeTint))
                        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(activeTint))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(activeTint))
                    }
                }
                // The address on top with the open tabs in a row under it
                "ipad" -> {
                    Column(
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(activeTint))
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.35f)))
                        }
                    }
                }
                "bottom" -> {
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(activeTint))
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                    }
                }
                "top" -> {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(6.dp).clip(CircleShape).background(activeTint))
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(5.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                }
                "vertical" -> {
                    Box(Modifier.align(Alignment.CenterStart).width(9.dp).height(46.dp).clip(RoundedCornerShape(6.dp)).background(activeTint))
                    Box(Modifier.align(Alignment.BottomEnd).width(22.dp).height(5.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                }
            }
        }
        Text(label, style = SafariTypography.subheadline, color = colors.label, maxLines = 1)
        Box(
            Modifier.size(20.dp).clip(CircleShape)
                .background(if (selected) colors.accent else Color.Transparent)
                .border(1.5.dp, if (selected) colors.accent else colors.secondaryLabel.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) SafariGlyph(SafariIcon.Check, Color.White, size = 13.dp, strokeWidth = 2.8f)
        }
    }
}

/** Vertical brings the landscape sidebar of tabs out with it, and leaving Vertical puts it away again. */
private fun SafariSettings.withTabBar(position: String) = copy(
    tabBarPosition = position,
    landscapeSidebar = when {
        position == "vertical" -> "open"
        tabBarPosition == "vertical" -> "hidden"
        else -> landscapeSidebar
    }
)
