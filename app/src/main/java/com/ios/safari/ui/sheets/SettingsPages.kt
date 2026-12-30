package com.ios.safari.ui.sheets

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.ContactInfo
import com.ios.safari.data.Profile
import com.ios.safari.data.Profiles
import com.ios.safari.data.SafariExchange
import com.ios.safari.data.SavedCard
import com.ios.safari.data.SearchEngine
import com.ios.safari.engine.DownloadFolder
import com.ios.safari.engine.SafariController
import com.ios.safari.engine.Vpn
import com.ios.safari.engine.VpnStatus
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The colours a profile can wear. */
val PROFILE_COLORS = listOf(0xFF007AFF, 0xFF34C759, 0xFFFF9500, 0xFFFF3B30, 0xFFAF52DE, 0xFFFF2D55, 0xFF5AC8FA, 0xFF8E8E93)

fun profileColor(index: Int) = Color(PROFILE_COLORS[index.mod(PROFILE_COLORS.size)])

internal fun settingsPageTitle(page: String): String = when (page.substringAfterLast('/').substringBefore(':')) {
    "autofill" -> "AutoFill"
    "quicksearch" -> "Quick Website Search"
    "favorites" -> "Start Page Favorites"
    "barstyle" -> "Favorites Bar"
    "barplace" -> "Favorites Bar Position"
    "downloads" -> "Downloads"
    "hideip" -> "Hide IP Address"
    "newprofile" -> "New Profile"
    "profile" -> "Profile"
    "searchinfo" -> "Search & Privacy"
    "privacyinfo" -> "Safari & Privacy"
    "export" -> "Export"
    "notify" -> "Notify Me"
    "zoom" -> "Page Zoom"
    "desktop" -> "Desktop Website"
    "reader" -> "Reader"
    "dark" -> "Adaptive Dark Mode"
    "camera" -> "Camera"
    "microphone" -> "Microphone"
    "location" -> "Location"
    "engine" -> "Search Engine"
    "privateengine" -> "Private Search Engine"
    "links" -> "Open Links"
    "closetabs" -> "Close Tabs"
    "import" -> "Import"
    "advanced" -> "Advanced"
    "websitedata" -> "Website Data"
    "fingerprint" -> "Fingerprinting Protection"
    "appearance" -> "Appearance & Liquid Glass"
    "icon" -> "App Icon"
    "layout" -> "Tabs & Layout"
    "startpage" -> "Start Page"
    "widgets" -> "Widgets"
    "vpn" -> "VPN"
    "blockers" -> "Content Blockers"
    "backup" -> "Backup & Restore"
    "about" -> "About"
    else -> "Safari"
}

internal val BAR_STYLES = listOf("both" to "Show Icons and Text", "icons" to "Show Icons Only", "text" to "Show Text Only")

@Composable
internal fun CheckRow(title: String, checked: Boolean, subtitle: String? = null, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    IosRow(
        title = title,
        subtitle = subtitle,
        trailing = if (checked) ({ SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }) else null,
        onClick = onClick
    )
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, keyboard: KeyboardType = KeyboardType.Text) {
    val colors = SafariTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, style = SafariTypography.caption, color = colors.secondaryLabel)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = SafariTypography.body.copy(color = colors.label),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ActionRow(title: String, enabled: Boolean = true, destructive: Boolean = false, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    IosRow(
        title = title,
        titleColor = if (!enabled) colors.tertiaryLabel else if (destructive) colors.destructive else colors.accent,
        onClick = if (enabled) onClick else null
    )
}

/** A list of sites, each with a value and a way to take it off the list. */
@Composable
private fun SiteList(header: String, sites: List<Pair<String, String>>, empty: String, onRemove: (String) -> Unit) {
    val colors = SafariTheme.colors
    IosInsetGroup(header = header) {
        if (sites.isEmpty()) IosRow(title = empty, titleColor = colors.secondaryLabel)
        sites.forEachIndexed { i, (site, value) ->
            if (i > 0) IosDivider()
            IosRow(
                title = site,
                value = value,
                trailing = {
                    SafariGlyph(SafariIcon.Trash, colors.destructive, size = 16.dp, modifier = Modifier.clickable { onRemove(site) }.padding(2.dp))
                }
            )
        }
    }
}

/** The pages inside Settings. */
internal fun LazyListScope.settingsPage(
    page: String,
    controller: SafariController,
    onGo: (String) -> Unit,
    onOpenPasswords: () -> Unit
) {
    val leaf = page.substringAfterLast('/')
    when (leaf.substringBefore(':')) {
        "engine", "privateengine" -> item { EnginePage(controller, leaf == "privateengine") }
        "links" -> item {
            ChoicePage(
                listOf("tab" to "In New Tab", "background" to "In Background"),
                if (controller.settings.openTabsInBackground) "background" else "tab"
            ) { id -> controller.updateSettings { it.copy(openTabsInBackground = id == "background") } }
        }
        "closetabs" -> item {
            ChoicePage(CLOSE_TABS, controller.settings.closeTabsPolicy) { id -> controller.updateSettings { it.copy(closeTabsPolicy = id) } }
        }
        "import" -> item { ImportPage(controller) }
        "advanced" -> item { AdvancedPage(controller) { onGo("$page/$it") } }
        "websitedata" -> item { WebsiteDataPage(controller) }
        "fingerprint" -> item { FingerprintPage(controller) }
        "autofill" -> item { AutoFillPage(controller, onOpenPasswords) }
        "quicksearch" -> item { QuickSearchPage(controller) }
        "favorites" -> item { FavoritesPage(controller) }
        "barstyle" -> item {
            IosInsetGroup {
                BAR_STYLES.forEachIndexed { i, (id, label) ->
                    if (i > 0) IosDivider()
                    CheckRow(label, controller.settings.favoritesBarStyle == id) {
                        controller.updateSettings { it.copy(favoritesBarStyle = id) }
                    }
                }
            }
        }
        "barplace" -> item {
            IosInsetGroup {
                listOf("top" to "Top", "bottom" to "Bottom").forEachIndexed { i, (id, label) ->
                    if (i > 0) IosDivider()
                    CheckRow(label, controller.settings.favoritesBarPosition == id) {
                        controller.updateSettings { it.copy(favoritesBarPosition = id) }
                    }
                }
            }
        }
        "downloads" -> item { DownloadsPage(controller) }
        "hideip" -> item { HideIpPage(controller) }
        "newprofile" -> item { ProfilePage(controller, null) { onGo("") } }
        "profile" -> item { ProfilePage(controller, leaf.substringAfter(':')) { onGo("") } }
        "searchinfo" -> item { Info(SEARCH_PRIVACY) }
        "privacyinfo" -> item { Info(SAFARI_PRIVACY) }
        "export" -> item { ExportPage(controller) }
        "notify" -> item {
            val watches = controller.persistedState.pageWatches
            SiteList(
                "Watched Pages",
                watches.map { it.url to "Every ${it.intervalHours} h" },
                "No pages. Use Notify Me in the page menu."
            ) { controller.removeWatch(it) }
        }
        "zoom" -> item { ZoomPage(controller) }
        "desktop" -> item {
            val on = controller.settings.defaultDesktopMode
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                IosInsetGroup {
                    IosRow(title = "All Websites", trailing = {
                        IosToggleSwitch(on, { v -> controller.updateSettings { it.copy(defaultDesktopMode = v) } })
                    })
                }
                SiteList(
                    "Websites",
                    controller.persistedState.desktopByDomain.map { it.key to if (it.value) "Desktop" else "Mobile" },
                    "No website has its own choice."
                ) { controller.forgetSiteDesktop(it) }
            }
        }
        "reader" -> item { ReaderPage(controller) }
        "dark" -> item {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                IosInsetGroup(footer = "Darkens websites that have no dark style of their own, in Dark Mode.") {
                    IosRow(title = "All Websites", trailing = {
                        IosToggleSwitch(controller.settings.adaptiveDarkMode, { v -> controller.updateSettings { it.copy(adaptiveDarkMode = v) } })
                    })
                }
                SiteList(
                    "Turned Off For",
                    controller.persistedState.adaptiveDarkDisabledDomains.map { it to "Off" },
                    "No websites."
                ) { controller.forgetSiteDark(it) }
            }
        }
        "camera", "microphone", "location" -> item { PermissionPage(controller, page) }
    }
}

// --- AutoFill ---

@Composable
private fun AutoFillPage(controller: SafariController, onOpenPasswords: () -> Unit) {
    val settings = controller.settings
    val colors = SafariTheme.colors
    var editing by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { controller.loadAutofill() }
    val saved = controller.autofillDetails

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup(header = "AutoFill", footer = "Kept encrypted on this phone. Never filled in Private Browsing.") {
            IosRow(title = "Use Contact Info", trailing = {
                IosToggleSwitch(settings.autofillContact, { v -> controller.updateSettings { it.copy(autofillContact = v) } })
            })
            IosDivider()
            IosRow(title = "My Info", value = saved.contact.name.ifBlank { "Not set" }, showChevron = true,
                onClick = { editing = if (editing == "contact") "" else "contact" })
            IosDivider()
            IosRow(title = "User Names and Passwords", trailing = {
                IosToggleSwitch(settings.autofillPasswords, { v -> controller.updateSettings { it.copy(autofillPasswords = v) } })
            })
            IosDivider()
            IosRow(title = "Saved Passwords", showChevron = true, onClick = onOpenPasswords)
            IosDivider()
            IosRow(title = "Credit Cards", trailing = {
                IosToggleSwitch(settings.autofillCards, { v -> controller.updateSettings { it.copy(autofillCards = v) } })
            })
            IosDivider()
            IosRow(title = "Saved Credit Cards", value = "${saved.cards.size}", showChevron = true, onClick = {
                if (editing == "cards") editing = "" else controller.confirmIdentity { if (it) editing = "cards" }
            })
        }

        if (editing == "contact") {
            var info by remember(saved.contact) { mutableStateOf(saved.contact) }
            IosInsetGroup(header = "My Info") {
                Field("Name", info.name, { info = info.copy(name = it) })
                IosDivider()
                Field("Email", info.email, { info = info.copy(email = it) }, KeyboardType.Email)
                IosDivider()
                Field("Phone", info.phone, { info = info.copy(phone = it) }, KeyboardType.Phone)
                IosDivider()
                Field("Street Address", info.address, { info = info.copy(address = it) })
                IosDivider()
                Field("City", info.city, { info = info.copy(city = it) })
                IosDivider()
                Field("State or County", info.region, { info = info.copy(region = it) })
                IosDivider()
                Field("Postcode", info.postalCode, { info = info.copy(postalCode = it) })
                IosDivider()
                Field("Country", info.country, { info = info.copy(country = it) })
                IosDivider()
                ActionRow("Save My Info") { controller.saveContact(info); editing = "" }
            }
        }

        if (editing == "cards") {
            var name by remember { mutableStateOf("") }
            var number by remember { mutableStateOf("") }
            var expiry by remember { mutableStateOf("") }
            IosInsetGroup(header = "Saved Credit Cards", footer = "The security code is never saved.") {
                saved.cards.forEach { card ->
                    IosRow(
                        title = "•••• ${card.lastFour}",
                        subtitle = "${card.name}  ${"%02d".format(card.expiryMonth)}/${card.expiryYear % 100}",
                        trailing = {
                            SafariGlyph(SafariIcon.Trash, colors.destructive, size = 16.dp, modifier = Modifier.clickable { controller.deleteCard(card.id) }.padding(2.dp))
                        }
                    )
                    IosDivider()
                }
                Field("Name on Card", name, { name = it })
                IosDivider()
                Field("Card Number", number, { number = it }, KeyboardType.Number)
                IosDivider()
                Field("Expiry (MM/YY)", expiry, { expiry = it }, KeyboardType.Number)
                IosDivider()
                val card = parseCard(name, number, expiry)
                ActionRow("Add Card", enabled = card != null) {
                    card?.let(controller::addCard)
                    name = ""; number = ""; expiry = ""
                }
            }
        }
    }
}

/** A card from what was typed, or null while it is not one yet. */
internal fun parseCard(name: String, number: String, expiry: String): SavedCard? {
    val digits = number.filter(Char::isDigit)
    val date = expiry.filter(Char::isDigit)
    if (!SavedCard.isValidNumber(digits) || date.length !in listOf(4, 6)) return null
    val month = date.take(2).toInt()
    if (month !in 1..12) return null
    val year = date.drop(2).toInt().let { if (it < 100) 2000 + it else it }
    return SavedCard(name = name.trim(), number = digits, expiryMonth = month, expiryYear = year)
}

// --- Search, favorites, downloads ---

@Composable
private fun QuickSearchPage(controller: SafariController) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup(footer = "Once you have searched a website, type its name and then your words in the address field.") {
            IosRow(title = "Quick Website Search", trailing = {
                IosToggleSwitch(controller.settings.quickWebsiteSearch, { v -> controller.updateSettings { it.copy(quickWebsiteSearch = v) } })
            })
        }
        SiteList(
            "Shortcuts",
            controller.persistedState.quickSearchSites.map { it.host to "" },
            "No websites searched yet."
        ) { controller.removeQuickSite(it) }
    }
}

@Composable
private fun FavoritesPage(controller: SafariController) {
    val state = controller.persistedState
    IosInsetGroup(footer = "The folder shown as Favorites on the Start Page.") {
        state.bookmarkFolders.filterNot { it.id.startsWith(BookmarkItem.GROUP_PREFIX) }.forEachIndexed { i, folder ->
            if (i > 0) IosDivider()
            CheckRow(folder.name, state.settings.startFavoritesFolder == folder.id) {
                val profile = Profiles.active(state)
                if (profile != null) controller.updateProfile(profile.copy(favoritesFolderId = folder.id))
                else controller.updateSettings { it.copy(startFavoritesFolder = folder.id) }
            }
        }
    }
}

@Composable
private fun DownloadsPage(controller: SafariController) {
    val context = LocalContext.current
    val folder = controller.settings.downloadFolder
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val kept = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.isSuccess
        if (kept) controller.updateSettings { it.copy(downloadFolder = uri.toString()) }
        else controller.showToast("Safari can't keep access to that folder")
    }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup(header = "Save Downloaded Files To") {
            CheckRow("Downloads", folder.isBlank()) { controller.updateSettings { it.copy(downloadFolder = "") } }
            IosDivider()
            if (folder.isNotBlank()) {
                CheckRow(DownloadFolder.label(folder), true) {}
                IosDivider()
            }
            ActionRow("Other…") { pick.launch(null) }
        }
        IosInsetGroup(header = "Remove Download List Items") {
            val rules = listOf("day" to "After One Day", "exit" to "When Safari Closes", "done" to "Upon Successful Download", "manual" to "Manually")
            rules.forEachIndexed { i, (id, label) ->
                if (i > 0) IosDivider()
                CheckRow(label, controller.settings.downloadCleanup == id) {
                    controller.updateSettings { it.copy(downloadCleanup = id) }
                    controller.tidyDownloads()
                }
            }
        }
    }
}

// --- Privacy ---

@Composable
private fun HideIpPage(controller: SafariController) {
    val context = LocalContext.current
    val vpnOn = Vpn.status != VpnStatus.OFF
    val hide = controller.settings.hideIpFromTrackers
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (android.net.VpnService.prepare(context) == null) Vpn.connect(context)
    }
    LaunchedEffect(Unit) { Vpn.refresh(context) }
    fun choose(trackers: Boolean, everywhere: Boolean) {
        controller.updateSettings { it.copy(hideIpFromTrackers = trackers) }
        if (!everywhere) {
            if (vpnOn) Vpn.disconnect(context)
        } else if (!vpnOn) {
            val ask = android.net.VpnService.prepare(context)
            if (ask != null) permission.launch(ask) else Vpn.connect(context)
        }
    }
    IosInsetGroup(
        footer = "From Trackers blocks known trackers, so they never receive your address. " +
            "Hiding it from websites too needs a VPN: add a WireGuard file under VPN."
    ) {
        CheckRow("From Trackers and Websites", vpnOn, subtitle = if (Vpn.server == null) "Add a VPN file first" else "Through ${Vpn.server}") {
            if (Vpn.server == null) controller.showToast("Add a WireGuard file under VPN first")
            else choose(trackers = true, everywhere = true)
        }
        IosDivider()
        CheckRow("From Trackers", !vpnOn && hide) { choose(trackers = true, everywhere = false) }
        IosDivider()
        CheckRow("Off", !vpnOn && !hide) { choose(trackers = false, everywhere = false) }
    }
}

private val SEARCH_PRIVACY = listOf(
    "Search engine" to "What you type in the address field is sent to your search engine to get its suggestions. Turn Search Engine Suggestions off to send nothing until you press Go.",
    "Private Browsing" to "No suggestions are fetched from the search engine. Only what is on this phone is offered.",
    "Safari Suggestions" to "Top Hit, bookmarks, history and open tabs are matched on this phone. Nothing is sent anywhere.",
    "Preload Top Hit" to "The most likely page is fetched while you type, so that website sees a visit even if you go elsewhere.",
    "Quick Website Search" to "The list of websites you have searched is kept on this phone."
)

private val SAFARI_PRIVACY = listOf(
    "Your data" to "History, bookmarks, tabs and settings stay on this phone. There is no account and nothing is synced.",
    "Passwords and cards" to "Encrypted with a key held by Android. Card security codes are never saved.",
    "Tracking" to "Known trackers are blocked on the phone using public filter lists.",
    "Fraudulent websites" to "Android System WebView checks addresses with Google Safe Browsing.",
    "Private Browsing" to "Private tabs keep their own cookies and storage, which are wiped when the last one closes."
)

@Composable
private fun Info(parts: List<Pair<String, String>>) {
    val colors = SafariTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        parts.forEach { (title, text) ->
            IosInsetGroup(header = title) {
                Text(text, style = SafariTypography.subheadline, color = colors.label, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

// --- Export ---

@Composable
private fun ExportPage(controller: SafariController) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var withPasswords by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val state = controller.persistedState
        val passwords = if (withPasswords) controller.exportablePasswords() else null
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = SafariExchange.zip(state, passwords)
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                }.isSuccess
            }
            controller.showToast(if (saved) "Export saved" else "The export couldn't be saved")
        }
    }
    IosInsetGroup(
        footer = if (withPasswords) "Passwords are written as plain text. Anyone with the file can read them."
        else "Bookmarks, Reading List and history, in files other browsers can read."
    ) {
        IosRow(title = "Include Passwords", trailing = {
            IosToggleSwitch(withPasswords, { v ->
                if (!v) withPasswords = false
                else controller.confirmIdentity { if (it) withPasswords = true }
            })
        })
        IosDivider()
        ActionRow("Save Export File") { save.launch("Safari Export.zip") }
    }
}

// --- Profiles ---

@Composable
private fun ProfilePage(controller: SafariController, id: String?, onDone: () -> Unit) {
    val state = controller.persistedState
    val existing = id?.let { wanted -> Profiles.all(state).firstOrNull { it.id == wanted } }
    if (id != null && existing == null) return
    var name by remember(id) { mutableStateOf(existing?.name.orEmpty()) }
    var color by remember(id) { mutableStateOf(existing?.color ?: (Profiles.all(state).size.coerceAtLeast(1) % PROFILE_COLORS.size)) }
    var folder by remember(id) { mutableStateOf(existing?.favoritesFolderId ?: BookmarkItem.FAVORITES_FOLDER_ID) }
    var confirming by remember(id) { mutableStateOf(false) }
    var avatar by remember(id) {
        mutableStateOf(
            if (existing != null) profilePicture(existing.avatar, existing.id).key
            else {
                // A new profile starts on an animal nobody is wearing yet.
                val worn = Profiles.all(state).map { profilePicture(it.avatar, it.id).key }.toSet()
                PROFILE_PICTURES.drop(1).firstOrNull { it.key !in worn }?.key ?: PROFILE_PICTURES[1].key
            }
        )
    }
    val picture = profilePicture(avatar, id)

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ProfileAvatar(picture, color, 112.dp, picture.label)
        }
        IosInsetGroup {
            Field("Name", name, { name = it })
            IosDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PROFILE_COLORS.indices.forEach { i ->
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(profileColor(i)).clickable { color = i },
                        contentAlignment = Alignment.Center
                    ) {
                        if (i == color) SafariGlyph(SafariIcon.Check, Color.White, size = 16.dp, strokeWidth = 2.6f)
                    }
                }
            }
        }
        IosInsetGroup(header = "Picture") {
            ProfilePicturePicker(picture, color) { avatar = it.key }
        }
        IosInsetGroup(header = "Favorites Folder") {
            state.bookmarkFolders.filterNot { it.id.startsWith(BookmarkItem.GROUP_PREFIX) }.forEachIndexed { i, f ->
                if (i > 0) IosDivider()
                CheckRow(f.name, folder == f.id) { folder = f.id }
            }
        }
        IosInsetGroup {
            if (existing == null) {
                ActionRow("Create Profile", enabled = name.isNotBlank()) {
                    controller.createProfile(name, color, folder, avatar)
                    onDone()
                }
            } else {
                ActionRow("Save", enabled = name.isNotBlank()) {
                    controller.updateProfile(Profile(existing.id, name.trim(), color, folder, avatar))
                    onDone()
                }
                if (existing.id != state.activeProfileId) {
                    IosDivider()
                    ActionRow("Switch to This Profile") { controller.switchProfile(existing.id); onDone() }
                }
                if (existing.id != Profiles.PERSONAL) {
                    IosDivider()
                    ActionRow(if (confirming) "Delete Its Tabs, History and Website Data" else "Delete Profile", destructive = true) {
                        if (!confirming) confirming = true
                        else { controller.deleteProfile(existing.id); onDone() }
                    }
                }
            }
        }
    }
}

// --- Settings for websites ---

@Composable
private fun ZoomPage(controller: SafariController) {
    val colors = SafariTheme.colors
    val percent = controller.settings.defaultZoomPercent
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup(header = "All Websites") {
            listOf(70, 80, 90, 100, 110, 125, 150, 175).let { sizes ->
                (sizes + percent).distinct().sorted().forEachIndexed { i, size ->
                    if (i > 0) IosDivider()
                    CheckRow("$size%", size == percent) { controller.updateSettings { it.copy(defaultZoomPercent = size) } }
                }
            }
        }
        SiteList(
            "Websites",
            controller.persistedState.zoomByDomain.map { it.key to "${it.value}%" },
            "No website has its own size."
        ) { controller.forgetSiteZoom(it) }
    }
}

@Composable
private fun ReaderPage(controller: SafariController) {
    val state = controller.persistedState
    val host = BrowserUtils.extractHost(controller.activeTab.url).takeIf { !controller.activeTab.isStartPage && !it.isNullOrBlank() }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup(footer = "Articles open in Reader by themselves.") {
            IosRow(title = "All Websites", trailing = {
                IosToggleSwitch(state.settings.readerAllSites, { v -> controller.updateSettings { it.copy(readerAllSites = v) } })
            })
            if (host != null && !controller.isPrivateMode) {
                IosDivider()
                IosRow(title = host, subtitle = "This website", trailing = {
                    IosToggleSwitch(controller.readsInReader(host), { v -> controller.setSiteReader(host, v) })
                })
            }
        }
        SiteList(
            "Websites",
            state.readerByDomain.map { it.key to if (it.value) "On" else "Off" },
            "No website has its own choice."
        ) { controller.setSiteReader(it, null) }
    }
}

private val ACCESS = listOf("ask" to "Ask", "deny" to "Deny", "allow" to "Allow")

@Composable
private fun PermissionPage(controller: SafariController, kind: String) {
    val settings = controller.settings
    val current = when (kind) {
        "camera" -> settings.cameraAccess
        "microphone" -> settings.microphoneAccess
        else -> settings.locationAccess
    }
    val colors = SafariTheme.colors
    var open by remember(kind) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IosInsetGroup(header = "All Websites") {
            ACCESS.forEachIndexed { i, (id, label) ->
                if (i > 0) IosDivider()
                CheckRow(label, current == id) {
                    controller.updateSettings {
                        when (kind) {
                            "camera" -> it.copy(cameraAccess = id)
                            "microphone" -> it.copy(microphoneAccess = id)
                            else -> it.copy(locationAccess = id)
                        }
                    }
                }
            }
        }
        val sites = controller.persistedState.sitePermissions.filterKeys { it.startsWith("$kind|") }
        IosInsetGroup(header = "Websites", footer = "Ask follows the choice for All Websites.") {
            if (sites.isEmpty()) IosRow(title = "No website has asked.", titleColor = colors.secondaryLabel)
            sites.entries.forEachIndexed { i, (key, value) ->
                val host = key.substringAfter('|')
                if (i > 0) IosDivider()
                IosRow(title = host, value = ACCESS.firstOrNull { it.first == value }?.second, showChevron = true,
                    onClick = { open = if (open == host) "" else host })
                if (open == host) ACCESS.forEach { (id, label) ->
                    IosDivider(startIndent = 32.dp)
                    CheckRow("    $label", value == id) { controller.setSitePermission(kind, host, id); open = "" }
                }
            }
        }
    }
}

// --- Default browser ---

private fun holdsBrowserRole(context: Context): Boolean = Build.VERSION.SDK_INT >= 29 &&
    context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_BROWSER) == true

/** Whether Safari is the phone's browser, and a way to ask Android to make it so. */
@Composable
internal fun rememberDefaultBrowser(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    var held by remember { mutableStateOf(holdsBrowserRole(context)) }
    val screen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        held = holdsBrowserRole(context)
    }
    fun openSettings() {
        runCatching { screen.launch(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        held = holdsBrowserRole(context)
        // Android stops showing the question after it has been refused, and answers at once
        if (result.resultCode != Activity.RESULT_OK && !held) openSettings()
    }
    return held to {
        val roles = if (Build.VERSION.SDK_INT >= 29) context.getSystemService(RoleManager::class.java) else null
        if (!held && Build.VERSION.SDK_INT >= 29 && roles?.isRoleAvailable(RoleManager.ROLE_BROWSER) == true) {
            ask.launch(roles.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
        } else openSettings()
    }
}

/** "Default Browser App": asks Android to make Safari the browser, or opens its default apps screen. */
@Composable
internal fun DefaultBrowserGroup() {
    val (held, request) = rememberDefaultBrowser()
    IosInsetGroup {
        IosRow(title = "Default Browser App", value = if (held) "Safari" else "Not Safari", showChevron = true, onClick = request)
    }
}
