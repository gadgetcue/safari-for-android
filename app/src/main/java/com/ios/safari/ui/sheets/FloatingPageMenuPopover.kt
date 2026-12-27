package com.ios.safari.ui.sheets

import com.ios.safari.util.BrowserUtils
import com.ios.safari.engine.ContentBlocker
import com.ios.safari.ui.components.stiffness
import com.ios.safari.ui.components.MenuGrow
import com.ios.safari.ui.components.liquidPress
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import com.ios.safari.ui.components.TabsMenuModel
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.EnterExitState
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
import androidx.compose.ui.draw.blur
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
    val origin = TransformOrigin(0.5f, if (fromTop) 0f else 1f)
    val shape = RoundedCornerShape(34.dp)
    val context = androidx.compose.ui.platform.LocalContext.current
    // Siri's place is taken by whichever assistant the phone uses
    val askAssistant: () -> Unit = {
        runCatching {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VOICE_COMMAND).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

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

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(30)),
        exit = fadeOut(tween(70, delayMillis = CLOSE_MS - 70))
    ) {
        // A drop leaves the address bar, lifts, and spreads into the menu. The springs are fitted to
        // Safari's own, measured frame by frame: height leads, width follows and lands harder.
        val widthGrown by transition.animateFloat(
            transitionSpec = {
                if (targetState == EnterExitState.Visible) springTween(400, 820f, 0.76f, delay = 40)
                else springTween(CLOSE_MS, 320f, 1f)
            }, label = "menuWidth"
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val heightGrown by transition.animateFloat(
            transitionSpec = {
                if (targetState == EnterExitState.Visible) springTween(450, 280f, 0.7f) else springTween(CLOSE_MS, 320f, 1f)
            }, label = "menuHeight"
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val width = START_WIDTH + (1f - START_WIDTH) * widthGrown
        val height = START_HEIGHT + (1f - START_HEIGHT) * heightGrown
        // The rows come into focus just after the glass has grown, and leave before it shrinks
        val focus by transition.animateFloat(
            transitionSpec = {
                if (targetState == EnterExitState.Visible) tween(90, delayMillis = 110) else tween(60)
            }, label = "menuFocus"
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = if (fromTop) 6.dp else 16.dp, bottom = if (fromTop) 16.dp else 12.dp),
            contentAlignment = if (fromTop) Alignment.TopCenter else Alignment.BottomCenter
        ) {
            LiquidGlassSurface(
                shape = shape,
                elevation = 32.dp,
                cornerRadiusDp = 34f,
                popupBlur = true,
                enableLiveBlur = com.ios.safari.ui.components.LocalBackdrop.current == null,
                tintColor = colors.popupTint,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = width
                        scaleY = height
                        transformOrigin = origin
                        // It starts left of centre, by the page menu button, and lifts clear on the way
                        val lift = kotlin.math.sin(Math.PI.toFloat() * heightGrown.coerceIn(0f, 1f))
                        translationX = -62.dp.toPx() * (1f - widthGrown.coerceIn(0f, 1f))
                        translationY = (if (fromTop) 1f else -1f) * 55.dp.toPx() * lift
                        if (heightGrown < 0.995f || widthGrown < 0.995f) {
                            clip = true
                            this.shape = DropletShape(
                                width, height, heightGrown.coerceIn(0f, 1f), 34.dp.toPx(), if (fromTop) 0f else 22.dp.toPx()
                            )
                        }
                    }
                    .width(250.dp)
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
                        .graphicsLayer { alpha = focus }
                        .blur(((1f - focus) * 10f).dp)
                        .animateContentSize(SafariMotion.iosSpring(0.82f, 400f))
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    fun run(action: () -> Unit): () -> Unit = { onDismiss(); action() }
                    fun toggle(id: String) { open = if (open == id) "" else id; inner = "" }
                    // Everything but the unfolded submenu steps back
                    fun dim(id: String) = Modifier.alpha(if (open.isEmpty() || open == id) 1f else 0.7f)

                    @Composable
                    fun submenu(id: String, icon: SafariIcon, label: String, subtitle: String? = null, content: @Composable () -> Unit) {
                        val expanded = open == id
                        Column(
                            dim(id).then(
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
            }
        }
    }
}

private const val START_WIDTH = 0.4f
private const val START_HEIGHT = 0.09f
private const val CLOSE_MS = 290

/** A damped spring from 0 to 1 as an easing, so it can also be given a delay. */
private fun springTween(millis: Int, stiffness: Float, damping: Float, delay: Int = 0) =
    tween<Float>(millis, delay, androidx.compose.animation.core.Easing { fraction ->
        if (fraction >= 1f) 1f else {
            val t = fraction * millis / 1000f
            val w = kotlin.math.sqrt(stiffness)
            if (damping < 1f) {
                val wd = w * kotlin.math.sqrt(1f - damping * damping)
                1f - kotlin.math.exp(-damping * w * t) *
                    (kotlin.math.cos(wd * t) + damping * w / wd * kotlin.math.sin(wd * t))
            } else {
                1f - kotlin.math.exp(-w * t) * (1f + w * t)
            }
        }
    })

/**
 * The menu's outline while it grows: a round drop with a tail back to the bar, settling into the
 * card's corners. The layer is scaled by [sx] and [sy], so lengths are divided by them to hold
 * their shape on screen.
 */
private class DropletShape(val sx: Float, val sy: Float, val grown: Float, val cardRadius: Float, val tail: Float) :
    androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline {
        val round = minOf(size.width * sx, size.height * sy) / 2f
        val radius = round + (cardRadius - round) * grown
        val length = tail * (1f - grown) / sy
        val bottom = size.height - length
        val path = androidx.compose.ui.graphics.Path()
        path.addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                0f, 0f, size.width, bottom,
                androidx.compose.ui.geometry.CornerRadius(radius / sx, minOf(radius / sy, bottom / 2f))
            )
        )
        if (length > 0f) {
            val w = size.width
            path.moveTo(w * 0.3f, bottom - length)
            path.cubicTo(w * 0.5f, bottom, w * 0.58f, bottom, w * 0.66f, size.height)
            path.cubicTo(w * 0.7f, bottom, w * 0.75f, bottom - length * 0.5f, w * 0.85f, bottom - length)
            path.close()
        }
        return androidx.compose.ui.graphics.Outline.Generic(path)
    }
}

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
            .iosBounceClick(scalePressed = 0.96f, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 17.dp, vertical = if (subtitle == null) 9.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SafariGlyph(icon, colors.label, size = 18.dp, strokeWidth = 1.7f)
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = SafariTypography.callout, color = colors.label)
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
        Text("$percent%", style = SafariTypography.callout, color = colors.secondaryLabel)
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
