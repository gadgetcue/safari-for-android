package com.ios.safari.ui.sheets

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
    backupGroup: @Composable () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var showEnginePicker by remember { mutableStateOf(false) }
    var showClosePolicyPicker by remember { mutableStateOf(false) }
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

    val list = rememberLazyListState()
    SheetFrame(
        title = "${BuildConfig.APP_NAME} Settings",
        scrolled = list.canScrollBackward,
        button = { place ->
            SheetIconButton(SafariIcon.Check, "Done", place, prominent = true, onClick = onDismiss)
        }
    ) { behind, top ->
        LazyColumn(
            state = list,
            modifier = behind,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header card, as iOS shows at the top of a settings page
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground).padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SafariCompassLogo(size = 60.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("${BuildConfig.APP_NAME} by @gadgetcue", style = SafariTypography.title3, color = colors.label)
                }
            }

            // Search
            item {
                IosInsetGroup(header = "Search") {
                    IosRow(
                        title = "Search Engine",
                        value = settings.searchEngine.displayName,
                        showChevron = true,
                        onClick = { showEnginePicker = !showEnginePicker }
                    )
                    if (showEnginePicker) {
                        SearchEngine.entries.forEach { engine ->
                            IosDivider(startIndent = 32.dp)
                            IosRow(
                                title = engine.displayName,
                                trailing = if (settings.searchEngine == engine) {
                                    { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                                } else null,
                                onClick = {
                                    onUpdateSettings { it.copy(searchEngine = engine) }
                                    showEnginePicker = false
                                }
                            )
                        }
                    }
                    IosDivider(startIndent = 32.dp)
                    IosRow(
                        title = "Search Engine Suggestions",
                        trailing = {
                            IosToggleSwitch(settings.searchSuggestions, { v -> onUpdateSettings { it.copy(searchSuggestions = v) } })
                        }
                    )
                }
            }

            // General
            item {
                IosInsetGroup(header = "General") {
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
                    IosDivider()
                    IosRow(
                        title = "Passwords",
                        subtitle = "Encrypted on this phone",
                        onClick = onOpenPasswords
                    )
                    IosDivider()
                    IosRow(
                        title = "Block Pop-ups",
                        trailing = { IosToggleSwitch(settings.blockPopups, { v -> onUpdateSettings { it.copy(blockPopups = v) } }) }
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

            // Tabs
            item {
                IosInsetGroup(
                    header = "Tabs",
                    footer = "Choose where the bar and tabs sit."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TabLayoutOption(
                            label = "Compact",
                            mode = "compact",
                            selected = settings.tabBarPosition == "compact",
                            onClick = { onUpdateSettings { it.copy(tabBarPosition = "compact") } },
                            modifier = Modifier.weight(1f)
                        )
                        TabLayoutOption(
                            label = "Bottom",
                            mode = "bottom",
                            selected = settings.tabBarPosition == "bottom",
                            onClick = { onUpdateSettings { it.copy(tabBarPosition = "bottom") } },
                            modifier = Modifier.weight(1f)
                        )
                        TabLayoutOption(
                            label = "Top",
                            mode = "top",
                            selected = settings.tabBarPosition == "top",
                            onClick = { onUpdateSettings { it.copy(tabBarPosition = "top") } },
                            modifier = Modifier.weight(1f)
                        )
                        TabLayoutOption(
                            label = "Vertical",
                            mode = "vertical",
                            selected = settings.tabBarPosition == "vertical",
                            onClick = { onUpdateSettings { it.copy(tabBarPosition = "vertical") } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IosDivider()
                    IosRow(
                        title = "Allow Website Tinting",
                        trailing = { IosToggleSwitch(settings.websiteTinting, { v -> onUpdateSettings { it.copy(websiteTinting = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Compact Pill on Scroll",
                        trailing = { IosToggleSwitch(settings.compactOnScroll, { v -> onUpdateSettings { it.copy(compactOnScroll = v) } }) }
                    )
                    IosDivider()
                    val policyLabel = when (settings.closeTabsPolicy) {
                        "day" -> "After One Day"
                        "week" -> "After One Week"
                        "month" -> "After One Month"
                        else -> "Manually"
                    }
                    IosRow(
                        title = "Close Tabs",
                        value = policyLabel,
                        showChevron = true,
                        onClick = { showClosePolicyPicker = !showClosePolicyPicker }
                    )
                    if (showClosePolicyPicker) {
                        listOf("manual" to "Manually", "day" to "After One Day", "week" to "After One Week", "month" to "After One Month").forEach { (id, label) ->
                            IosDivider(startIndent = 32.dp)
                            IosRow(
                                title = label,
                                trailing = if (settings.closeTabsPolicy == id) {
                                    { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                                } else null,
                                onClick = {
                                    onUpdateSettings { it.copy(closeTabsPolicy = id) }
                                    showClosePolicyPicker = false
                                }
                            )
                        }
                    }
                }
            }

            // Appearance
            item {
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

            item {
                IosInsetGroup(header = "App Icon", footer = "Home Screen may take a moment.") {
                    AppIconPicker()
                }
            }

            item { WidgetSettingsGroup() }

            // Privacy & Security
            item {
                IosInsetGroup(header = "Privacy & Security") {
                    IosRow(
                        title = "Prevent Cross-Site Tracking",
                        trailing = { IosToggleSwitch(settings.preventCrossSiteTracking, { v -> onUpdateSettings { it.copy(preventCrossSiteTracking = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Fix Sign-In and Captchas",
                        subtitle = "Act as Chrome, allow cookies",
                        trailing = { IosToggleSwitch(settings.fixSignIn, { v -> onUpdateSettings { it.copy(fixSignIn = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Block All Cookies",
                        trailing = { IosToggleSwitch(settings.blockAllCookies, { v -> onUpdateSettings { it.copy(blockAllCookies = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Upgrade HTTP to HTTPS",
                        subtitle = "Addresses you type",
                        trailing = { IosToggleSwitch(settings.httpsUpgrade, { v -> onUpdateSettings { it.copy(httpsUpgrade = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Lock Private Browsing",
                        subtitle = "Fingerprint / Face Unlock",
                        trailing = { IosToggleSwitch(settings.requireBiometricForPrivate, { v -> onUpdateSettings { it.copy(requireBiometricForPrivate = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Privacy & Ad Blocker Report",
                        showChevron = true,
                        onClick = onOpenPrivacyReport
                    )
                    IosDivider()
                    IosRow(
                        title = "Clear History and Website Data",
                        titleColor = colors.destructive,
                        onClick = onOpenClearHistory
                    )
                }
            }

            item { VpnSettingsGroup(onOpenLink) }

            // Content Blockers
            item {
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
            }

            // Settings for Websites
            item {
                IosInsetGroup(header = "Settings for Websites") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Default Page Zoom", style = SafariTypography.body, color = colors.label)
                        Row(
                            modifier = Modifier.clip(CircleShape).background(colors.pillBackground),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("-", fontSize = 18.sp, color = colors.label, modifier = Modifier.clickable { onUpdateSettings { it.copy(defaultZoomPercent = (it.defaultZoomPercent - 10).coerceAtLeast(70)) } }.padding(horizontal = 14.dp, vertical = 4.dp))
                            Text("${settings.defaultZoomPercent}%", style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.label, modifier = Modifier.padding(horizontal = 6.dp))
                            Text("+", fontSize = 18.sp, color = colors.label, modifier = Modifier.clickable { onUpdateSettings { it.copy(defaultZoomPercent = (it.defaultZoomPercent + 10).coerceAtMost(180)) } }.padding(horizontal = 14.dp, vertical = 4.dp))
                        }
                    }
                    IosDivider()
                    IosRow(
                        title = "Request Desktop Website",
                        subtitle = "All Websites",
                        trailing = { IosToggleSwitch(settings.defaultDesktopMode, { v -> onUpdateSettings { it.copy(defaultDesktopMode = v) } }) }
                    )
                    IosDivider()
                    IosRow(
                        title = "Adaptive Dark Mode",
                        subtitle = "Darken light websites",
                        trailing = { IosToggleSwitch(settings.adaptiveDarkMode, { v -> onUpdateSettings { it.copy(adaptiveDarkMode = v) } }) }
                    )
                }
            }

            // Advanced
            item {
                IosInsetGroup(header = "Advanced") {
                    IosRow(
                        title = "JavaScript",
                        trailing = { IosToggleSwitch(settings.javaScriptEnabled, { v -> onUpdateSettings { it.copy(javaScriptEnabled = v) } }) }
                    )
                }
            }
            item { backupGroup() }

            // About
            item {
                IosInsetGroup(
                    header = "About",
                    footer = if (BuildConfig.PLAY) null else "Unofficial. Not affiliated with Apple."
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
                    if (BuildConfig.PLAY) {
                        IosDivider()
                        IosRow(
                            title = "Privacy Policy",
                            showChevron = true,
                            onClick = { onOpenLink("https://gadgetcue.in/modernbrowser-privacy.html") }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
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
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(104.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.pillBackground)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) colors.accent else colors.glassBorder,
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(6.dp)
        ) {
            val activeTint = if (selected) colors.accent else colors.tertiaryLabel
            when (mode) {
                "compact" -> {
                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(11.dp).clip(CircleShape).background(activeTint))
                        Box(Modifier.weight(1f).height(11.dp).clip(CircleShape).background(activeTint))
                        Box(Modifier.size(11.dp).clip(CircleShape).background(activeTint))
                    }
                }
                "bottom" -> {
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().height(11.dp).clip(CircleShape).background(activeTint))
                        Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                    }
                }
                "top" -> {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(11.dp).clip(CircleShape).background(activeTint))
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(9.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                }
                "vertical" -> {
                    Box(Modifier.align(Alignment.CenterStart).width(12.dp).height(76.dp).clip(RoundedCornerShape(6.dp)).background(activeTint))
                    Box(Modifier.align(Alignment.BottomEnd).width(34.dp).height(9.dp).clip(CircleShape).background(activeTint.copy(alpha = 0.65f)))
                }
            }
        }
        Text(
            text = label,
            style = SafariTypography.caption.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) colors.accent else colors.label,
            maxLines = 1
        )
    }
}
