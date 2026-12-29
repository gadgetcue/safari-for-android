package com.ios.safari.ui.sheets

import com.ios.safari.ui.components.dropFrom
import com.ios.safari.ui.components.dropRows
import com.ios.safari.ui.components.drawGlassShadow
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.layout
import com.ios.safari.util.BrowserUtils
import com.ios.safari.engine.ContentBlocker
import com.ios.safari.ui.components.stiffness
import com.ios.safari.ui.components.MenuGrow
import com.ios.safari.ui.components.liquidPress
import com.ios.safari.ui.components.MenuMorph
import com.ios.safari.ui.components.menuDropPath
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import com.ios.safari.ui.components.TabsMenuModel
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.TransformOrigin
import com.ios.safari.ui.components.LiquidGlassSurface
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.TabItem
import com.ios.safari.ui.components.iosBounce
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.popupTint
import com.ios.safari.ui.theme.SafariTypography

/**
 * Exact photo-2.png floating ultra-rounded Liquid Glass vertical popover Page Menu!
 * Displays the live blurred webpage colors glowing right through the translucent card.
 */
@Composable
fun FloatingPageMenuPopover(
    visible: Boolean,
    tab: TabItem,
    fromTop: Boolean,
    watchHours: Int?,
    canWatch: Boolean,
    zoomPercent: Int,
    blockedOnPageCount: Int,
    isAdBlockPaused: Boolean,
    isAdaptiveDarkActive: Boolean,
    hiddenItemsCount: Int,
    onToggleReader: () -> Unit,
    onListenToPage: () -> Unit,
    onShare: () -> Unit,
    onQuickAddBookmark: () -> Unit,
    onAddBookmarkTo: () -> Unit,
    onAddBookmark: () -> Unit,
    onFindOnPage: () -> Unit,
    onAdjustZoom: (Int) -> Unit,
    onHideDistractions: () -> Unit,
    onRestoreDistractions: () -> Unit,
    onToggleAdaptiveDark: () -> Unit,
    onToggleAdBlockSite: () -> Unit,
    onToggleDesktop: () -> Unit,
    onOpenPrivacyReport: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddToReadingList: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onSetWatch: (Int?) -> Unit,
    onTranslate: (String) -> Unit,
    onPrint: () -> Unit,
    onTogglePin: () -> Unit,
    onSummarize: () -> Unit,
    onDownloads: () -> Unit = {},
    onExtensions: () -> Unit,
    onPasswords: () -> Unit,
    favourites: List<String>,
    groups: TabsMenuModel,
    isSecure: Boolean,
    onConnectionDetails: () -> Unit,
    onHideToolbar: () -> Unit,
    onReportIssue: () -> Unit,
    onCustomize: () -> Unit,
    onDismiss: () -> Unit,
    onPictureInPicture: () -> Unit = {}
) {
    val colors = SafariTheme.colors
    // The unfolded submenu, and the row unfolded inside it
    var open by remember(visible) { mutableStateOf("") }
    var inner by remember(visible) { mutableStateOf("") }
    val shape = RoundedCornerShape(34.dp)
    val context = androidx.compose.ui.platform.LocalContext.current
    // Siri's place is taken by whichever assistant the phone uses
    val askAssistant: () -> Unit = {
        runCatching {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VOICE_COMMAND).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    val menuRows: @Composable () -> Unit = {
        fun run(action: () -> Unit): () -> Unit = { onDismiss(); action() }
        fun toggle(id: String) { open = if (open == id) "" else id; inner = "" }
        // Everything but the unfolded submenu steps back
        fun dim(id: String) = Modifier.alpha(if (open.isEmpty() || open == id) 1f else 0.7f)

        @Composable
        fun submenu(id: String, icon: SafariIcon, label: String, subtitle: String? = null, content: @Composable () -> Unit) {
            val expanded = open == id
            val reveal = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
            androidx.compose.runtime.LaunchedEffect(expanded) {
                if (expanded) {
                    // Once it has finished unfolding
                    kotlinx.coroutines.delay(320)
                    reveal.bringIntoView()
                }
            }
            Column(
                dim(id).bringIntoViewRequester(reveal).then(
                    if (expanded) Modifier.padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.label.copy(alpha = 0.08f))
                    else Modifier
                )
            ) {
                PopoverRow(icon, label, subtitle = subtitle, chevron = if (expanded) SafariIcon.ChevronDown else SafariIcon.ChevronRight) { toggle(id) }
                AnimatedVisibility(expanded) {
                    Column {
                        PopoverGroupDivider()
                        content()
                    }
                }
            }
        }

        @Composable
        fun row(action: MenuAction) {
            // Rows inside the unfolded submenu stay at full strength
            val d = if (action.section == open || (open == "tabs" && action.section == "Tab Actions") || (open == "privacy" && action.section == "Privacy & Security") || (open == "more" && action.section == "More")) Modifier else dim(action.id)
            when (action) {
                MenuAction.FIND -> PopoverRow(action.icon, action.label, modifier = d, onClick = onFindOnPage)
                MenuAction.ZOOM -> submenu(action.id, action.icon, action.label, "$zoomPercent%") { PopoverZoomRow(zoomPercent, onAdjustZoom) }
                MenuAction.LISTEN -> PopoverRow(action.icon, action.label, modifier = d, onClick = run(onListenToPage))
                MenuAction.NOTIFY -> if (canWatch) submenu(action.id, action.icon, action.label, if (watchHours == null) null else "On") {
                    listOf(1 to "Check hourly", 24 to "Check daily", 168 to "Check weekly").forEach { (hours, label) ->
                        PopoverRow(SafariIcon.Eye, label, checked = watchHours == hours, onClick = run { onSetWatch(hours) })
                    }
                    if (watchHours != null) PopoverRow(SafariIcon.Stop, "Turn Off", onClick = run { onSetWatch(null) })
                }
                MenuAction.HIDE -> {
                    PopoverRow(action.icon, action.label, modifier = d, onClick = onHideDistractions)
                    if (hiddenItemsCount > 0) PopoverRow(SafariIcon.Eye, "Show Hidden ($hiddenItemsCount)", modifier = d, onClick = run(onRestoreDistractions))
                }
                MenuAction.MOVE -> if (!tab.isPrivate) {
                    PopoverRow(action.icon, action.label, modifier = d, chevron = if (inner == "move") SafariIcon.ChevronDown else SafariIcon.ChevronRight) {
                        inner = if (inner == "move") "" else "move"
                    }
                    AnimatedVisibility(inner == "move") {
                        Column(Modifier.padding(start = 22.dp)) {
                            groups.groups.forEach { group ->
                                PopoverRow(SafariIcon.TabGroups, group.name, checked = group.id == tab.groupId, onClick = run { groups.onMoveToGroup(group.id) })
                            }
                        }
                    }
                }
                MenuAction.PIP -> if (android.os.Build.VERSION.SDK_INT >= 26 && !tab.isStartPage && !tab.isReaderMode) {
                    PopoverRow(action.icon, action.label, modifier = d, onClick = run(onPictureInPicture))
                }
                MenuAction.PIN -> PopoverRow(action.icon, if (tab.isPinned) "Unpin Tab" else "Pin Tab", modifier = d, onClick = run(onTogglePin))
                MenuAction.FAVORITE -> PopoverRow(action.icon, action.label, modifier = d, onClick = run(onQuickAddBookmark))
                MenuAction.READING -> PopoverRow(action.icon, action.label, modifier = d, onClick = run(onAddToReadingList))
                MenuAction.REPORT -> PopoverRow(
                    action.icon, action.label, modifier = d,
                    subtitle = if (blockedOnPageCount == 0) "No Trackers Contacted" else "$blockedOnPageCount Trackers Blocked",
                    onClick = onOpenPrivacyReport
                )
                MenuAction.CONNECTION -> PopoverRow(
                    action.icon, action.label, modifier = d,
                    subtitle = if (isSecure) "Secure Connection" else "Not Secure",
                    onClick = onConnectionDetails
                )
                MenuAction.REDUCE -> PopoverRow(
                    action.icon, if (isAdBlockPaused) "Restore Privacy Protections" else "Reduce Privacy Protections",
                    modifier = d, onClick = onToggleAdBlockSite
                )
                MenuAction.DESKTOP -> PopoverRow(
                    if (tab.isDesktopMode) SafariIcon.Mobile else SafariIcon.Desktop,
                    if (tab.isDesktopMode) "Request Mobile Website" else action.label,
                    modifier = d, onClick = run(onToggleDesktop)
                )
                MenuAction.DARK -> submenu(action.id, action.icon, action.label, if (isAdaptiveDarkActive) "On" else "Off") {
                    PopoverRow(SafariIcon.MoonStars, "On", checked = isAdaptiveDarkActive, onClick = { if (!isAdaptiveDarkActive) onToggleAdaptiveDark() })
                    PopoverRow(SafariIcon.Stop, "Off", checked = !isAdaptiveDarkActive, onClick = { if (isAdaptiveDarkActive) onToggleAdaptiveDark() })
                    PopoverRow(SafariIcon.Warning, "Report an Issue", onClick = run(onReportIssue))
                }
                MenuAction.TOOLBAR -> PopoverRow(action.icon, action.label, modifier = d, onClick = run(onHideToolbar))
                MenuAction.READER -> PopoverRow(action.icon, if (tab.isReaderMode) "Hide Reader" else "Show Reader", modifier = d, onClick = run(onToggleReader))
                MenuAction.TRANSLATE -> submenu(action.id, action.icon, action.label) {
                    listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French", "de" to "German", "ja" to "Japanese").forEach { (code, label) ->
                        PopoverRow(SafariIcon.Translate, label, onClick = run { onTranslate(code) })
                    }
                }
                MenuAction.HIGHLIGHTS -> PopoverRow(action.icon, action.label, modifier = d, onClick = onSummarize)
                MenuAction.DOWNLOADS -> PopoverRow(action.icon, action.label, modifier = d, onClick = onDownloads)
                MenuAction.HOME -> PopoverRow(action.icon, action.label, modifier = d, onClick = run(onAddToHomeScreen))
                MenuAction.PRINT -> PopoverRow(action.icon, action.label, modifier = d, onClick = run(onPrint))
                MenuAction.PASSWORDS -> PopoverRow(action.icon, action.label, modifier = d, onClick = onPasswords)
                MenuAction.SETTINGS -> PopoverRow(action.icon, action.label, modifier = d, onClick = onOpenSettings)
            }
        }

        // An action kept in Favorites leaves the place it came from
        val chosen = favourites.mapNotNull { MenuAction.byId(it) }
        fun rest(section: String) = MenuAction.entries.filter { it.section == section && it !in chosen }

        PopoverRow(SafariIcon.Assistant, "Ask Assistant", modifier = dim(""), onClick = run(askAssistant))
        PopoverGroupDivider()
        PopoverRow(SafariIcon.Share, "Share", modifier = dim(""), onClick = run(onShare))
        PopoverRow(SafariIcon.BookmarkRibbon, "Add to Bookmarks", modifier = dim(""), onClick = run(onAddBookmark))
        PopoverRow(SafariIcon.AddBookmark, "Add Bookmark to...", modifier = dim(""), onClick = onAddBookmarkTo)
        PopoverGroupDivider()
        // Near the top, so it is seen without scrolling
        if (!tab.isStartPage && tab.url.startsWith("http")) {
            PopoverRow(
                SafariIcon.ShieldBan, "Shield", modifier = dim(""),
                subtitle = (if (isAdBlockPaused) "Off for " else "On for ") +
                    ContentBlocker.extractRootDomain(BrowserUtils.extractHost(tab.url)),
                checked = !isAdBlockPaused,
                onClick = run(onToggleAdBlockSite)
            )
        }
        chosen.forEach { row(it) }
        rest("Page").forEach { row(it) }
        PopoverGroupDivider()
        PopoverRow(SafariIcon.PlusSquare, "Describe Extension", modifier = dim(""), onClick = onExtensions)
        PopoverRow(SafariIcon.Puzzle, "Manage Extensions", modifier = dim(""), onClick = onExtensions)
        PopoverGroupDivider()
        submenu("tabs", SafariIcon.ExternalLink, "Tab Actions") { rest("Tab Actions").forEach { row(it) } }
        submenu("privacy", SafariIcon.ShieldHalf, "Privacy & Security") { rest("Privacy & Security").forEach { row(it) } }
        rest("Website").forEach { row(it) }
        submenu("site", SafariIcon.Gear, "Website Settings...") {
            PopoverRow(SafariIcon.Desktop, "Desktop Website", checked = tab.isDesktopMode, onClick = onToggleDesktop)
            PopoverRow(SafariIcon.ShieldBan, "Content Blockers", checked = !isAdBlockPaused, onClick = onToggleAdBlockSite)
            PopoverZoomRow(zoomPercent, onAdjustZoom)
        }
        PopoverRow(SafariIcon.ReportBubble, "Report Website Issue", modifier = dim(""), onClick = run(onReportIssue))
        submenu("more", SafariIcon.EllipsisCircle, "More") { rest("More").forEach { row(it) } }
        PopoverGroupDivider()
        PopoverRow(SafariIcon.Sliders, "Customize Menu", modifier = dim(""), onClick = onCustomize)
    }

    val rows: @Composable () -> Unit = {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.LocalIndication provides com.ios.safari.ui.components.IosIndication.MenuRow,
            content = menuRows
        )
    }

    // A tablet shows the menu as a card beside its button, not as the phone's drop from the bar
    val tablet = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(130))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    if (tablet) {
        val drop = com.ios.safari.ui.components.rememberDrop(visible)
        val gone by remember { derivedStateOf { drop.value <= 0.004f } }
        if (visible || !gone) {
            // The page stays recorded while the menu closes, or its glass turns black
            com.ios.safari.ui.components.CountAsOpenMenu()
            var origin by remember { mutableStateOf(Offset.Zero) }
            var room by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
            Box(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .onGloballyPositioned { origin = it.positionInWindow(); room = it.size }
            ) {
                // Under the button when the bar is at the top, above it otherwise, left edges together
                Box(
                    Modifier.layout { measurable, constraints ->
                        val card = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        val button = MenuMorph.buttonBounds
                        val gap = 8.dp.roundToPx()
                        val x = (button.left - origin.x).toInt().coerceIn(0, (room.width - card.width).coerceAtLeast(0))
                        val y = if (fromTop) (button.bottom - origin.y).toInt() + gap
                            else (button.top - origin.y).toInt() - gap - card.height
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            card.place(x, y.coerceIn(0, (room.height - card.height).coerceAtLeast(0)))
                        }
                    }
                ) {
                LiquidGlassSurface(
                    shape = shape,
                    elevation = 0.dp,
                    cornerRadiusDp = 34f,
                    popupBlur = true,
                    enableLiveBlur = com.ios.safari.ui.components.LocalBackdrop.current == null,
                    tintColor = colors.popupTint,
                    modifier = Modifier
                        .dropFrom(MenuMorph.buttonBounds, { drop.value }, 34.dp, com.ios.safari.ui.components.popupShadowAlpha(colors.isDark))
                        .width(270.dp)
                        .heightIn(max = 560.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .dropRows({ drop.value }, { !visible })
                            .animateContentSize(SafariMotion.iosSpring(0.82f, 400f))
                            .iosBounce()
                            .verticalScroll(rememberScrollState(), overscrollEffect = null)
                            .padding(vertical = 8.dp)
                    ) { rows() }
                }
                }
            }
        }
        return
    }

    // One spring drives the drop; retargeted mid-flight it keeps its speed
    val progress = remember { Animatable(MenuMorph.progress) }
    LaunchedEffect(visible) {
        val spec = if (visible) spring(MenuMorph.OPEN_DAMPING, MenuMorph.OPEN_STIFFNESS, 0.001f)
        else spring(MenuMorph.CLOSE_DAMPING, MenuMorph.CLOSE_STIFFNESS, 0.001f)
        progress.animateTo(if (visible) 1f else 0f, spec) { MenuMorph.progress = value }
        MenuMorph.progress = progress.value
    }
    val shown by remember { derivedStateOf { MenuMorph.progress > 0.004f } }
    val closing by androidx.compose.runtime.rememberUpdatedState(!visible)

    if (visible || shown) {
        com.ios.safari.ui.components.CountAsOpenMenu()
        val density = androidx.compose.ui.platform.LocalDensity.current.density
        var panel by remember { mutableStateOf(Rect.Zero) }
        var containerX by remember { mutableFloatStateOf(0f) }
        var containerY by remember { mutableFloatStateOf(0f) }
        // The drop as it is this frame, or null once the menu rests open
        fun outline(): Pair<Path, Rect>? {
            val p = MenuMorph.progress
            if (panel.isEmpty || (!closing && kotlin.math.abs(p - 1f) < 0.002f)) return null
            val middle = panel.center.x
            val button = if (MenuMorph.buttonX.isNaN()) -109f else (MenuMorph.buttonX - containerX - middle) / density
            val floor = if (fromTop) panel.top else panel.bottom
            // How far the bar reaches into the menu's side of that edge, so the drop's neck meets it
            val bar = MenuMorph.buttonBounds
            val pill = if (bar.isEmpty) PILL else {
                val edge = containerY + floor
                (((if (fromTop) bar.bottom - edge else edge - bar.top) / density) + 4f).coerceIn(32f, 96f)
            }
            val drop = MenuMorph.drop(p, panel.width / density, panel.height / density, pill, button, closing)
            val path = menuDropPath(drop, middle, floor, density, button, pill, fromTop)
            return path to path.getBounds()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = if (fromTop) 6.dp else 16.dp, bottom = if (fromTop) 16.dp else 12.dp)
                .onGloballyPositioned { containerX = it.positionInWindow().x; containerY = it.positionInWindow().y }
                .drawWithContent {
                    val now = outline()
                    // The shadow goes round the drop, so it never appears or vanishes as the spring settles
                    val lift = com.ios.safari.ui.components.popupShadowAlpha(colors.isDark)
                    if (now == null) {
                        if (!panel.isEmpty) {
                            val rest = Path().apply { addRoundRect(RoundRect(panel, CornerRadius(34.dp.toPx()))) }
                            drawGlassShadow(rest, lift)
                        }
                        drawContent()
                    } else if (MenuMorph.progress > 0.004f) {
                        drawGlassShadow(now.first, lift * MenuMorph.smooth(0f, 0.6f, MenuMorph.progress))
                        clipPath(now.first) { this@drawWithContent.drawContent() }
                        // The glass edge catches the light while the drop is loose
                        val edge = 1f - MenuMorph.smooth(0.85f, 1f, MenuMorph.progress)
                        drawPath(now.first, Color.Black.copy(alpha = 0.14f * edge), style = Stroke(1.4.dp.toPx()))
                        drawPath(now.first, Color.White.copy(alpha = 0.75f * edge), style = Stroke(0.7.dp.toPx()))
                    }
                },
            contentAlignment = if (fromTop) Alignment.TopCenter else Alignment.BottomCenter
        ) {
            Box(Modifier.width(270.dp).onPlaced { panel = it.boundsInParent() }) {
            LiquidGlassSurface(
                shape = shape,
                elevation = 0.dp,
                cornerRadiusDp = 34f,
                popupBlur = true,
                enableLiveBlur = com.ios.safari.ui.components.LocalBackdrop.current == null,
                tintColor = colors.popupTint,
                modifier = Modifier
                    .graphicsLayer {
                        // The glass and its rows are stretched over the drop's bounds
                        val bounds = outline()?.second ?: return@graphicsLayer
                        transformOrigin = TransformOrigin(0.5f, if (fromTop) 0f else 1f)
                        scaleX = bounds.width / panel.width
                        scaleY = bounds.height / panel.height
                        translationX = bounds.center.x - panel.center.x
                        translationY = if (fromTop) bounds.top - panel.top else bounds.bottom - panel.bottom
                    }
                    .width(270.dp)
                    .heightIn(max = 520.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Rows sharpen as the drop fills, and are gone soon after it starts back
                        .graphicsLayer {
                            val p = MenuMorph.progress
                            alpha = MenuMorph.smooth(if (closing) 0.55f else 0.3f, 0.95f, p)
                            val soft = (1f - MenuMorph.smooth(0.6f, 1f, p)) * 12.dp.toPx()
                            renderEffect = if (soft > 0.5f && android.os.Build.VERSION.SDK_INT >= 31) {
                                BlurEffect(soft, soft, TileMode.Decal)
                            } else null
                        }
                        .animateContentSize(SafariMotion.iosSpring(0.82f, 400f))
                        .iosBounce()
                        .verticalScroll(rememberScrollState(), overscrollEffect = null)
                        .padding(vertical = 8.dp)
                ) {
                    rows()
                }
            }
            }
        }
    }
}

/** The address pill's height, which the drop grows out of. */
private const val PILL = 48f

@Composable
private fun PopoverRow(
    icon: SafariIcon,
    label: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    checked: Boolean = false,
    chevron: SafariIcon? = null,
    onClick: () -> Unit
) {
    val colors = SafariTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .iosBounceClick(scalePressed = 1f, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 17.dp, vertical = if (subtitle == null) 9.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SafariGlyph(icon, colors.label, size = 18.dp, strokeWidth = 1.7f)
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = SafariTypography.body, color = colors.label)
            if (subtitle != null) Text(subtitle, style = SafariTypography.caption, color = colors.secondaryLabel)
        }
        if (checked) SafariGlyph(SafariIcon.Check, colors.label, size = 15.dp, strokeWidth = 2.4f)
        if (chevron != null) SafariGlyph(chevron, colors.secondaryLabel, size = 13.dp)
    }
}

@Composable
private fun PopoverZoomRow(percent: Int, onAdjust: (Int) -> Unit) {
    val colors = SafariTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        @Composable
        fun step(label: String, size: Int, delta: Int) = Box(
            Modifier.width(64.dp).height(40.dp).iosBounceClick { onAdjust(delta) },
            contentAlignment = Alignment.Center
        ) { Text(label, color = colors.label, fontSize = size.sp) }
        step("A", 14, -15)
        Text("$percent%", style = SafariTypography.body, color = colors.secondaryLabel)
        step("A", 22, 15)
    }
}

@Composable
private fun PopoverGroupDivider() {
    val colors = SafariTheme.colors
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp),
        thickness = 0.7.dp,
        color = colors.separator
    )
}
