package com.ios.safari.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ios.safari.data.SafariExchange
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SearchEngine
import com.ios.safari.engine.SafariController
import com.ios.safari.engine.WebsiteData
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PROTECTION = listOf("off" to "Off", "private" to "Private Browsing", "all" to "All Browsing")
internal val CLOSE_TABS = listOf("manual" to "Manually", "day" to "After One Day", "week" to "After One Week", "month" to "After One Month")

/** A page that is one list of choices. */
@Composable
internal fun ChoicePage(options: List<Pair<String, String>>, selected: String, footer: String? = null, onSelect: (String) -> Unit) {
    IosInsetGroup(footer = footer) {
        options.forEachIndexed { i, (id, label) ->
            if (i > 0) IosDivider()
            CheckRow(label, selected == id) { onSelect(id) }
        }
    }
}

@Composable
internal fun EnginePage(controller: SafariController, isPrivate: Boolean) {
    val settings = controller.settings
    val engine = if (isPrivate) settings.privateSearchEngine else settings.searchEngine
    ChoicePage(SearchEngine.entries.map { it.name to it.displayName }, engine.name) { name ->
        val chosen = SearchEngine.valueOf(name)
        controller.updateSettings { if (isPrivate) it.copy(privateSearchEngine = chosen) else it.copy(searchEngine = chosen) }
    }
}

@Composable
private fun Switch(title: String, on: Boolean, subtitle: String? = null, change: (Boolean) -> Unit) {
    IosRow(title = title, subtitle = subtitle, trailing = { IosToggleSwitch(on, change) })
}

/** Advanced, laid out as on iPhone. */
@Composable
internal fun AdvancedPage(controller: SafariController, onGo: (String) -> Unit) {
    val settings = controller.settings
    fun set(change: (SafariSettings) -> SafariSettings) = controller.updateSettings(change)
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup {
            IosRow(title = "Website Data", showChevron = true, onClick = { onGo("websitedata") })
        }
        IosInsetGroup(
            header = "Privacy",
            footer = "Safari can ask websites not to sell or share your data. This may cause some websites not to work properly."
        ) {
            IosRow(
                title = "Advanced Tracking and Fingerprinting Protection",
                subtitle = PROTECTION.firstOrNull { it.first == settings.fingerprintProtection }?.second,
                showChevron = true,
                onClick = { onGo("fingerprint") }
            )
            IosDivider()
            Switch("Block All Cookies", settings.blockAllCookies) { v -> set { it.copy(blockAllCookies = v) } }
            IosDivider()
            Switch("Use Global Privacy Control", settings.globalPrivacyControl) { v -> set { it.copy(globalPrivacyControl = v) } }
        }
        IosInsetGroup(header = "Developer") {
            Switch("JavaScript", settings.javaScriptEnabled) { v -> set { it.copy(javaScriptEnabled = v) } }
        }
        IosInsetGroup(footer = "To use the Web Inspector, connect this phone to a computer with a cable, turn on USB debugging and open chrome://inspect there.") {
            Switch("Web Inspector", settings.webInspector) { v -> set { it.copy(webInspector = v) } }
        }
    }
}

@Composable
internal fun FingerprintPage(controller: SafariController) {
    ChoicePage(
        PROTECTION, controller.settings.fingerprintProtection,
        "Makes it harder for websites to recognise this phone. A change applies to pages loaded from now on."
    ) { id -> controller.updateSettings { it.copy(fingerprintProtection = id) } }
}

private fun size(bytes: Long) = when {
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "${bytes / 1_000} KB"
    else -> "$bytes bytes"
}

@Composable
internal fun WebsiteDataPage(controller: SafariController) {
    val colors = SafariTheme.colors
    var sites by remember { mutableStateOf<List<WebsiteData>?>(null) }
    fun load() = controller.websiteData { sites = it }
    LaunchedEffect(Unit) { load() }
    val found = sites
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup {
            if (found == null) IosRow(title = "Loading…", titleColor = colors.secondaryLabel)
            else if (found.isEmpty()) IosRow(title = "No website data", titleColor = colors.secondaryLabel)
            else found.forEachIndexed { i, site ->
                if (i > 0) IosDivider()
                IosRow(
                    title = site.host,
                    subtitle = listOfNotNull(
                        "Cookies".takeIf { site.cookies > 0 },
                        size(site.bytes).takeIf { site.bytes > 0 }
                    ).joinToString().ifEmpty { "Stored data" },
                    trailing = {
                        Box(
                            Modifier.iosBounceClick { controller.removeWebsiteData(listOf(site)); sites = found - site }
                                .semantics { contentDescription = "Remove ${site.host}" }.padding(6.dp)
                        ) { SafariGlyph(SafariIcon.Trash, colors.destructive, size = 16.dp) }
                    }
                )
            }
        }
        if (!found.isNullOrEmpty()) IosInsetGroup {
            IosRow(title = "Remove All Website Data", titleColor = colors.destructive, onClick = {
                controller.removeWebsiteData(found)
                sites = emptyList()
            })
        }
    }
}

/** Import: choose a file, see what it holds, then bring it in. */
@Composable
internal fun ImportPage(controller: SafariController) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chosen by remember { mutableStateOf<SafariExchange.Imported?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    val name = uri.lastPathSegment.orEmpty()
                    checkNotNull(context.contentResolver.openInputStream(uri)).use { SafariExchange.read(name, it) }
                }.getOrNull()
            }
            chosen = read?.takeUnless { it.isEmpty }
            note = if (chosen == null) "Nothing to import in that file." else null
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            "Import your bookmarks, history, passwords and other browser data into Safari.",
            style = SafariTypography.subheadline,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        IosInsetGroup(footer = note) {
            IosRow(title = "Choose File…", titleColor = colors.accent, onClick = { note = null; pick.launch(arrayOf("*/*")) })
        }
        chosen?.let { data ->
            IosInsetGroup(header = "In This File") {
                val counts = listOf(
                    "Bookmarks" to data.bookmarks.size, "Reading List" to data.readingList.size,
                    "History" to data.history.size, "Passwords" to data.passwords.size
                ).filter { it.second > 0 }
                counts.forEach { (what, n) ->
                    IosRow(title = what, value = "$n")
                    IosDivider()
                }
                IosRow(title = "Import to Safari", titleColor = colors.accent, onClick = {
                    note = "Imported: ${controller.importData(data)}"
                    chosen = null
                })
            }
        }
    }
}

// --- Search ---

/** Something in Settings that search can find: the page it is on, or the group of the list it is in. */
internal class SettingsEntry(val title: String, val where: String, val section: String, val page: String = "", val words: String = "")

internal val SETTINGS_INDEX: List<SettingsEntry> = buildList {
    fun group(section: String, where: String, vararg titles: String) = titles.forEach { add(SettingsEntry(it, where, section)) }
    fun page(section: String, page: String, where: String, vararg titles: String) = titles.forEach { add(SettingsEntry(it, where, section, page)) }
    group("default", "Safari", "Default Browser App")
    group("search", "Search", "Also Use in Private Browsing", "Search Engine Suggestions", "Safari Suggestions", "Show Recent Searches", "Preload Top Hit")
    page("search", "engine", "Search", "Search Engine")
    page("search", "quicksearch", "Search", "Quick Website Search")
    page("general", "autofill", "General", "AutoFill", "Saved Passwords", "Saved Credit Cards")
    page("general", "favorites", "General", "Start Page Favorites")
    group("general", "General", "Block Pop-ups", "Extensions")
    page("general", "downloads", "Downloads", "Downloads", "Download Manager", "Download Button", "Wi-Fi Only", "Combine Wi-Fi and Mobile", "Remove Download List Items")
    group("tabs", "Tabs", "Compact, Bottom, Top", "Landscape Tab Bar", "Allow Website Tinting", "Shake to Undo")
    page("tabs", "links", "Tabs", "Open Links")
    page("tabs", "closetabs", "Tabs", "Close Tabs")
    group("profiles", "Profiles", "New Profile")
    group("privacy", "Privacy & Security", "Prevent Cross-Site Tracking", "Require Unlock for Private Browsing", "Fraudulent Website Warning", "Not Secure Connection Warning", "Highlights in Reader")
    page("privacy", "hideip", "Privacy & Security", "Hide IP Address")
    page("history", "import", "History and Website Data", "Import")
    page("history", "export", "History and Website Data", "Export")
    group("history", "History and Website Data", "Clear History and Website Data")
    listOf(
        "notify" to "Notify Me", "zoom" to "Page Zoom", "desktop" to "Request Desktop Website", "reader" to "Reader",
        "dark" to "Adaptive Dark Mode", "camera" to "Camera", "microphone" to "Microphone", "location" to "Location"
    ).forEach { (id, title) -> page("websites", id, "Settings for Websites", title) }
    group("reading", "Reading List", "Automatically Save Offline")
    add(SettingsEntry("Website Data", "Advanced", "advanced", "advanced/websitedata", "cookies storage"))
    page("advanced", "advanced/fingerprint", "Advanced", "Advanced Tracking and Fingerprinting Protection")
    page("advanced", "advanced", "Advanced", "Block All Cookies", "Use Global Privacy Control", "JavaScript", "Web Inspector")
    page("appearance", "appearance", "Appearance & Liquid Glass", "Appearance", "Display Size", "Dark Mode", "Light Mode", "Liquid Glass", "Glass Style", "Blur Inside Pop-ups", "Real-Time Glass Blur")
    page("icon", "icon", "App Icon", "App Icon")
    page("layout", "layout", "Tabs & Layout", "iPad Tab Bar", "Vertical Tabs", "Sidebar in Landscape", "Hide Tab Bar While Scrolling")
    page("startpage", "startpage", "Start Page", "New Tab Opens With", "Homepage", "Customize Start Page", "Show Favorites Bar", "Favorites Bar Appearance", "Favorites Bar Position", "Show Links on Hover", "Start PiP Automatically")
    page("widgets", "widgets", "Widgets", "Widgets")
    page("vpn", "vpn", "VPN", "VPN")
    page("blockers", "blockers", "Content Blockers", "Block Ads & Pop-ups", "Cosmetic Ad Hiding", "Block Cookie Banners", "Add Custom Blocked Domain", "Upgrade HTTP to HTTPS", "Fix Sign-In and Captchas", "Privacy & Ad Blocker Report")
    page("backup", "backup", "Backup & Restore", "Backup & Restore")
    page("about", "about", "About", "About", "YouTube", "Instagram", "Version")
}

internal fun searchSettings(query: String): List<SettingsEntry> {
    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return SETTINGS_INDEX.filter { e -> words.all { it in "${e.title} ${e.where} ${e.words}".lowercase() } }
}

/** The search pill that floats at the foot of Settings, as in iOS. */
@Composable
internal fun SettingsSearchPill(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    val colors = SafariTheme.colors
    val focus = LocalFocusManager.current
    Row(modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 18.dp, strokeWidth = 2.1f)
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = SafariTypography.body.copy(color = colors.label),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Search Settings" },
            decorationBox = { inner ->
                if (query.isEmpty()) Text("Search", style = SafariTypography.body, color = colors.secondaryLabel)
                inner()
            }
        )
        if (query.isNotEmpty()) Box(
            Modifier.iosBounceClick { onChange(""); focus.clearFocus() }
                .semantics { contentDescription = "Clear search" }.padding(4.dp)
        ) { SafariGlyph(SafariIcon.CloseCircle, colors.secondaryLabel, size = 18.dp) }
    }
}

@Composable
internal fun SettingsSearchResults(query: String, onOpen: (SettingsEntry) -> Unit) {
    val colors = SafariTheme.colors
    val found = searchSettings(query)
    IosInsetGroup {
        if (found.isEmpty()) IosRow(title = "No Results", titleColor = colors.secondaryLabel)
        found.forEachIndexed { i, entry ->
            if (i > 0) IosDivider()
            IosRow(title = entry.title, subtitle = entry.where.takeIf { it != entry.title }, showChevron = true, onClick = { onOpen(entry) })
        }
    }
}
