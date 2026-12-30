package com.ios.safari.ui

import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.ios.safari.ui.components.topBlur
import com.ios.safari.ui.components.dropFrom
import com.ios.safari.ui.components.dropRows
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import com.ios.safari.ui.components.backdropBlur
import com.ios.safari.ui.components.liquidPopup
import com.ios.safari.ui.components.backdropSource
import com.ios.safari.ui.components.tabWindow
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.asImageBitmap
import com.ios.safari.ui.components.popupGlass
import android.view.ViewGroup
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.drawBehind
import dev.liquiddroid.portable.runeSource
import androidx.compose.foundation.layout.offset
import com.ios.safari.data.TabItem
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.ContextMenuTarget
import com.ios.safari.data.DownloadItem
import com.ios.safari.engine.SafariController
import com.ios.safari.engine.SafariSheet
import com.ios.safari.ui.components.BottomNavigationGlassPill
import com.ios.safari.ui.components.DistractionControlBar
import com.ios.safari.ui.components.FindOnPageBar
import com.ios.safari.ui.components.IosAlertDialog
import com.ios.safari.ui.components.IosBottomSheetOverlay
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.LiquidGlassSurface
import com.ios.safari.ui.components.SafariAddressChrome
import com.ios.safari.ui.components.SafariOmniboxOverlay
import com.ios.safari.ui.components.VerticalTabsRail
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.screens.ReaderModeView
import com.ios.safari.ui.screens.SafariHomeHub
import com.ios.safari.ui.screens.TabOverviewScreen
import com.ios.safari.ui.sheets.BookmarkEditorSheetContent
import com.ios.safari.ui.sheets.BookmarksSheetContent
import com.ios.safari.ui.sheets.ClearHistorySheetContent
import com.ios.safari.ui.sheets.CustomizeStartPageSheetContent
import com.ios.safari.ui.screens.PrivateLockedContent
import com.ios.safari.ui.sheets.DownloadsSheetContent
import com.ios.safari.ui.sheets.FloatingPageMenuPopover
import com.ios.safari.ui.sheets.HistoryStackSheetContent
import com.ios.safari.ui.sheets.PageMenuSheetContent
import com.ios.safari.ui.sheets.PrivacyReportSheetContent
import com.ios.safari.ui.sheets.QrCodeSheetContent
import com.ios.safari.ui.sheets.ReaderOptionsSheetContent
import com.ios.safari.ui.sheets.SafariSettingsSheetContent
import com.ios.safari.ui.sheets.ShareSheetContent
import com.ios.safari.ui.sheets.SslInfoSheetContent
import com.ios.safari.ui.sheets.TabGroupsSheetContent
import com.ios.safari.ui.theme.ProvideSafariTheme
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.popupTint
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SafariBrowserApp(
    controller: SafariController,
    toastMessage: String?,
    onClearToast: () -> Unit,
    onVoiceSearch: () -> Unit,
    onPictureInPicture: () -> Unit = {},
    onAddToHomeScreen: (title: String, url: String, icon: android.graphics.Bitmap, asWebApp: Boolean) -> Unit,
    onOpenExternal: (url: String) -> Unit,
    onShareDownload: (DownloadItem) -> Unit = {},
    onShowDownloads: () -> Unit = {},
    onOpenDownload: (DownloadItem) -> Unit,
    onStatusBarDarkIcons: (Boolean) -> Unit
) {
    val state = controller.persistedState
    val settings = state.settings
    val activeTab = controller.activeTab
    val liveState = controller.webViewManager.liveStates[activeTab.id]
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    ProvideSafariTheme(
        appearanceMode = settings.appearanceMode,
        isPrivate = controller.isPrivateMode,
        liquidGlassTint = settings.liquidGlassTint,
        siteThemeColor = null,
        websiteTinting = settings.websiteTinting
    ) {
        val colors = SafariTheme.colors
    // Every list bounces past its ends as on iOS
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalOverscrollFactory provides com.ios.safari.ui.components.RubberBandFactory
    ) {
    var addingToHome by remember { mutableStateOf<Pair<String, String>?>(null) }
    var listening by remember { mutableStateOf(false) }
    val startVoice = {
        controller.isEditingAddress = false
        listening = true
    }
    LaunchedEffect(controller.voiceRequested) {
        if (controller.voiceRequested) {
            controller.voiceRequested = false
            startVoice()
        }
    }
    val tabsMenu = com.ios.safari.ui.components.TabsMenuModel(
        groups = state.tabGroups,
        activeGroupId = state.activeGroupId,
        isPrivate = controller.isPrivateMode,
        tabCount = controller.visibleTabs.size,
        defaultTabCount = state.tabs.count { !it.isPrivate && it.groupId == TabItem.DEFAULT_GROUP_ID },
        onSelectGroup = { controller.selectTabGroup(it) },
        onPrivate = { controller.switchToPrivateMode(true) },
        onCloseAll = { controller.closeAllVisibleTabs() },
        onCloseThis = { controller.closeTab(controller.activeTab.id) },
        onMoveToGroup = { controller.moveTabToGroup(controller.activeTab.id, it) },
        onNewGroup = { controller.createGroupWithTab(it, controller.activeTab.id) },
        onNewPrivateTab = { controller.openNewTab(isPrivate = true) },
        onNewTab = { controller.openNewTab() }
    )
    val (reveal, revealing) = com.ios.safari.ui.components.rememberReveal()
    var downloadButton by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    // A new tab's page rises into place
    val knownTabs = remember { state.tabs.mapTo(HashSet()) { it.id } }
    val tabRise = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(controller.activeTab.id) {
        if (knownTabs.add(controller.activeTab.id) && !controller.showTabOverview) {
            tabRise.snapTo(1f)
            tabRise.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 300f))
        }
    }
    val downloadClipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        val besideSidebar = settings.landscapeSidebarEnabled && settings.landscapeSidebar != "hidden" &&
            // A bottom bar has the page under it, so it takes the page's own colour; so does the strip
            // left above a page that is scrolled down
            settings.tabBarPosition != "bottom" &&
            !controller.isBarCompacted &&
            androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        // The page's own colour, which the status bar and toolbar take on
        val pageColor = controller.activeTab
            .takeIf { settings.websiteTinting && !it.isStartPage && !controller.isPrivateMode }
            ?.let { BrowserUtils.parseHexColor(it.themeColorHex) }
            // Beside the sidebar, as on iPad, the bar is the appearance's own glass with only some of
            // the page showing through, so the clock reads over the sidebar and the page alike
            ?.let { page -> if (!besideSidebar) page else lerp(page, padGlass(colors.isDark), if (colors.isDark) 0.7f else 0.75f) }
        val pageColorShown = pageColor != null && !controller.showTabOverview && !controller.isEditingAddress &&
            controller.readerArticle == null
        val barColor by androidx.compose.animation.animateColorAsState(
            if (pageColorShown) pageColor!! else (pageColor ?: colors.groupedBackground).copy(alpha = 0f),
            androidx.compose.animation.core.tween(350),
            label = "pageColor"
        )
        // A colour or picture on the Start Page decides whether it is dressed dark or light
        val startTone = com.ios.safari.ui.components.wallpaperTone(settings.startPage.wallpaperId, colors.isDark)
            .takeIf { activeTab.isStartPage && !controller.isPrivateMode && controller.homeSegment == 0 }
        // A downloaded picture can be dark just where the clock is, whatever it was labelled
        val context = androidx.compose.ui.platform.LocalContext.current
        val screen = com.ios.safari.ui.theme.screenConfiguration()
        val wallpaper = settings.startPage.wallpaperId
        val clockOnDark by androidx.compose.runtime.produceState(false, wallpaper, screen.orientation) {
            value = withContext(Dispatchers.IO) {
                val file = com.ios.safari.engine.WebWallpapers.file(context, wallpaper) ?: return@withContext false
                val small = android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 }
                val image = android.graphics.BitmapFactory.decodeFile(file.path, small) ?: return@withContext false
                val aspect = screen.screenWidthDp.toFloat() / screen.screenHeightDp.coerceAtLeast(1)
                com.ios.safari.ui.components.darkBehindClock(image.width, image.height, aspect) { x, y -> image.getPixel(x, y) }
            }
        }
        val darkStatusIcons = when {
            !settings.onboardingDone -> !colors.isDark
            pageColorShown -> pageColor!!.luminance() >= 0.45f
            // A light-labelled picture leaves the page light, but the clock goes by the picture itself
            activeTab.isStartPage && clockOnDark && !controller.isPrivateMode && controller.homeSegment == 0 &&
                !controller.showTabOverview && !controller.isEditingAddress -> false
            startTone != null && !controller.showTabOverview && !controller.isEditingAddress -> !startTone
            else -> !colors.isDark
        }
        LaunchedEffect(colors.isDark) { controller.webViewManager.applyColorScheme() }
        // Said again when the phone turns light or dark: the activity lives through that, and the
        // system may put the clock back to the theme's colour although ours has not changed
        LaunchedEffect(darkStatusIcons, screen.uiMode) {
            onStatusBarDarkIcons(darkStatusIcons)
            kotlinx.coroutines.delay(500)
            onStatusBarDarkIcons(darkStatusIcons)
        }

        // Auto-dismiss Undo Close Tab banner after 4.5s
        LaunchedEffect(controller.showUndoCloseBanner, controller.lastClosedTab?.id) {
            if (controller.showUndoCloseBanner) {
                delay(4500)
                controller.showUndoCloseBanner = false
            }
        }

        // Auto-dismiss toast after 2.6s
        LaunchedEffect(toastMessage) {
            if (toastMessage != null) {
                delay(2600)
                onClearToast()
            }
        }

        var customizeFromSettings by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

        // Live debounced search suggestions
        LaunchedEffect(controller.addressDraft, controller.isEditingAddress, settings.searchSuggestions) {
            // Nothing typed in Private Browsing is sent for suggestions
            if (!controller.isEditingAddress || !settings.searchSuggestions || controller.isPrivateMode) {
                controller.suggestions.clear()
                return@LaunchedEffect
            }
            val q = controller.addressDraft.trim()
            if (q.length < 2 || q == controller.activeTab.url || controller.isPrivateMode) {
                controller.suggestions.clear()
                return@LaunchedEffect
            }
            delay(180)
            val results = BrowserUtils.fetchSearchSuggestions(q, settings.searchEngine)
            controller.suggestions.clear()
            controller.suggestions.addAll(results)
        }

        // A page opened out of Settings goes back to Settings, not all the way out
        var withinSettings by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        LaunchedEffect(controller.activeSheet) {
            if (controller.activeSheet == SafariSheet.NONE) com.ios.safari.ui.sheets.SettingsPlace.clear()
            if (controller.activeSheet == SafariSheet.NONE || controller.activeSheet == SafariSheet.SETTINGS) withinSettings = false
        }

        // Smart Android back navigation
        val activity = androidx.compose.ui.platform.LocalView.current.context as? android.app.Activity
        BackHandler(enabled = true) {
            when {
                controller.isPrivateLocked -> controller.switchToPrivateMode(false)
                controller.contextMenuTarget != null -> controller.contextMenuTarget = null
                controller.jsDialog != null -> {
                    controller.jsDialog?.onCancel?.invoke()
                    controller.jsDialog = null
                }
                controller.activeSheet != SafariSheet.NONE ->
                    controller.activeSheet = if (withinSettings && controller.activeSheet != SafariSheet.SETTINGS) SafariSheet.SETTINGS else SafariSheet.NONE
                controller.isEditingAddress -> controller.isEditingAddress = false
                controller.isFindingOnPage -> controller.closeFindOnPage()
                controller.isDistractionMode -> controller.exitDistractionControl()
                controller.showTabOverview -> controller.showTabOverview = false
                controller.readerArticle != null -> controller.exitReaderMode()
                !activeTab.isStartPage -> controller.goBack()
                // Nothing left to go back from: leave the app, as Back does everywhere on Android
                else -> activity?.moveTaskToBack(true)
            }
        }

        // Landscape is laid out as Safari on iPad, whatever the toolbar setting says
        val configuration = com.ios.safari.ui.theme.screenConfiguration()
        val landscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val layoutMode = if (landscape) "ipad" else settings.tabBarPosition
        // On its side the Tab Bar setting still counts: Bottom keeps the toolbar at the bottom
        val barAtBottom = landscape && settings.tabBarPosition == "bottom"
        val sideTabs = settings.tabBarPosition == "vertical" && settings.landscapeSidebarEnabled
        // Searching in landscape opens a panel over the page, unless the Tab Bar is kept at the bottom
        val panelSearch = layoutMode == "ipad" && !barAtBottom
        // The iPad style upright: its sidebar comes out over the page and is put away again
        var uprightSidebar by remember { mutableStateOf(false) }
        val upright = layoutMode == "ipad" && !landscape
        if (!upright) uprightSidebar = false
        val isTopLayout = layoutMode == "top" || (layoutMode == "ipad" && !barAtBottom)
        // The sidebar takes the place of the row of tabs, and everything else makes room beside it
        val sidebar = if (landscape && settings.landscapeSidebarEnabled) settings.landscapeSidebar else "hidden"
        val sidebarShown = sidebar != "hidden"
        val sidebarTarget = com.ios.safari.ui.components.sidebarWidth(sidebar)
        val beside by androidx.compose.animation.core.animateDpAsState(
            sidebarTarget, com.ios.safari.ui.components.sidebarSpring(), label = "beside"
        )
        // Everything slides with the sidebar
        val sidebarWidth = beside.coerceAtLeast(0.dp)
        // A web page lays out again at every width, which stutters. While the sidebar moves it is only
        // slid along, kept at the wider of its two widths so that nothing blank shows beside it
        var settledPad by remember { androidx.compose.runtime.mutableStateOf(sidebarTarget) }
        val sidebarMoving = beside != sidebarTarget
        val webPad = if (sidebarMoving) minOf(settledPad, sidebarTarget) else sidebarTarget
        if (!sidebarMoving) androidx.compose.runtime.SideEffect { settledPad = sidebarTarget }
        // With Compact chosen the tabs sit in the toolbar itself, as iPad's Compact Tab Bar
        val compactBar = layoutMode == "ipad" && (!landscape || settings.landscapeTabBar) && settings.tabBarPosition == "compact" && !sidebarShown && controller.visibleTabs.size > 1
        // With Vertical the tabs are in the sidebar, never in a row
        val tabStrip = layoutMode == "ipad" && (!landscape || settings.landscapeTabBar) && controller.visibleTabs.size > 1 && !compactBar && !sideTabs &&
            // With the separate tab bar chosen, it stays when the sidebar is out, as on iPad
            (!sidebarShown || settings.tabBarPosition == "top" || settings.tabBarPosition == "ipad")
        fun setSidebar(value: String) = controller.updateSettings { it.copy(landscapeSidebar = value) }
        // A phone on its side gives the clock's strip to the page, as iPhone does
        com.ios.safari.ui.components.HideStatusBar(landscape && configuration.smallestScreenWidthDp < 600)
        // Room the page leaves for a bar above it
        val topBar = if (tabStrip) com.ios.safari.ui.components.PAD_BAR + com.ios.safari.ui.components.PAD_TABS
            else com.ios.safari.ui.components.PAD_BAR
        val isVerticalLayout = layoutMode == "vertical"
        val railPad = if (com.ios.safari.ui.theme.screenConfiguration().screenWidthDp >= 600) 206.dp else 66.dp
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val startPad = if (isVerticalLayout) railPad else sidebarWidth
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val favorites = remember(state.bookmarks, settings.startFavoritesFolder) {
            com.ios.safari.data.startFavorites(state.bookmarks, settings.startFavoritesFolder)
        }
        val favoritesBar = settings.showFavoritesBar && favorites.isNotEmpty() && !activeTab.isStartPage &&
            !activeTab.isReaderMode
        // At the bottom the Favorites Bar floats above the toolbar, over the page as the toolbar does
        val favoritesBelow = settings.favoritesBarPosition == "bottom"
        // Room the page leaves for what is above it
        val pageTop = (if (isTopLayout) topBar else 0.dp) + (if (favoritesBar && !favoritesBelow) com.ios.safari.ui.components.FAVORITES_BAR else 0.dp)
        val topChromePad = if (isTopLayout) topBar + 2.dp else 0.dp
        val bottomChromePad = when (layoutMode) {
            "bottom" -> 124.dp + navBarBottom
            "top" -> 72.dp + navBarBottom
            "ipad" -> (if (barAtBottom) topBar else 12.dp) + navBarBottom
            else -> 82.dp + navBarBottom
        }

        val webBackdrop = dev.liquiddroid.portable.rememberRuneBackdrop()
        // Only the web page is recorded, and every piece of glass sits beside it, never inside:
        // glass drawn into its own source crashes with "Recording currently in progress".
        val glassSource = if (!activeTab.isStartPage && !activeTab.isReaderMode && settings.glassBlurEnabled &&
            android.os.Build.VERSION.SDK_INT >= 31
        ) webBackdrop else null

        val popupOpen = controller.activeSheet != SafariSheet.NONE || controller.contextMenuTarget != null ||
            controller.jsDialog != null || com.ios.safari.ui.components.OpenMenus.count.intValue > 0
        val backdrop = com.ios.safari.ui.components.rememberBackdrop(settings.frostedPopups, popupOpen)
        val pageCovered = popupOpen || controller.showTabOverview || controller.isEditingAddress ||
            activeTab.isStartPage || activeTab.isReaderMode
        androidx.compose.runtime.SideEffect { controller.webViewManager.pageCovered = pageCovered }

        // The start page is drawn by Compose, which is not the recorded web page, so bars blur it this way
        val chrome = com.ios.safari.ui.components.rememberBackdrop(settings.glassBlurEnabled && (activeTab.isStartPage || activeTab.isReaderMode), true)

        val tabWindow = remember { com.ios.safari.ui.components.TabWindow() }
        val flying = tabWindow.tab != null
        // A Start Page is pictured as it leaves for its card
        val startLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
        LaunchedEffect(controller.showTabOverview) {
            val tab = controller.activeTab
            if (!controller.showTabOverview || !tab.isStartPage || landscape || controller.homeSegment != 0) return@LaunchedEffect
            val cut = tabWindow.inset.toInt()
            val dark = colors.isDark
            runCatching {
                val full = startLayer.toImageBitmap().asAndroidBitmap()
                withContext(Dispatchers.Default) {
                    val soft = full.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                    val top = cut.coerceIn(0, soft.height - 1)
                    val page = android.graphics.Bitmap.createBitmap(soft, 0, top, soft.width, soft.height - top)
                    android.graphics.Bitmap.createScaledBitmap(page, page.width / 2, page.height / 2, true)
                }
            }.onSuccess { controller.webViewManager.startShots[tab.id] = dark to it }
        }
        // The window's own bars stay until the overview has arrived, so they fly with it
        val covered = controller.showTabOverview && tabWindow.settled
        var windowSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
        tabWindow.inset = if (landscape || isVerticalLayout) 0f
            else WindowInsets.statusBars.getTop(androidx.compose.ui.platform.LocalDensity.current).toFloat()

        // Swiping up on the bar picks the page up: it shrinks under the finger, the grid behind it
        fun liftWindow(drag: androidx.compose.ui.geometry.Offset) {
            val (w, h) = windowSize
            if (w <= 0f) return
            if (!tabWindow.holding) {
                if (!activeTab.isStartPage) controller.webViewManager.captureThumbnail(activeTab.id)
                tabWindow.holding = true
                tabWindow.settled = false
                tabWindow.tab = activeTab.id
                scope.launch { tabWindow.zoom.snapTo(1f) }
                controller.showTabOverview = true
            }
            val scale = (1f + drag.y / h * 1.1f).coerceIn(0.45f, 1f)
            val bottom = h + drag.y.coerceAtMost(0f) * 0.7f
            val left = w / 2f + drag.x - scale * w / 2f
            tabWindow.held = androidx.compose.ui.geometry.Rect(left, bottom - scale * h, left + scale * w, bottom)
        }
        fun dropWindow(up: Boolean) {
            if (!tabWindow.holding) return
            tabWindow.holding = false
            if (up) return
            // Let go low down: the page goes back to the whole screen
            controller.showTabOverview = false
            val from = tabWindow.held ?: return
            val full = androidx.compose.ui.geometry.Rect(0f, 0f, windowSize.width, windowSize.height)
            scope.launch {
                androidx.compose.animation.core.animate(
                    0f, 1f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 400f)
                ) { p, _ -> tabWindow.held = androidx.compose.ui.geometry.lerp(from, full, p) }
                tabWindow.held = null
                tabWindow.tab = null
            }
        }

        androidx.compose.runtime.CompositionLocalProvider(
            com.ios.safari.ui.components.LocalBackdrop provides backdrop,
            com.ios.safari.ui.components.LocalGlassSource provides glassSource,
            com.ios.safari.ui.components.LocalFavoritesFolder provides settings.startFavoritesFolder,
            com.ios.safari.ui.components.LocalBookmarkActions provides com.ios.safari.ui.components.BookmarkActions(
                edit = { controller.editingBookmark = it; controller.activeSheet = SafariSheet.EDIT_FAVORITE },
                move = controller::moveBookmark,
                delete = controller::deleteBookmark,
                renameFolder = { controller.renamingFolder = it },
                moveFolder = controller::moveBookmarkFolder
            ),
            com.ios.safari.ui.components.LocalOverWebPage provides (!activeTab.isStartPage && !activeTab.isReaderMode),
            com.ios.safari.ui.components.LocalFrostedGlass provides (settings.glassStyle == "frosted"),
            com.ios.safari.ui.components.LocalGlasmioGlass provides (settings.glassStyle == "glasmio")
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            // Everything under the pop-ups; each pop-up blurs only the part it covers
            // The flying window is inside this Box, so this is what has to come above the overview
            Box(Modifier.fillMaxSize().zIndex(if (flying) 1f else 0f).backdropSource(backdrop)) {
            androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.components.LocalEnclosingBackdrop provides backdrop) {
            // Swiping the address bar drags the page sideways with the next tab beside it, as in iOS
            val tabSwipe = remember { androidx.compose.animation.core.Animatable(0f) }
            val tabGapPx = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }
            var pageWidthPx by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
            fun neighbour(next: Boolean): TabItem? {
                val list = controller.visibleTabs
                val at = list.indexOfFirst { it.id == activeTab.id }
                return list.getOrNull(if (next) at + 1 else at - 1)
            }
            fun dragTabs(distance: Float) {
                if (tabSwipe.value == 0f && !activeTab.isStartPage) controller.webViewManager.captureThumbnail(activeTab.id)
                // Nothing before the first tab, so it only gives a little
                val resisted = if (distance > 0 && neighbour(false) == null) distance * 0.25f else distance
                scope.launch { tabSwipe.snapTo(resisted) }
            }
            fun releaseTabs(distance: Float) {
                val next = distance < 0
                val commit = kotlin.math.abs(distance) > pageWidthPx * 0.22f && (next || neighbour(false) != null)
                scope.launch {
                    if (commit) {
                        val end = (pageWidthPx + tabGapPx) * if (next) -1f else 1f
                        tabSwipe.animateTo(end, androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 320f))
                        controller.switchAdjacentTab(next)
                        kotlinx.coroutines.delay(60)
                        tabSwipe.snapTo(0f)
                    } else {
                        tabSwipe.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 380f))
                    }
                }
            }
            val swipeSide by remember { androidx.compose.runtime.derivedStateOf { kotlin.math.sign(tabSwipe.value) } }
            // The page, its bar and the sidebar are one window, which flies to its card and back
            Box(
                Modifier.fillMaxSize()
                    .onSizeChanged { windowSize = androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) }
                    .tabWindow(tabWindow, flying)
                    .then(if (flying) Modifier.background(colors.background) else Modifier)
            ) {
            if (swipeSide != 0f) {
                val other = neighbour(swipeSide < 0)
                com.ios.safari.ui.components.NeighbourTabPage(
                    tab = other,
                    thumbnail = other?.let { controller.webViewManager.thumbnails[it.id] },
                    modifier = Modifier.graphicsLayer {
                        translationX = tabSwipe.value - swipeSide * (pageWidthPx + tabGapPx)
                    }
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { pageWidthPx = it.width.toFloat() }
                    .graphicsLayer { translationX = tabSwipe.value }
                    .then(
                        if (!activeTab.isStartPage) Modifier else Modifier.drawWithContent {
                            startLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(startLayer)
                        }
                    )
            ) {
            // 1. Primary Content Area: Dedicated sibling View for pure Compose live blur (zero WebView flashing!)
            if (activeTab.isStartPage) {
                // Part of this composition on purpose: glass cannot sample Compose content without crashing
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = startPad)
                        .backdropSource(chrome)
                        .graphicsLayer {
                            translationY = size.height * 0.35f * tabRise.value
                            val shrink = 1f - 0.08f * tabRise.value
                            scaleX = shrink
                            scaleY = shrink
                            alpha = 1f - 0.6f * tabRise.value
                        }
                ) {
                    StartPageTheme(startTone, settings.appearanceMode, controller.isPrivateMode, settings.liquidGlassTint) {
SafariHomeHub(
                                            modifier = Modifier.topBlur(
                                                // Whatever is above the page: the bars where they are at the top, else the status bar
                                                height = statusBarTop + pageTop + (if (pageTop == 0.dp) 12.dp else 0.dp),
                                                tint = (if (SafariTheme.colors.isDark || controller.isPrivateMode || clockOnDark) Color(0xFF1C1C1E) else Color(0xFFF9F9FB)).copy(alpha = 0.55f),
                                                line = SafariTheme.colors.label.copy(alpha = 0.08f),
                                                soft = pageTop == 0.dp
                                            ),
                                            sidebarToGo = if (isVerticalLayout) 0.dp else sidebarWidth - sidebarTarget,
                                            selectedSegment = controller.homeSegment,
                                            onSelectSegment = { controller.homeSegment = it },
                                            config = state.settings.startPage,
                                            isPrivate = controller.isPrivateMode,
                                            groupName = controller.activeGroupName,
                                            tabGroups = state.tabGroups,
                                            allTabs = state.tabs,
                                            bookmarks = state.bookmarks,
                                            folders = state.bookmarkFolders,
                                            readingList = state.readingList,
                                            history = state.history,
                                            closedTabs = state.closedTabs,
                                            trackersBlocked = controller.trackersBlockedLast7Days.size,
                                            downloads = state.downloads,
                                            onOpenDownloads = { controller.activeSheet = SafariSheet.DOWNLOADS },
                                            onHideDownloads = { controller.updateStartPage { it.copy(showDownloads = false) } },
                                            faviconsByHost = controller.webViewManager.faviconsByHost,
                                            // No segment pill on the iPad's Start Page, so Favorites starts right under the bars
                                            topContentPadding = if (layoutMode == "ipad" && controller.homeSegment == 0) topChromePad - 44.dp else topChromePad,
                                            bottomContentPadding = bottomChromePad,
                                            statusBarTopPadding = statusBarTop,
                                            showTopSegmentPill = false,
                                            onOpenUrl = { controller.openUrlInActiveTab(it) },
                                            onAddFavorite = {
                                                controller.editingBookmark = BookmarkItem(title = "", url = "", isFavorite = true)
                                                controller.activeSheet = SafariSheet.ADD_BOOKMARK
                                            },
                                            onEditFavorite = { bm ->
                                                controller.editingBookmark = bm
                                                controller.activeSheet = SafariSheet.EDIT_FAVORITE
                                            },
                                            onDeleteBookmark = { controller.deleteBookmark(it) },
                                            onDeleteFolder = { controller.deleteBookmarkFolder(it) },
                                            onMoveFavorite = { id, to -> controller.moveFavorite(id, to) },
                                            onOpenInNewTab = { controller.openNewTab(it) },
                                            onToggleReadingRead = { controller.toggleReadingListRead(it) },
                                            onDeleteReadingItem = { controller.deleteReadingListItem(it) },
                                            onDeleteHistoryItem = { controller.deleteHistoryItem(it) },
                                            onOpenClearHistory = { controller.activeSheet = SafariSheet.CLEAR_HISTORY },
                                            onOpenPrivacyReport = { controller.activeSheet = SafariSheet.PRIVACY_REPORT },
                                            onSelectTabGroup = {
                                                controller.selectTabGroup(it)
                                                controller.showTabOverview = true
                                            },
                                            onRestoreClosedTab = { controller.restoreClosedTab(it) },
                                            onOpenTab = { controller.selectTab(it) },
                                            onOpenInGroup = { urls, groupId ->
                                                controller.selectTabGroup(groupId)
                                                urls.forEach { controller.openNewTab(it, false, false, groupId) }
                                                controller.showTabOverview = true
                                            },
                                            onHideTopic = { id -> controller.updateStartPage { it.copy(hiddenTopics = it.hiddenTopics + id) } },
                                            onOpenCustomize = { customizeFromSettings = false; controller.activeSheet = SafariSheet.CUSTOMIZE_START },
                                            onOpenSettings = { controller.activeSheet = SafariSheet.SETTINGS },
                                            onOpenTabGroups = { controller.activeSheet = SafariSheet.TAB_GROUPS }
                                        )
}
                }
                // Hoisted sibling Top 4-icon Liquid Glass pill so it gets REAL live scroll-reactive GPU blur!
                // iPad keeps Bookmarks, Reading List and History in its sidebar
                if (!covered && !controller.isEditingAddress && (layoutMode != "ipad" || controller.homeSegment != 0)) {
                    CompositionLocalProvider(com.ios.safari.ui.components.LocalChromeBackdrop provides chrome) {
                    StartPageTheme(startTone, settings.appearanceMode, controller.isPrivateMode, settings.liquidGlassTint) {
com.ios.safari.ui.screens.TopHomeSegmentPill(
                        selectedIndex = controller.homeSegment,
                        onSelect = { controller.homeSegment = it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(start = startPad)
                            .padding(start = 16.dp, end = 16.dp, top = topChromePad + 8.dp)
                    )
}
                    }
                }
            } else {
                // Keep live WebView mounted edge-to-edge under translucent Safari Liquid Glass chrome
                // NEVER pass WebView to LocalComposeBlurSourceView (prevents Chromium GPU flashing!)
                // Pages run full screen under the bars. One with its own bottom bar (YouTube and the like) ends
                // above them. Neither changes size while scrolling: resizing a WebView mid-scroll flashes it.
                val density = androidx.compose.ui.platform.LocalDensity.current
                val imeBottom = with(density) { WindowInsets.ime.getBottom(this).toDp() }
                val barsBottom = if (barAtBottom) topBar + navBarBottom
                    else com.ios.safari.ui.components.webBottomInset(layoutMode, navBarBottom)
                // An app-like page ends above the shrunk toolbar; its own bar is lifted further while the
                // toolbar is expanded, so it follows the toolbar down and up as in Safari
                val smallBar = com.ios.safari.ui.components.compactBarInset(if (barAtBottom) "bottom" else layoutMode, navBarBottom)
                val appPage = controller.webViewManager.hasBottomBar(activeTab.id)
                val ownBar = if (appPage) smallBar else 0.dp
                val barCompact = controller.isBarCompacted && !controller.isDistractionMode && !controller.isFindingOnPage
                // A site's own bottom bar is lifted over a Favorites Bar down there too
                val lift = if (barCompact) 0.dp else barsBottom - smallBar +
                    (if (favoritesBar && favoritesBelow) com.ios.safari.ui.components.FAVORITES_BAR else 0.dp)
                val screenWidth = com.ios.safari.ui.theme.screenConfiguration().screenWidthDp - webPad.value.toInt()
                LaunchedEffect(activeTab.id, lift, screenWidth, appPage) {
                    controller.webViewManager.setBarLift(activeTab.id, lift.value, screenWidth)
                }
                val webBottom = if (imeBottom > ownBar) imeBottom else ownBar
                val screenHeight = com.ios.safari.ui.theme.screenConfiguration().screenHeightDp.dp
                androidx.compose.runtime.SideEffect { controller.webViewManager.barsShare = barsBottom / screenHeight }
                androidx.compose.runtime.key(activeTab.id, controller.webViewManager.rendererRestarts[activeTab.id] ?: 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (glassSource != null) Modifier.runeSource(webBackdrop) else Modifier)
                            .background(pageColor ?: colors.background)
                            .then(
                                // Under a site's own bar the screen carries on in that bar's colour
                                BrowserUtils.parseHexColor(controller.webViewManager.bottomBarColor(activeTab.id))
                                    ?.takeIf { appPage }
                                    ?.let { strip ->
                                        Modifier.drawBehind {
                                            val height = webBottom.toPx()
                                            drawRect(
                                                strip,
                                                topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - height),
                                                size = androidx.compose.ui.geometry.Size(size.width, height)
                                            )
                                        }
                                    } ?: Modifier
                            )
                            .statusBarsPadding()
                            .offset { androidx.compose.ui.unit.IntOffset(if (isVerticalLayout) 0 else (sidebarWidth - webPad).roundToPx().coerceAtLeast(0), 0) }
                            .padding(start = if (isVerticalLayout) railPad else webPad)
                            // On its side the page stays clear of the camera cut-out; its colour fills the gap
                            .let {
                                if (!landscape) it else it.windowInsetsPadding(
                                    WindowInsets.displayCutout.union(WindowInsets.navigationBars)
                                        .only(if (sidebarShown) WindowInsetsSides.End else WindowInsetsSides.Horizontal)
                                )
                            }
                            .padding(bottom = webBottom)
                    ) {
                        // Drawn first, so the page slides down off it as it is pulled
                        (controller.webViewManager.getExistingWebView(activeTab.id) as? com.ios.safari.engine.SafariWebView)?.let { web ->
                            com.ios.safari.ui.components.PullSpinner(
                                pull = web.pull,
                                onDark = (pageColor ?: colors.background).luminance() < 0.5f,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = pageTop)
                            )
                        }
                        val swipeWeb = controller.webViewManager.getExistingWebView(activeTab.id) as? com.ios.safari.engine.SafariWebView
                        swipeWeb?.let {
                            com.ios.safari.ui.components.HistorySwipeLayer(it.history, over = false, pageColor ?: colors.background, Modifier.padding(top = pageTop))
                        }
                        AndroidView(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = pageTop),
                            factory = { ctx ->
                                val wv = controller.webViewManager.getOrCreateWebView(
                                    tabId = activeTab.id,
                                    isPrivate = activeTab.isPrivate,
                                    desktopMode = activeTab.isDesktopMode
                                )
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                // about:blank is a window a page opened; loading over it would cut it off from that page
                                if (controller.webViewManager.takeCrashLoop(activeTab.id)) {
                                    wv.loadDataWithBaseURL(
                                        activeTab.url,
                                        "<meta name='viewport' content='width=device-width'><p style='font:16px sans-serif;text-align:center;margin-top:40vh'>A problem repeatedly occurred with this page.</p>",
                                        "text/html", "utf-8", activeTab.url
                                    )
                                } else if (wv.url.isNullOrBlank() && activeTab.url.isNotBlank() && activeTab.url != "about:blank" &&
                                    !controller.webViewManager.isAsking(activeTab.id)
                                ) {
                                    val restored = controller.webViewManager.restoreHistory(
                                        wv, activeTab.id, activeTab.url, activeTab.isDesktopMode
                                    )
                                    if (restored != activeTab.url) controller.webViewManager.load(activeTab.id, wv, activeTab.url)
                                }
                                android.widget.FrameLayout(ctx).also { holder ->
                                    holder.addView(wv, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                                }
                            },
                            update = { _ -> }
                        )
                        // The picture from last time, until the page has drawn itself again
                        val standIn = controller.webViewManager.thumbnails[activeTab.id]
                        if (standIn != null && controller.webViewManager.painted[activeTab.id] != true) {
                            LaunchedEffect(activeTab.id) {
                                kotlinx.coroutines.delay(10_000)
                                controller.webViewManager.painted[activeTab.id] = true
                            }
                            androidx.compose.foundation.Image(
                                standIn.asImageBitmap(),
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize().padding(top = pageTop)
                            )
                        }
                        swipeWeb?.let {
                            com.ios.safari.ui.components.HistorySwipeLayer(it.history, over = true, pageColor ?: colors.background, Modifier.padding(top = pageTop))
                        }
                        (controller.webViewManager.getExistingWebView(activeTab.id) as? com.ios.safari.engine.SafariWebView)?.let { web ->
                            com.ios.safari.ui.components.WebScrollIndicator(
                                webView = web,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(top = if (pageTop > 0.dp) pageTop + 6.dp else 8.dp, bottom = 8.dp)
                            )
                        }
                    }
                }
            }
            }

            // 1b. iOS 27.3 Vertical Tabs Liquid Glass Rail
            if (isVerticalLayout && !covered && !controller.isEditingAddress) {
                // Their text turns light or dark with the page behind them, as the toolbar's does
                com.ios.safari.ui.theme.PageTint(barColor.takeIf { pageColorShown }) {
                VerticalTabsRail(
                    tabs = controller.visibleTabs,
                    activeTabId = activeTab.id,
                    faviconsByTab = controller.webViewManager.faviconsByTab,
                    faviconsByHost = controller.webViewManager.faviconsByHost,
                    onSelectTab = { controller.selectTab(it) },
                    onCloseTab = { controller.closeTab(it) },
                    onNewTab = { controller.openNewTab() },
                    onOpenTabOverview = {
                        if (!activeTab.isStartPage) controller.webViewManager.captureThumbnail(activeTab.id)
                        controller.showTabOverview = true
                    },
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                }
            }

            // 2. Native iOS Reader Mode Overlay
            var lastArticle by remember { mutableStateOf(controller.readerArticle) }
            controller.readerArticle?.let { lastArticle = it }
            AnimatedVisibility(
                visible = controller.readerArticle != null,
                enter = fadeIn() + slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 320f)) { it / 8 },
                exit = fadeOut() + slideOutVertically { it / 8 }
            ) {
              lastArticle?.let { article ->
                ReaderModeView(
                    article = article,
                    highlights = if (!settings.readerHighlights) emptyList() else remember(article) {
                        com.ios.safari.util.PageSummarizer.summarize(
                            article.blocks.filter { it.type == "p" || it.type == "li" }.map { it.text }, 3
                        ).takeIf { article.blocks.sumOf { block -> block.text.length } > 1500 }.orEmpty()
                    },
                    themeId = settings.readerTheme,
                    fontId = settings.readerFont,
                    fontSizeSp = settings.readerFontSizeSp,
                    isSpeaking = controller.isSpeaking,
                    speechRate = controller.speechRate,
                    topPadding = topChromePad,
                    bottomPadding = bottomChromePad,
                    onToggleSpeak = { controller.toggleListenToPage() },
                    onCycleRate = { controller.cycleSpeechRate() },
                    onOpenOptions = { controller.activeSheet = SafariSheet.READER_OPTIONS },
                    onCloseReader = { controller.exitReaderMode() },
                    modifier = Modifier.padding(start = sidebarWidth).backdropSource(chrome)
                )
            }
            }

            // 2b. The landscape sidebar of tabs, as Safari on iPad
            if (upright && uprightSidebar) {
                androidx.activity.compose.BackHandler { uprightSidebar = false }
                Box(
                    Modifier.fillMaxSize().zIndex(4f).background(Color.Black.copy(alpha = 0.35f))
                        .clickable(interactionSource = null, indication = null) { uprightSidebar = false }
                )
            }
            if (landscape || upright) {
                fun saved(segment: Int) {
                    controller.bookmarksInitialSegment = segment
                    controller.activeSheet = SafariSheet.BOOKMARKS
                }
                // Its glass sits on the sidebar, not the page: sampling the page turns it white on a white one
                CompositionLocalProvider(com.ios.safari.ui.components.LocalGlassSource provides null) {
                    com.ios.safari.ui.components.LandscapeSidebar(
                        resizable = !upright,
                        follow = sidebarWidth.takeIf { landscape },
                        state = if (landscape) sidebar else if (uprightSidebar) "open" else "hidden",
                        visible = !covered && (!controller.isEditingAddress || panelSearch),
                        groupName = controller.activeGroupName,
                        tabs = controller.visibleTabs,
                        activeId = activeTab.id,
                        faviconsByTab = controller.webViewManager.faviconsByTab,
                        faviconsByHost = controller.webViewManager.faviconsByHost,
                        onSelect = { controller.selectTab(it); uprightSidebar = false },
                        onClose = { controller.closeTab(it) },
                        onHide = { if (upright) uprightSidebar = false else setSidebar("hidden") },
                        onResize = { if (upright) uprightSidebar = false else setSidebar(if (sidebar == "open") "narrow" else "open") },
                        onGroupName = { controller.activeSheet = SafariSheet.TAB_GROUPS },
                        onBookmarks = {
                            controller.bookmarksInitialSegment = 0
                            controller.activeSheet = SafariSheet.BOOKMARKS
                        },
                        onSettings = { controller.activeSheet = SafariSheet.SETTINGS },
                        library = com.ios.safari.ui.components.SidebarLibrary(
                            tabCount = state.tabs.count { !it.isPrivate && it.groupId == TabItem.DEFAULT_GROUP_ID },
                            groups = state.tabGroups,
                            activeGroupId = state.activeGroupId,
                            isPrivate = controller.isPrivateMode,
                            onTabs = { controller.selectTabGroup(TabItem.DEFAULT_GROUP_ID) },
                            onPrivate = { controller.switchToPrivateMode(true) },
                            onGroup = { controller.selectTabGroup(it) },
                            onNewGroup = { controller.activeSheet = SafariSheet.TAB_GROUPS },
                            onBookmarks = { saved(0) },
                            onReadingList = { saved(1) },
                            onHistory = { saved(2) }
                        ),
                        page = controller.activeTab
                            .takeIf { settings.websiteTinting && !it.isStartPage && !controller.isPrivateMode }
                            ?.let { BrowserUtils.parseHexColor(it.themeColorHex) },
                        modifier = Modifier.align(Alignment.CenterStart).then(if (upright) Modifier.zIndex(5f) else Modifier)
                    )
                }

                // 3. Loading Reader pill
                AnimatedVisibility(
                    visible = controller.isLoadingReader,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    LiquidGlassSurface(shape = CircleShape, elevation = 12.dp) {
                        Text(
                            "Opening Reader…",
                            style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.label,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                }
                }
            }

            // Only over the page: the sidebar keeps its own colour to the top of the screen
            Box(Modifier.align(Alignment.TopCenter).padding(start = startPad).fillMaxWidth().height(statusBarTop).background(barColor))

            // 4. Floating Safari iOS 27.3 Liquid Glass Address Chrome
            StartPageTheme(startTone, settings.appearanceMode, controller.isPrivateMode, settings.liquidGlassTint) {
com.ios.safari.ui.theme.PageTint(barColor.takeIf { pageColorShown }) {
            CompositionLocalProvider(com.ios.safari.ui.components.LocalChromeBackdrop provides chrome) {
            if ((!controller.isEditingAddress || panelSearch) && !covered) {
                val barShrunk = controller.isBarCompacted && !controller.isDistractionMode && !controller.isFindingOnPage
                val chromeBar = @Composable {
                    SafariAddressChrome(
                        tab = controller.asShown(activeTab),
                        tabCount = controller.visibleTabs.size,
                        // Scrolled down on its side, the bar shrinks to the small address pill, as upright
                        layoutMode = if (layoutMode == "ipad" && barShrunk) (if (barAtBottom) "bottom" else "top") else layoutMode,
                        barAtBottom = barAtBottom,
                        widthTaken = sidebarWidth,
                        progress = liveState?.progress ?: 0f,
                        isLoading = liveState?.isLoading ?: false,
                        // With no earlier page, Back still leads to the opening tab or the Start Page
                        canGoBack = !activeTab.isStartPage,
                        canGoForward = liveState?.canGoForward ?: false,
                        isCompacted = barShrunk,
                        blockedOnPageCount = liveState?.trackersBlocked ?: 0,
                        downloadBadgeCount = controller.recentDownloadCount.intValue,
                        downloadProgress = state.downloads.filter { it.isActive }.takeIf { it.isNotEmpty() }?.let { active ->
                            active.sumOf { it.downloadedBytes }.toFloat() / active.sumOf { it.sizeBytes }.coerceAtLeast(1L)
                        }?.coerceIn(0f, 1f),
                        onAddressTap = {
                            if (controller.isBarCompacted) {
                                controller.isBarCompacted = false
                            } else {
                                controller.addressDraft = if (activeTab.isStartPage) "" else activeTab.url
                                controller.isEditingAddress = true
                            }
                        },
                        onBack = { controller.goBack() },
                        onBackLongPress = {
                            if (!liveState?.backHistory.isNullOrEmpty()) {
                                controller.historyStackIsForward = false
                                controller.activeSheet = SafariSheet.HISTORY_STACK
                            }
                        },
                        onForward = { controller.goForward() },
                        onForwardLongPress = {
                            if (!liveState?.forwardHistory.isNullOrEmpty()) {
                                controller.historyStackIsForward = true
                                controller.activeSheet = SafariSheet.HISTORY_STACK
                            }
                        },
                        onShare = { controller.activeSheet = SafariSheet.SHARE },
                        onBookmarks = {
                            controller.bookmarksInitialSegment = 0
                            controller.activeSheet = SafariSheet.BOOKMARKS
                        },
                        onBookmarksLongPress = {
                            if (!activeTab.isStartPage) {
                                controller.editingBookmark = BookmarkItem(title = activeTab.title, url = activeTab.url, isFavorite = false)
                                controller.activeSheet = SafariSheet.ADD_BOOKMARK
                            }
                        },
                        onReadingList = {
                            controller.bookmarksInitialSegment = 1
                            controller.activeSheet = SafariSheet.BOOKMARKS
                        },
                        onHistory = {
                            controller.bookmarksInitialSegment = 2
                            controller.activeSheet = SafariSheet.BOOKMARKS
                        },
                        onTabs = {
                            if (!activeTab.isStartPage) controller.webViewManager.captureThumbnail(activeTab.id)
                            controller.showTabOverview = true
                        },
                        onNewTab = { controller.openNewTab() },
                        onTogglePrivate = { controller.switchToPrivateMode(!controller.isPrivateMode) },
                        onCloseCurrentTab = { controller.closeTab(activeTab.id) },
                        onReloadOrStop = { controller.reloadOrStop() },
                        onPageMenu = {
                            controller.activeSheet = SafariSheet.PAGE_MENU
                        },
                        onSslInfo = { controller.activeSheet = SafariSheet.SSL_INFO },
                        onDownloads = {
                            controller.recentDownloadCount.intValue = 0
                            controller.activeSheet = SafariSheet.DOWNLOADS
                        },
                        onVoiceSearch = startVoice,
                        onCloseAllTabs = { controller.closeAllVisibleTabs() },
                        onOpenInput = { controller.openUrlInActiveTab(it) },
                        onDownloadButtonPlaced = { downloadButton = it },
                        tabsMenu = tabsMenu,
                        onMoveToGroup = { controller.moveTabToGroup(activeTab.id, it) },
                        tabGroups = state.tabGroups,
                        activeGroupId = state.activeGroupId,
                        onSelectGroup = { controller.selectTabGroup(it) },
                        sidebarShown = sidebarShown,
                        padGroup = controller.activeGroupName.takeIf { it != "Tabs" && !controller.isPrivateMode }
                            ?.let { name -> name to { controller.activeSheet = SafariSheet.TAB_GROUPS } },
                        compactTabs = if (compactBar) com.ios.safari.ui.components.CompactTabs(
                            controller.visibleTabs,
                            controller.webViewManager.faviconsByTab,
                            controller.webViewManager.faviconsByHost,
                            onSelect = { controller.selectTab(it) },
                            onClose = { controller.closeTab(it) }
                        ) else null,
                        onSidebar = if (upright) ({ uprightSidebar = true })
                            else if (settings.landscapeSidebarEnabled) ({ setSidebar("open") }) else null,
                        onTabDrag = { dragTabs(it) },
                        onTabDragEnd = { releaseTabs(it) },
                        onSwipeUpDrag = { liftWindow(it) },
                        onSwipeUpEnd = { dropWindow(it) }
                    )
                }

                Box(
                    modifier = Modifier.align(if (isTopLayout) Alignment.TopCenter else Alignment.BottomCenter).padding(start = sidebarWidth)
                        // The bar is gone soon after the page leaves the screen's edges
                        .graphicsLayer {
                            val held = tabWindow.held
                            alpha = when {
                                tabWindow.tab == null || landscape -> 1f
                                held != null -> ((held.width / size.width.coerceAtLeast(1f) - 0.8f) / 0.2f).coerceIn(0f, 1f) * ((tabWindow.zoom.value - 0.8f) / 0.2f).coerceIn(0f, 1f)
                                else -> ((tabWindow.zoom.value - 0.7f) / 0.3f).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = if (isTopLayout) 0 else if (controller.isFindingOnPage) 1 else if (controller.isDistractionMode) 2 else 0,
                        transitionSpec = {
                            (fadeIn() + slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f)) { it / 2 }) togetherWith
                                (fadeOut() + slideOutVertically { it / 2 })
                        },
                        contentAlignment = Alignment.BottomCenter,
                        label = "bottomBar"
                    ) { mode ->
                    if (mode == 1) {
                        FindOnPageBar(
                            query = controller.findQuery,
                            activeMatch = controller.findActiveMatch,
                            totalMatches = controller.findTotalMatches,
                            onQueryChange = { controller.updateFindQuery(it) },
                            onPrevious = { controller.findNextMatch(false) },
                            onNext = { controller.findNextMatch(true) },
                            onDone = { controller.closeFindOnPage() },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        )
                    } else if (mode == 2) {
                        DistractionControlBar(
                            hasSelection = controller.selectedDistractionSelector != null,
                            onHideSelected = { controller.hideSelectedDistraction() },
                            onDone = { controller.exitDistractionControl() },
                            modifier = Modifier.navigationBarsPadding()
                        )
                    } else if (tabStrip && !barShrunk) {
                        Column {
                            // At the bottom the toolbar stays nearest the thumb, under the tabs
                            if (!barAtBottom) chromeBar()
                            com.ios.safari.ui.components.PadTabStrip(
                                tabs = controller.visibleTabs,
                                activeId = activeTab.id,
                                onSelect = { controller.selectTab(it) },
                                onClose = { controller.closeTab(it) },
                                faviconsByTab = controller.webViewManager.faviconsByTab,
                                faviconsByHost = controller.webViewManager.faviconsByHost
                            )
                            if (barAtBottom) chromeBar()
                        }
                    } else {
                        chromeBar()
                    }
                    }
                }

                // With the toolbar on top in landscape, these two still belong at the bottom
                if (layoutMode == "ipad" && !barAtBottom && controller.isFindingOnPage) {
                    FindOnPageBar(
                        query = controller.findQuery,
                        activeMatch = controller.findActiveMatch,
                        totalMatches = controller.findTotalMatches,
                        onQueryChange = { controller.updateFindQuery(it) },
                        onPrevious = { controller.findNextMatch(false) },
                        onNext = { controller.findNextMatch(true) },
                        onDone = { controller.closeFindOnPage() },
                        modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    )
                } else if (layoutMode == "ipad" && !barAtBottom && controller.isDistractionMode) {
                    DistractionControlBar(
                        hasSelection = controller.selectedDistractionSelector != null,
                        onHideSelected = { controller.hideSelectedDistraction() },
                        onDone = { controller.exitDistractionControl() },
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    )
                }

                // In Top expanded layout, float the sleek 5-button Liquid Glass pill at bottom
                if (layoutMode == "top" && !controller.isBarCompacted) {
                    BottomNavigationGlassPill(
                        tabsMenu = tabsMenu,
                        canGoBack = liveState?.canGoBack == true || !activeTab.isStartPage,
                        canGoForward = liveState?.canGoForward == true,
                        canShare = !activeTab.isStartPage,
                        tabCount = controller.visibleTabs.size,
                        onBack = { controller.goBack() },
                        onBackLongPress = {
                            if (!liveState?.backHistory.isNullOrEmpty()) {
                                controller.historyStackIsForward = false
                                controller.activeSheet = SafariSheet.HISTORY_STACK
                            }
                        },
                        onForward = { controller.goForward() },
                        onForwardLongPress = {
                            if (!liveState?.forwardHistory.isNullOrEmpty()) {
                                controller.historyStackIsForward = true
                                controller.activeSheet = SafariSheet.HISTORY_STACK
                            }
                        },
                        onShare = { controller.activeSheet = SafariSheet.SHARE },
                        onBookmarks = {
                            controller.bookmarksInitialSegment = 0
                            controller.activeSheet = SafariSheet.BOOKMARKS
                        },
                        onBookmarksLongPress = {
                            if (!activeTab.isStartPage) {
                                controller.editingBookmark = BookmarkItem(title = activeTab.title, url = activeTab.url, isFavorite = false)
                                controller.activeSheet = SafariSheet.ADD_BOOKMARK
                            }
                        },
                        onTabs = {
                            if (!activeTab.isStartPage) controller.webViewManager.captureThumbnail(activeTab.id)
                            controller.showTabOverview = true
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 12.dp)
                    )
                }
            }
            }
            }
}

            if (favoritesBar && !controller.isEditingAddress && !covered) {
                // Follows the toolbar up when it shrinks on scroll, leaving no gap
                val under by androidx.compose.animation.core.animateDpAsState(
                    if (!isTopLayout) 0.dp else if (controller.isBarCompacted) 34.dp else topBar, label = "favoritesTop"
                )
                // Down there it rides on the toolbar, and drops with it when it shrinks
                val navBelow = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val smallBelow = com.ios.safari.ui.components.compactBarInset(if (barAtBottom) "bottom" else layoutMode, navBelow)
                val over by androidx.compose.animation.core.animateDpAsState(
                    if (controller.isBarCompacted) smallBelow
                    else if (barAtBottom) topBar + navBelow
                    else com.ios.safari.ui.components.webBottomInset(layoutMode, navBelow),
                    label = "favoritesBottom"
                )
                // Their text turns light or dark with the page behind them, as the toolbar's does
                com.ios.safari.ui.theme.PageTint(barColor.takeIf { pageColorShown }) {
                com.ios.safari.ui.components.FavoritesBar(
                    favorites = favorites,
                    style = settings.favoritesBarStyle,
                    faviconsByHost = controller.webViewManager.faviconsByHost,
                    onOpen = { controller.openUrlInActiveTab(it) },
                    modifier = Modifier
                        .then(
                            if (favoritesBelow) Modifier.align(Alignment.BottomCenter).padding(start = startPad)
                                .padding(start = 8.dp, end = 8.dp, bottom = over + 4.dp)
                            else Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(start = startPad)
                                .padding(start = 8.dp, end = 8.dp, top = under + 2.dp)
                        )
                )
                }
            }
            controller.hoveredLink?.takeIf { !activeTab.isStartPage && !controller.isEditingAddress && !controller.showTabOverview }?.let {
                com.ios.safari.ui.components.LinkHoverPill(
                    it,
                    Modifier.align(Alignment.BottomStart).padding(start = startPad + 12.dp, end = 12.dp, bottom = bottomChromePad + 6.dp)
                )
            }
            LaunchedEffect(activeTab.id, activeTab.url) { controller.hoveredLink = null }

            // A page with a video offers to keep it
            if (settings.showDownloadButton && !activeTab.isStartPage && !activeTab.isReaderMode && !controller.isEditingAddress &&
                !controller.showTabOverview && !controller.isBarCompacted && controller.activeSheet == SafariSheet.NONE
            ) com.ios.safari.ui.components.MediaDownloadButton(
                controller = controller,
                tabId = activeTab.id,
                url = activeTab.url,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottomChromePad + 8.dp)
            )

            // 6. Full-Screen Omnibox Overlay
            val clipUrl = remember(controller.isEditingAddress) {
                if (controller.isEditingAddress) {
                    val text = clipboard.getText()?.text?.trim().orEmpty()
                    if (text.startsWith("http://") || text.startsWith("https://")) text else null
                } else null
            }
            // Covers the page, so there is nothing safe for its glass to sample
            androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.components.LocalGlassSource provides null) {
                SafariOmniboxOverlay(
                    visible = controller.isEditingAddress,
                    query = controller.addressDraft,
                    clipboardUrl = clipUrl,
                    recentSearches = if (settings.showRecentSearches) state.recentSearches else emptyList(),
                    suggestions = controller.suggestions,
                    bookmarks = state.bookmarks,
                    history = state.history,
                    // Private tabs stay out of normal browsing, and the other way round
                    openTabs = state.tabs.filter { it.isPrivate == controller.isPrivateMode },
                    searchEngineName = controller.searchEngineFor(controller.isPrivateMode).displayName,
                    safariSuggestions = settings.safariSuggestions,
                    quickSites = if (settings.quickWebsiteSearch) state.quickSearchSites else emptyList(),
                    onTopHit = { controller.preload(it) },
                    onQueryChange = { controller.addressDraft = it },
                    onSubmit = { controller.openUrlInActiveTab(it) },
                    onClearRecentSearches = { controller.clearRecentSearches() },
                    onSelectHomeSegment = { seg ->
                        controller.homeSegment = seg
                        if (!activeTab.isStartPage) {
                            controller.openNewTab(startPage = true)
                        }
                    },
                    onSwitchToTab = {
                        controller.isEditingAddress = false
                        controller.selectTab(it)
                    },
                    onVoiceSearch = startVoice,
                    faviconsByHost = controller.webViewManager.faviconsByHost,
                    currentUrl = if (activeTab.isStartPage) "" else activeTab.url,
                    onCountOnPage = { q, done -> controller.webViewManager.countOnPage(activeTab.id, q, done) },
                    onFindOnPage = {
                        controller.isEditingAddress = false
                        controller.startFindOnPage()
                        controller.updateFindQuery(it)
                    },
                    fieldOnTop = panelSearch,
                    onShare = { controller.share(BrowserUtils.formatDisplayDomain(it), it) },
                    onAddReadingList = { controller.addToReadingList(BrowserUtils.formatDisplayDomain(it), it) },
                    onPasswords = { controller.isEditingAddress = false; controller.openPasswords() },
                    onDismiss = { controller.isEditingAddress = false }
                )
            }

            }
            }
            }

            // 7. Tab Overview Grid Screen (exact photo-1.png)
            // Covers the page, so there is nothing safe for its glass to sample
            androidx.compose.runtime.CompositionLocalProvider(com.ios.safari.ui.components.LocalGlassSource provides null) {
                TabOverviewScreen(
                    visible = controller.showTabOverview,
                    tabs = controller.visibleTabs,
                    allTabs = state.tabs,
                    tabGroups = state.tabGroups,
                    activeGroupId = state.activeGroupId,
                    activeTabId = activeTab.id,
                    groupName = controller.activeGroupName,
                    isPrivateMode = controller.isPrivateMode,
                    isPrivateLocked = controller.isPrivateLocked,
                    wallpaperId = settings.startPage.wallpaperId,
                    closedTabs = state.closedTabs,
                    thumbnails = controller.webViewManager.thumbnails,
                    startShots = controller.webViewManager.startShots,
                    faviconsByTab = controller.webViewManager.faviconsByTab,
                    faviconsByHost = controller.webViewManager.faviconsByHost,
                    onSelectTab = { controller.selectTab(it) },
                    window = tabWindow,
                    onShowTab = { controller.selectTab(it, keepOverview = true) },
                    glassBlur = settings.glassBlurEnabled,
                    autoTopics = settings.autoTopics,
                    onAutoTopics = { on -> controller.updateSettings { it.copy(autoTopics = on) } },
                    onMoveTabToGroup = { id, group -> controller.moveTabToGroup(id, group) },
                    onMoveTab = controller::moveTab,
                    onNewGroupWithTab = { name, id -> controller.createGroupWithTab(name, id) },
                    onCloseOtherTabs = { keep -> controller.visibleTabs.filter { it.id != keep && !it.isPinned }.forEach { controller.closeTab(it.id) } },
                    bookmarks = state.bookmarks,
                    history = state.history,
                    onBookmarkTabs = { controller.bookmarkTabs(it) },
                    onCloseTab = { controller.closeTab(it) },
                    // Already grown into place by the overview, so the page does not rise a second time
                    onNewTab = { knownTabs.add(controller.openNewTab().id) },
                    onAddTab = { controller.openNewTab(keepOverview = true).id.also { knownTabs.add(it) } },
                    onDone = { controller.showTabOverview = false },
                    onSelectPrivate = { controller.switchToPrivateMode(true) },
                    onSelectGroup = { controller.selectTabGroup(it) },
                    onOpenTabGroups = { controller.activeSheet = SafariSheet.TAB_GROUPS },
                    onTogglePin = { controller.togglePinTab(it) },
                    onDuplicateTab = { controller.duplicateTab(it) },
                    onCloseAllTabs = { controller.closeAllVisibleTabs() },
                    onSortTabs = { controller.sortVisibleTabs(it) },
                    onGroupByTopic = { controller.groupTabsByTopic() },
                    onRestoreClosedTab = { controller.restoreClosedTab(it) },
                    onUnlockPrivate = { controller.unlockPrivateTabs() },
                    onExitPrivate = { controller.switchToPrivateMode(false) },
                    onSidebar = if (settings.landscapeSidebarEnabled) ({ controller.updateSettings { it.copy(landscapeSidebar = "open") } }) else null
                )
            }

            // Drawn after the tab overview, or closing a tab there hides these behind it
            androidx.compose.runtime.CompositionLocalProvider(
                com.ios.safari.ui.components.LocalGlassSource provides
                    if (controller.showTabOverview) null else com.ios.safari.ui.components.LocalGlassSource.current
            ) {
            // 5. Undo Close Tab & Toast Floating Pills
            AnimatedVisibility(
                visible = controller.showUndoCloseBanner && controller.lastClosedTab != null,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(40f)
                    .navigationBarsPadding()
                    .padding(bottom = if (controller.showTabOverview) 76.dp else 82.dp)
            ) {
                val dark = SafariTheme.colors.isDark
                LiquidGlassSurface(shape = CircleShape, elevation = 14.dp, tintColor = SafariTheme.colors.popupTint) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Tab Closed", color = SafariTheme.colors.label, style = SafariTypography.subheadline)
                        Text(
                            "Undo",
                            color = Color(0xFF0A84FF),
                            style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.iosBounceClick { controller.undoCloseTab() }
                        )
                    }
                }
            }

            // Shake to undo, as on iPhone
            var askUndo by remember { mutableStateOf(false) }
            if (settings.shakeToUndo) com.ios.safari.ui.components.OnShake { if (controller.lastClosedTab != null) askUndo = true }
            if (askUndo && controller.lastClosedTab != null) Box(Modifier.fillMaxSize().zIndex(60f)) {
                com.ios.safari.ui.components.IosAlertDialog(
                    title = "Undo Close Tab",
                    confirmText = "Undo",
                    onConfirm = { controller.undoCloseTab(); askUndo = false },
                    onDismiss = { askUndo = false }
                )
            }

            com.ios.safari.ui.components.SafariToast(
                message = toastMessage.takeIf { !controller.showUndoCloseBanner },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    // Above the sheets: some messages are raised from inside one
                    .zIndex(50f)
                    .statusBarsPadding()
                    .padding(top = if (isTopLayout) topBar + 10.dp else 12.dp)
            )
            }

            // 7b. Exact photo-2.png Floating Translucent Liquid Glass Page Menu Popover
            FloatingPageMenuPopover(
                visible = controller.activeSheet == SafariSheet.PAGE_MENU,
                tab = controller.asShown(activeTab),
                fromTop = isTopLayout,
                watchHours = controller.watchHoursFor(activeTab.url),
                canWatch = !activeTab.isPrivate && !activeTab.isStartPage,
                zoomPercent = controller.currentZoomPercent(),
                blockedOnPageCount = liveState?.trackersBlocked ?: 0,
                isAdBlockPaused = controller.isAdBlockPausedForUrl(activeTab.url),
                isAdaptiveDarkActive = controller.isAdaptiveDarkActiveOnCurrentSite(),
                hiddenItemsCount = controller.hiddenItemCountForCurrentSite(),
                onToggleReader = { controller.toggleReaderMode() },
                onAddToReadingList = { controller.addToReadingList() },
                onAddToHomeScreen = {
                    controller.activeSheet = SafariSheet.NONE
                    if (!activeTab.isStartPage) addingToHome = activeTab.title to activeTab.url
                },
                onSetWatch = { controller.setPageWatch(it) },
                onListenToPage = { controller.toggleListenToPage() },
                onShare = { controller.activeSheet = SafariSheet.SHARE },
                onQuickAddBookmark = {
                    controller.addOrUpdateBookmark(
                        title = activeTab.title,
                        url = activeTab.url,
                        folderId = BookmarkItem.FAVORITES_FOLDER_ID,
                        isFavorite = true
                    )
                },
                onAddBookmark = {
                    controller.addOrUpdateBookmark(
                        title = activeTab.title,
                        url = activeTab.url,
                        folderId = BookmarkItem.ROOT_FOLDER_ID,
                        isFavorite = false
                    )
                },
                onAddBookmarkTo = {
                    controller.editingBookmark = BookmarkItem(title = activeTab.title, url = activeTab.url, isFavorite = false)
                    controller.activeSheet = SafariSheet.ADD_BOOKMARK
                },
                onFindOnPage = { controller.startFindOnPage() },
                onAdjustZoom = { controller.adjustCurrentSiteZoom(it) },
                onHideDistractions = { controller.startDistractionControl() },
                onRestoreDistractions = { controller.showHiddenItemsOnSite() },
                onToggleAdaptiveDark = {
                    controller.activeSheet = SafariSheet.NONE
                    revealing { controller.toggleAdaptiveDarkForCurrentSite() }
                },
                onToggleAdBlockSite = { controller.toggleAdBlockForCurrentSite() },
                onToggleDesktop = { controller.toggleDesktopSite() },
                onOpenPrivacyReport = { controller.activeSheet = SafariSheet.PRIVACY_REPORT },
                onOpenSettings = { controller.activeSheet = SafariSheet.SETTINGS },
                onTranslate = { controller.translateCurrentPage(it) },
                onPrint = { controller.printCurrentPage() },
                onTogglePin = { controller.togglePinTab(activeTab.id) },
                onSummarize = { controller.summarizePage() },
                onDownloads = {
                    controller.recentDownloadCount.intValue = 0
                    controller.activeSheet = SafariSheet.DOWNLOADS
                },
                onExtensions = { controller.activeSheet = SafariSheet.EXTENSIONS },
                onPasswords = {
                    controller.activeSheet = SafariSheet.NONE
                    controller.openPasswords()
                },
                favourites = settings.menuFavourites,
                groups = tabsMenu,
                isSecure = activeTab.url.startsWith("https"),
                onConnectionDetails = { controller.activeSheet = SafariSheet.SSL_INFO },
                onHideToolbar = {
                    controller.isBarCompacted = true
                    controller.scrollCompactProgress = 1f
                },
                onReportIssue = { controller.share("Website issue", "Website issue: ${activeTab.url}") },
                onCustomize = { controller.activeSheet = SafariSheet.CUSTOMIZE_MENU },
                onDismiss = { controller.activeSheet = SafariSheet.NONE },
                onPictureInPicture = onPictureInPicture
            )

            val offer = controller.passwordOffer
            if (offer != null && offer.tabId == activeTab.id && !activeTab.isStartPage && controller.activeSheet == SafariSheet.NONE) {
                val dismiss: Pair<String, () -> Unit> = "Not Now" to { controller.passwordOffer = null }
                if (offer.contact != null || offer.cards.isNotEmpty()) com.ios.safari.ui.sheets.PasswordCard(
                    title = if (offer.contact != null) "AutoFill Contact" else "AutoFill Card",
                    detail = if (offer.contact != null) "Fill in your details on ${offer.host}." else "Choose a card for ${offer.host}.",
                    actions = (offer.contact?.let { info ->
                        listOf<Pair<String, () -> Unit>>("Fill My Info" to { controller.fillContact(info) })
                    } ?: offer.cards.take(3).map<com.ios.safari.data.SavedCard, Pair<String, () -> Unit>> { card ->
                        "Fill •••• ${card.lastFour}" to { controller.fillCard(card) }
                    }) + dismiss,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 80.dp)
                ) else com.ios.safari.ui.sheets.PasswordCard(
                    title = if (offer.password == null) "Sign in to ${offer.host}" else if (offer.isUpdate) "Update Password?" else "Save Password?",
                    detail = if (offer.password != null) "${offer.username?.ifBlank { null } ?: "No user name"} on ${offer.host}. Encrypted on this phone."
                    else "Choose what to fill in.",
                    actions = if (offer.password != null) listOf<Pair<String, () -> Unit>>(
                        (if (offer.isUpdate) "Update Password" else "Save Password") to { controller.keepOfferedPassword() },
                        "Never for This Website" to { controller.neverSaveForOffer() },
                        dismiss
                    ) else offer.saved.take(3).map<com.ios.safari.data.SavedPassword, Pair<String, () -> Unit>> { item ->
                        "Fill ${item.username.ifBlank { "password" }}" to { controller.fillPassword(item.username, item.password) }
                    } + listOfNotNull(offer.strong?.let<String, Pair<String, () -> Unit>> { made ->
                        "Use Strong Password  $made" to { controller.fillPassword(null, made) }
                    }) + dismiss,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 80.dp)
                )
            }

            // 8. All Safari Modal Sheets (excluding PAGE_MENU which uses FloatingPageMenuPopover above!)
            val sheet = controller.activeSheet
            // The share sheet opens as a short card and grows with "View More"
            var shareExpanded by remember { mutableStateOf(false) }
            if (sheet != SafariSheet.SHARE) shareExpanded = false
            com.ios.safari.ui.sheets.ShareOverlay(
                visible = sheet == SafariSheet.SHARE,
                expanded = shareExpanded,
                onExpand = { shareExpanded = it },
                onDismiss = { controller.activeSheet = SafariSheet.NONE }
            ) {
                    ShareSheetContent(
                        tab = controller.asShown(activeTab),
                        favicon = controller.webViewManager.faviconsByTab[activeTab.id],
                        onCopyLink = {
                            clipboard.setText(AnnotatedString(activeTab.url))
                            controller.activeSheet = SafariSheet.NONE
                        },
                        onAddReadingList = { controller.addToReadingList() },
                        onAddBookmark = {
                            controller.addOrUpdateBookmark(activeTab.title, activeTab.url, BookmarkItem.ROOT_FOLDER_ID, false)
                        },
                        onFindOnPage = { controller.startFindOnPage() },
                        onCreateQrCode = { controller.activeSheet = SafariSheet.QR_CODE },
                        onPrint = { controller.printCurrentPage() },
                        onAddToHomeScreen = {
                    controller.activeSheet = SafariSheet.NONE
                    if (!activeTab.isStartPage) addingToHome = activeTab.title to activeTab.url
                },
                        onOpenExternal = { onOpenExternal(activeTab.url) },
                        expanded = shareExpanded,
                        onExpand = { shareExpanded = it },
                        export = { format, file, done -> controller.exportPage(format == com.ios.safari.ui.sheets.SendAs.PDF, file, done) },
                        onError = { controller.showToast(it) },
                        onAddBookmarkTo = {
                            controller.editingBookmark = BookmarkItem(title = activeTab.title, url = activeTab.url, isFavorite = false)
                            controller.activeSheet = SafariSheet.ADD_BOOKMARK
                        },
                        onAddFavorite = {
                            controller.addOrUpdateBookmark(activeTab.title, activeTab.url, BookmarkItem.FAVORITES_FOLDER_ID, true)
                        },
                        onToggleDesktop = { controller.toggleDesktopSite() },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )
            }
            IosBottomSheetOverlay(
                visible = sheet != SafariSheet.NONE && sheet != SafariSheet.PAGE_MENU && sheet != SafariSheet.SHARE,
                onDismiss = { controller.activeSheet = SafariSheet.NONE },
                heightFraction = when (sheet) {
                    SafariSheet.READER_OPTIONS, SafariSheet.CLEAR_HISTORY, SafariSheet.SSL_INFO -> 0.68f
                    // On its side there is not the height to spare
                    SafariSheet.TAB_GROUPS, SafariSheet.QR_CODE -> if (landscape) 0.93f else 0.64f
                    SafariSheet.MEDIA -> if (landscape) 0.93f else 0.72f
                    else -> 0.93f
                },
                dragStripOverContent = sheet == SafariSheet.SETTINGS || sheet == SafariSheet.CUSTOMIZE_MENU ||
                    sheet == SafariSheet.CUSTOMIZE_START || sheet == SafariSheet.DOWNLOADS || sheet == SafariSheet.MEDIA
            ) {
                when (sheet) {
                    SafariSheet.PAGE_MENU -> Unit

                    SafariSheet.PASSWORDS -> com.ios.safari.ui.sheets.PasswordsSheetContent(
                        passwords = controller.passwords,
                        onSave = { controller.storePassword(it) },
                        onDelete = { controller.deletePassword(it) },
                        onDone = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.CUSTOMIZE_MENU -> com.ios.safari.ui.sheets.CustomizeMenuSheetContent(
                        favourites = settings.menuFavourites,
                        onChange = { list -> controller.updateSettings { it.copy(menuFavourites = list) } },
                        onDone = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.EXTENSIONS -> com.ios.safari.ui.sheets.ExtensionsSheetContent(
                        scripts = state.userScripts,
                        pageHost = BrowserUtils.extractHost(activeTab.url),
                        onSave = { controller.saveUserScript(it) },
                        onDelete = { controller.deleteUserScript(it) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.SUMMARY -> com.ios.safari.ui.sheets.SummarySheetContent(
                        title = activeTab.title,
                        points = controller.summaryPoints,
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.SHARE -> Unit

                    SafariSheet.BOOKMARKS -> BookmarksSheetContent(
                        initialSegment = controller.bookmarksInitialSegment,
                        bookmarks = state.bookmarks,
                        folders = state.bookmarkFolders,
                        readingList = state.readingList,
                        history = state.history,
                        faviconsByHost = controller.webViewManager.faviconsByHost,
                        onOpenUrl = { controller.openUrlInActiveTab(it) },
                        onDeleteBookmark = { controller.deleteBookmark(it) },
                        onDeleteFolder = { controller.deleteBookmarkFolder(it) },
                        onAddBookmarkHere = {
                            controller.editingBookmark = BookmarkItem(
                                title = if (activeTab.isStartPage) "" else activeTab.title,
                                url = if (activeTab.isStartPage) "" else activeTab.url,
                                isFavorite = false
                            )
                            controller.activeSheet = SafariSheet.ADD_BOOKMARK
                        },
                        onCreateFolder = { controller.createBookmarkFolder(it) },
                        onToggleReadingRead = { controller.toggleReadingListRead(it) },
                        onDeleteReadingItem = { controller.deleteReadingListItem(it) },
                        onDeleteHistoryItem = { controller.deleteHistoryItem(it) },
                        onOpenClearHistory = { controller.activeSheet = SafariSheet.CLEAR_HISTORY },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.PRIVACY_REPORT -> PrivacyReportSheetContent(
                        records = controller.trackersBlockedLast7Days,
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.MEDIA -> com.ios.safari.ui.sheets.MediaSheetContent(
                        session = controller.media,
                        onDownload = { controller.downloadMedia(it) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.DOWNLOADS -> DownloadsSheetContent(
                        onPasteLink = { controller.downloadFromClipboard(downloadClipboard.getText()?.text.orEmpty()) },
                        downloads = state.downloads,
                        settings = settings,
                        onUpdateSettings = { controller.updateSettings(it) },
                        onError = { controller.showToast(it) },
                        onCleanupChange = { rule ->
                            controller.updateSettings { it.copy(downloadCleanup = rule) }
                            controller.tidyDownloads()
                        },
                        onOpenDownload = { onOpenDownload(it) },
                        onShareDownload = { onShareDownload(it) },
                        onRetryDownload = { controller.retryDownload(it) },
                        onCopyLink = {
                            downloadClipboard.setText(androidx.compose.ui.text.AnnotatedString(it.url))
                            controller.showToast("Link Copied")
                        },
                        onPauseDownload = { controller.pauseDownload(it) },
                        onResumeDownload = { controller.resumeDownload(it) },
                        onShowFolder = onShowDownloads,
                        onDeleteDownload = { controller.deleteDownload(it) },
                        onClearAll = { controller.clearDownloads() },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.SETTINGS -> SafariSettingsSheetContent(
                        settings = settings,
                        allowlistedDomains = state.allowlistedAdBlockDomains,
                        customBlockedDomains = state.customBlockedDomains,
                        onUpdateSettings = { controller.updateSettings(it) },
                        onRemoveAllowlistedDomain = { controller.removeAllowlistedDomain(it) },
                        onAddCustomBlockedDomain = { controller.addCustomBlockedDomain(it) },
                        onRemoveCustomBlockedDomain = { controller.removeCustomBlockedDomain(it) },
                        onOpenCustomizeStart = { withinSettings = true; customizeFromSettings = true; controller.activeSheet = SafariSheet.CUSTOMIZE_START },
                        onOpenPasswords = { withinSettings = true; controller.openPasswords() },
                        onOpenLink = { url -> controller.activeSheet = SafariSheet.NONE; controller.openNewTab(url, controller.isPrivateMode, true) },
                        onOpenClearHistory = { withinSettings = true; controller.activeSheet = SafariSheet.CLEAR_HISTORY },
                        onOpenPrivacyReport = { withinSettings = true; controller.activeSheet = SafariSheet.PRIVACY_REPORT },
                        onOpenExtensions = { withinSettings = true; controller.activeSheet = SafariSheet.EXTENSIONS },
                        onOpenDownloads = { withinSettings = true; controller.activeSheet = SafariSheet.DOWNLOADS },
                        controller = controller,
                        backupGroup = { com.ios.safari.ui.sheets.BackupSettingsGroup(controller, onAddToHomeScreen) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.CUSTOMIZE_START -> CustomizeStartPageSheetContent(
                        config = settings.startPage,
                        onUpdate = { controller.updateStartPage(it) },
                        onReset = { controller.resetStartPageDefaults() },
                        onDismiss = { controller.activeSheet = if (customizeFromSettings) SafariSheet.SETTINGS else SafariSheet.NONE }
                    )

                    SafariSheet.TAB_GROUPS -> TabGroupsSheetContent(
                        groups = state.tabGroups,
                        activeGroupId = state.activeGroupId,
                        isPrivateMode = controller.isPrivateMode,
                        allTabs = state.tabs,
                        onSelectPrivate = { controller.switchToPrivateMode(true) },
                        onSelectGroup = { controller.selectTabGroup(it) },
                        onCreateGroup = { controller.createTabGroup(it) },
                        onDeleteGroup = { controller.deleteTabGroup(it) },
                        profiles = com.ios.safari.data.Profiles.all(state),
                        activeProfileId = state.activeProfileId,
                        onSelectProfile = { controller.switchProfile(it) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.SSL_INFO -> SslInfoSheetContent(
                        details = controller.webViewManager.getSslDetails(activeTab.id, activeTab.url),
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.QR_CODE -> QrCodeSheetContent(
                        url = activeTab.url,
                        title = activeTab.title,
                        onCopyLink = { clipboard.setText(AnnotatedString(activeTab.url)) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.HISTORY_STACK -> HistoryStackSheetContent(
                        isForward = controller.historyStackIsForward,
                        items = if (controller.historyStackIsForward) liveState?.forwardHistory.orEmpty() else liveState?.backHistory.orEmpty(),
                        onJumpSteps = { controller.jumpHistory(it) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.READER_OPTIONS -> ReaderOptionsSheetContent(
                        settings = settings,
                        onUpdateSettings = { controller.updateSettings(it) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.CLEAR_HISTORY -> ClearHistorySheetContent(
                        onClear = { cutoff, clearData -> controller.clearHistory(cutoff, clearData) },
                        onDismiss = { controller.activeSheet = SafariSheet.NONE }
                    )

                    SafariSheet.ADD_BOOKMARK, SafariSheet.EDIT_FAVORITE -> {
                        val bm = controller.editingBookmark
                        BookmarkEditorSheetContent(
                            initialTitle = bm?.title.orEmpty(),
                            initialUrl = bm?.url.orEmpty(),
                            favicon = if (bm?.url == activeTab.url) controller.webViewManager.faviconsByTab[activeTab.id] else null,
                            folders = state.bookmarkFolders,
                            groups = state.tabGroups.filter { !it.isBuiltIn },
                            onNewFolder = { controller.createBookmarkFolder(it) },
                            initialFolderId = bm?.folderId ?: BookmarkItem.FAVORITES_FOLDER_ID,
                            isEditing = sheet == SafariSheet.EDIT_FAVORITE,
                            onSave = { t, u, fId, isFav ->
                                controller.addOrUpdateBookmark(
                                    title = t,
                                    url = u,
                                    folderId = fId,
                                    isFavorite = isFav,
                                    existingId = if (sheet == SafariSheet.EDIT_FAVORITE) bm?.id else null
                                )
                            },
                            onDelete = if (sheet == SafariSheet.EDIT_FAVORITE && bm != null) {
                                { controller.deleteBookmark(bm.id) }
                            } else null,
                            onDismiss = { controller.activeSheet = SafariSheet.NONE }
                        )
                    }

                    SafariSheet.NONE -> Unit
                }
            }

            com.ios.safari.ui.components.DownloadFlight(controller.recentDownloadCount.intValue, downloadButton)
            com.ios.safari.ui.components.RevealOverlay(reveal)

            addingToHome?.let { (title, url) ->
                com.ios.safari.ui.sheets.AddToHomeSheet(
                    title = title,
                    url = url,
                    favicon = controller.webViewManager.faviconsByHost[BrowserUtils.extractHost(url)],
                    onAdd = { name, icon, asWebApp -> onAddToHomeScreen(name, url, icon, asWebApp) },
                    onDismiss = { addingToHome = null }
                )
            }

            if (listening) {
                com.ios.safari.ui.components.VoiceSearchOverlay(
                    onResult = { controller.openUrlInActiveTab(it) },
                    onFallback = onVoiceSearch,
                    onDismiss = { listening = false }
                )
            }

            // 9. Long-Press Link/Image Context Menu Preview Card
            // Kept while it closes, so it can go back into the spot that was held
            var shownTarget by remember { mutableStateOf<ContextMenuTarget?>(null) }
            val openTarget = controller.contextMenuTarget
            if (openTarget != null) shownTarget = openTarget
            val contextDrop = com.ios.safari.ui.components.rememberDrop(openTarget != null, quickClose = true)
            val contextGone by remember { androidx.compose.runtime.derivedStateOf { contextDrop.value <= 0.004f } }
            val ctxTarget = openTarget ?: shownTarget?.takeUnless { contextGone }
            if (ctxTarget != null) {
                SafariContextMenuOverlay(
                    progress = { contextDrop.value },
                    closing = openTarget == null,
                    target = ctxTarget,
                    onOpen = { controller.contextMenuTarget = null; controller.openUrlInActiveTab(ctxTarget.url) },
                    onOpenNewTab = {
                        controller.contextMenuTarget = null
                        val background = settings.openTabsInBackground
                        controller.onOpenNewTab(ctxTarget.url, controller.isPrivateMode, !background, activeTab.id)
                        if (background) controller.showToast("Opened in Background")
                    },
                    onOpenBackground = { controller.contextMenuTarget = null; controller.openNewTab(ctxTarget.url, controller.isPrivateMode, false) },
                    onOpenPrivate = { controller.contextMenuTarget = null; controller.openNewTab(ctxTarget.url, true, true) },
                    groups = if (controller.isPrivateMode) emptyList() else state.tabGroups.filter { it.id != TabItem.DEFAULT_GROUP_ID },
                    onOpenInGroup = {
                        controller.contextMenuTarget = null
                        controller.selectTabGroup(it)
                        controller.openNewTab(ctxTarget.url, false, true, it)
                    },
                    onDownloadLink = {
                        val name = ""
                        controller.webViewManager.enqueueDownload(ctxTarget.url, name, "application/octet-stream", isPrivate = controller.isPrivateMode)
                        controller.contextMenuTarget = null
                    },
                    onShare = {
                        controller.contextMenuTarget = null
                        controller.share(BrowserUtils.formatDisplayDomain(ctxTarget.url), ctxTarget.url)
                    },
                    onCopy = {
                        clipboard.setText(AnnotatedString(ctxTarget.url))
                        controller.contextMenuTarget = null
                    },
                    onAddReadingList = {
                        controller.addToReadingList(BrowserUtils.formatDisplayDomain(ctxTarget.url), ctxTarget.url)
                        controller.contextMenuTarget = null
                    },
                    onDownloadImage = {
                        val imgUrl = ctxTarget.imageUrl ?: ctxTarget.url
                        val name = ""
                        controller.webViewManager.enqueueDownload(imgUrl, name, "image/*", isPrivate = controller.isPrivateMode)
                        controller.contextMenuTarget = null
                    },
                    onDismiss = { controller.contextMenuTarget = null },
                    preview = { onProgress -> controller.webViewManager.previewWebView(ctxTarget.url, controller.isPrivateMode, onProgress) },
                    canUseGroups = !controller.isPrivateMode,
                    onNewGroup = {
                        controller.contextMenuTarget = null
                        controller.createTabGroup("")
                        controller.openUrlInActiveTab(ctxTarget.url)
                    }
                )
            }

            // 10. iOS JS Alert / Confirm / Prompt / SSL / Geolocation Dialog
            controller.renamingFolder?.let { folder ->
                var name by remember(folder.id) { mutableStateOf(folder.name) }
                IosAlertDialog(
                    title = "Rename Folder",
                    confirmText = "Save",
                    onConfirm = { controller.renameBookmarkFolder(folder.id, name); controller.renamingFolder = null },
                    onDismiss = { controller.renamingFolder = null }
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = SafariTypography.subheadline.copy(color = colors.label),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(colors.cardBackground)
                            .border(0.7.dp, colors.separator, CircleShape)
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    )
                }
            }
            val dialog = controller.jsDialog
            if (dialog != null && dialog.type == "signin") {
                com.ios.safari.ui.components.SignInDialog(
                    message = dialog.message,
                    onSignIn = { name, password ->
                        dialog.onConfirm("$name\n$password")
                        controller.jsDialog = null
                    },
                    onCancel = {
                        dialog.onCancel()
                        controller.jsDialog = null
                    }
                )
            } else if (dialog != null) {
                var promptInput by remember(dialog) { mutableStateOf(dialog.defaultValue) }
                IosAlertDialog(
                    title = when (dialog.type) {
                        "alert" -> BrowserUtils.formatDisplayDomain(activeTab.url)
                        "prompt" -> BrowserUtils.formatDisplayDomain(activeTab.url)
                        else -> BrowserUtils.formatDisplayDomain(activeTab.url)
                    },
                    message = dialog.message,
                    confirmText = dialog.confirmLabel,
                    dismissText = if (dialog.type == "alert") "Close" else "Cancel",
                    onConfirm = {
                        dialog.onConfirm(if (dialog.type == "prompt") promptInput else null)
                        controller.jsDialog = null
                    },
                    onDismiss = {
                        dialog.onCancel()
                        controller.jsDialog = null
                    },
                    customContent = if (dialog.type == "prompt") {
                        {
                            BasicTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                singleLine = true,
                                textStyle = SafariTypography.subheadline.copy(color = colors.label),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.cardBackground)
                                    .border(0.7.dp, colors.separator, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    } else null
                )
            }

            // 11. Private Browsing lock, above everything a private tab could show
            if (controller.isPrivateLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(androidx.compose.ui.graphics.Color(0xFF141418))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    PrivateLockedContent(
                        onUnlock = { controller.unlockPrivateTabs() },
                        onExitPrivate = { controller.switchToPrivateMode(false) }
                    )
                }
            }
        }
        }
        // Over everything, and composed last so that Back reaches it first
        if (!settings.onboardingDone) com.ios.safari.ui.screens.OnboardingScreen(controller)
    }
    }
    }

@Composable
private fun SafariContextMenuOverlay(
    progress: () -> Float,
    closing: Boolean,
    target: ContextMenuTarget,
    onOpen: () -> Unit,
    onOpenNewTab: () -> Unit,
    onOpenBackground: () -> Unit,
    onCopy: () -> Unit,
    onAddReadingList: () -> Unit,
    onDownloadImage: () -> Unit,
    onDismiss: () -> Unit,
    onOpenPrivate: () -> Unit,
    groups: List<com.ios.safari.data.TabGroup>,
    onOpenInGroup: (String) -> Unit,
    onDownloadLink: () -> Unit,
    onShare: () -> Unit,
    preview: (onProgress: (Int) -> Unit) -> android.webkit.WebView?,
    canUseGroups: Boolean,
    onNewGroup: () -> Unit
) {
    val colors = SafariTheme.colors
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val source = remember(target) { com.ios.safari.ui.components.LastTouch.spot(density) }
    // Keeps the page behind recorded until the cards have gone back: without it the glass turns black
    com.ios.safari.ui.components.CountAsOpenMenu()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(colors.scrim, alpha = progress().coerceIn(0f, 1f)) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        // As on iPhone: a live look at the page above, the menu under its left edge
        var showPreview by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
        val live = showPreview && (target.url.startsWith("https://") || target.url.startsWith("http://"))
        Column(
            modifier = Modifier
                .dropFrom(source, progress)
                .dropRows(progress) { closing }
                .fillMaxWidth()
                .then(if (live) Modifier.fillMaxHeight() else Modifier)
                .systemBarsPadding()
                // Room for the cards' shadows inside what the drop clips and fades
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val domain = BrowserUtils.formatDisplayDomain(target.url)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (live) Modifier.weight(1f) else Modifier)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.cardBackground)
                    .clickable(onClick = onOpen)
            ) {
                var loaded by remember(target) { mutableStateOf(0) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(domain, style = SafariTypography.footnote, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        if (showPreview) "Hide preview" else "Show preview",
                        style = SafariTypography.footnote,
                        color = colors.label,
                        modifier = Modifier.clickable { showPreview = !showPreview }
                    )
                }
                if (live) {
                    Box(Modifier.fillMaxWidth().height(2.dp)) {
                        if (loaded < 100) Box(Modifier.fillMaxWidth(loaded / 100f).fillMaxHeight().background(colors.accent))
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        androidx.compose.runtime.key(target) {
                            AndroidView(
                                factory = { context -> preview { loaded = it } ?: android.view.View(context) },
                                onRelease = { (it as? android.webkit.WebView)?.destroy() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        // The preview is only looked at: a tap anywhere on it opens the link
                        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onOpen))
                    }
                } else {
                    Text(target.url, style = SafariTypography.caption, color = colors.secondaryLabel, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                }
            }

            // The menu, and over it the tab groups while they are being picked, stacked as on iPhone
            var choosingGroup by remember(target) { mutableStateOf(false) }
            val assistantContext = androidx.compose.ui.platform.LocalContext.current
            val menuMax = (com.ios.safari.ui.theme.screenConfiguration().screenHeightDp * 0.47f).dp
            val dimmed by androidx.compose.animation.core.animateFloatAsState(if (choosingGroup) 0.45f else 1f, label = "menuBehind")
            @Composable
            fun row(label: String, icon: SafariIcon?, action: () -> Unit) =
                IosRow(label, leadingIcon = icon, leadingIconTint = colors.label, onClick = action)
            CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides com.ios.safari.ui.components.IosIndication.MenuRow) {
                Box {
                    Column(
                        modifier = Modifier
                            .graphicsLayer { alpha = dimmed }
                            .width(264.dp)
                            .heightIn(max = menuMax)
                            .popupGlass(colors, 26.dp)
                            // Over a white page the dark glass turns pale, and white rows are hard to read
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        row("Open", SafariIcon.Compass, onOpen)
                        row("Open in New Tab", SafariIcon.PlusSquare, onOpenNewTab)
                        if (canUseGroups) {
                            IosRow("Open in Tab Group", leadingIcon = SafariIcon.ExternalLink, leadingIconTint = colors.label, showChevron = true, onClick = { choosingGroup = true })
                        }
                        row("Download Linked File", SafariIcon.Download, onDownloadLink)
                        row("Add to Reading List", SafariIcon.Glasses, onAddReadingList)
                        row("Copy Link", SafariIcon.Copy, onCopy)
                        row("Share\u2026", SafariIcon.Share, onShare)
                        IosDivider()
                        row("Ask Assistant", SafariIcon.Assistant) {
                            onDismiss()
                            runCatching {
                                assistantContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VOICE_COMMAND).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                        IosDivider()
                        row("Open in Background", SafariIcon.Plus, onOpenBackground)
                        row("Open in Private", SafariIcon.PrivateMask, onOpenPrivate)
                        if (target.imageUrl != null) row("Save Image", SafariIcon.Download, onDownloadImage)
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = choosingGroup,
                        enter = androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 420f), initialScale = 0.6f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)) + fadeIn(),
                        exit = androidx.compose.animation.scaleOut(targetScale = 0.6f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)) + fadeOut()
                    ) {
                        // Starts where the row that opened it is
                        Column(
                            modifier = Modifier
                                .padding(top = 98.dp)
                                .width(264.dp)
                                .heightIn(max = menuMax)
                                .popupGlass(colors, 26.dp)
                                // Over a white page the dark glass turns pale, and white rows are hard to read
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp)
                        ) {
                            IosRow("Open in Tab Group", leadingIcon = SafariIcon.ExternalLink, leadingIconTint = colors.label, trailing = { SafariGlyph(SafariIcon.ChevronDown, colors.secondaryLabel, size = 14.dp) }, onClick = { choosingGroup = false })
                            IosDivider()
                            row("New Tab Group", SafariIcon.PlusSquare, onNewGroup)
                            if (groups.isNotEmpty()) IosDivider()
                            groups.forEach { group -> row(group.name, SafariIcon.TabGroups) { onOpenInGroup(group.id) } }
                        }
                    }
                }
            }
        }
    }
}

/** The colour an iPad's bar is made of before the page shows through it. */
private fun padGlass(dark: Boolean) =
    if (dark) androidx.compose.ui.graphics.Color(0xFF202022) else androidx.compose.ui.graphics.Color(0xFFF7F7F9)

/** The appearance for what sits on the Start Page's background. */
@Composable
private fun StartPageTheme(tone: Boolean?, appearance: String, isPrivate: Boolean, glassTint: Float, content: @Composable () -> Unit) {
    com.ios.safari.ui.theme.ProvideSafariTheme(
        appearanceMode = when (tone) {
            true -> "dark"
            false -> "light"
            null -> appearance
        },
        isPrivate = isPrivate,
        liquidGlassTint = glassTint,
        content = content
    )
}
