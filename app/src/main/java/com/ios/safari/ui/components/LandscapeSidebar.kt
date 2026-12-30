package com.ios.safari.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ios.safari.data.TabItem
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils
import com.ios.safari.util.SidebarTabs

private val NARROW = 60.dp
private val ROW = 38.dp
private val GAP = 4.dp

/** How far a camera cut-out or navigation buttons reach in from the left. */
@Composable
internal fun leftInset(): Dp {
    val insets = WindowInsets.displayCutout.union(WindowInsets.navigationBars)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return with(density) { insets.getLeft(density, direction).toDp() }
}

/** The room the sidebar takes: none while hidden. */
@Composable
fun sidebarWidth(state: String): Dp {
    val screen = LocalConfiguration.current.screenWidthDp
    val open = (screen * 0.28f).dp.coerceIn(200.dp, 260.dp)
    return when (state) {
        "open" -> open + leftInset()
        "narrow" -> NARROW + leftInset()
        else -> 0.dp
    }
}

/**
 * Safari's sidebar of tabs on iPad. Open it lists titles; narrow it is a rail of site icons. Tabs of one
 * site gather under a heading, and a glass capsule slides to whichever tab is open.
 */
@Composable
fun LandscapeSidebar(
    state: String,
    visible: Boolean,
    groupName: String,
    tabs: List<TabItem>,
    activeId: String,
    faviconsByTab: Map<String, Bitmap>,
    faviconsByHost: Map<String, Bitmap>,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onHide: () -> Unit,
    onResize: () -> Unit,
    onGroupName: () -> Unit,
    onBookmarks: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    // Shown under the tabs while the sidebar is wide
    library: SidebarLibrary? = null,
    // The open web page's colour, which the sidebar's glass picks up a little of
    page: Color? = null,
    // Held upright it only opens and closes
    resizable: Boolean = true,
    // The width the page beside it is making room for. Following that very value keeps the two edges
    // together; a second animation of the same shape can start frames behind and leave a gap
    follow: Dp? = null
) {
    // Narrow, a touch on the open tab floats the titles over the page without moving it
    var peek by remember { mutableStateOf(false) }
    if (state != "narrow") peek = false
    // It goes back by itself: soon after another tab is picked, later if nothing is
    var peekedAt by remember { mutableStateOf("") }
    LaunchedEffect(peek, activeId) {
        if (peek) {
            kotlinx.coroutines.delay(if (activeId == peekedAt) 4000L else 900L)
            peek = false
        }
    }
    val inset = leftInset()
    val open = sidebarWidth("open")
    val closed = sidebarWidth("narrow")
    var tabsOpen by rememberSaveable { mutableStateOf(true) }
    val target = when {
        state == "hidden" -> 0.dp
        peek -> open
        state == "narrow" -> closed
        else -> open
    }
    // It slides out rather than vanishing, keeping the shape it had
    var shape by remember { mutableStateOf("open") }
    if (state != "hidden") shape = state
    val own by animateDpAsState(target, sidebarSpring(), label = "sidebar")
    // Narrow, its titles float out without the page moving, so it goes by itself
    val width = if (follow != null && state != "narrow") follow else own
    if (!visible || width < 1.dp) return  // also keeps an overshooting spring from going below nothing

    val colors = SafariTheme.colors
    // While titles float in or out, the sidebar is as wide as it shows and its rows stretch with it
    val floating = shape == "narrow" && width > closed + 1.dp
    val narrow = shape == "narrow" && !peek && width < closed + 44.dp
    val full = when {
        shape != "narrow" -> open
        floating -> width
        else -> closed
    }
    val fill by androidx.compose.animation.animateColorAsState(
        sidebarFill(colors.isDark, page?.let { it.luminance() >= 0.45f }, floating),
        androidx.compose.animation.core.tween(350),
        label = "sidebarFill"
    )
    if (peek) androidx.activity.compose.BackHandler { peek = false }
    val chosen = remember { mutableStateMapOf<String, Boolean>() }
    val entries = SidebarTabs.entries(tabs, activeId, chosen)

    // Floating titles cover the toolbar's buttons rather than sit under them
    Box(modifier.then(if (floating) Modifier.zIndex(1f) else Modifier).width(width).fillMaxHeight().clipToBounds()) {
        // Laid out at its full width and held by its right edge, so nothing reflows while it slides.
        // It has to be let past the narrower box, or it is squeezed and its edge trails the page's
        Box(
            Modifier
                .wrapContentWidth(Alignment.End, unbounded = true)
                .width(full)
                .fillMaxHeight()
                .background(fill)
        ) {
            Column(
                Modifier.fillMaxHeight().fillMaxWidth().statusBarsPadding().navigationBarsPadding()
                    .padding(start = inset + 8.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
                horizontalAlignment = if (narrow) Alignment.CenterHorizontally else Alignment.Start
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SidebarButton(SafariIcon.VerticalTabs, "Hide Sidebar", flat = floating, onLongClick = onBookmarks, onClick = onHide)
                }
                // The rows are capsules, so what lights up under a finger or a focus is one too
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides IosIndication.SidebarRow) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
                    val scroll = rememberScrollState()
                    val at = SidebarTabs.highlighted(entries, activeId)
                    KeepInSight(scroll, at, maxHeight)
                    Column(Modifier.fillMaxWidth().iosBounce().verticalScroll(scroll, overscrollEffect = null)) {
                        // The open tabs fold under their heading, as on the Mac. The narrow rail has no headings.
                        val wide = !narrow && library != null
                        if (wide) Section(
                            when {
                                library?.isPrivate == true -> "Private"
                                groupName == "Tabs" -> if (tabs.size == 1) "1 Tab" else "${tabs.size} Tabs"
                                else -> groupName
                            },
                            tabsOpen, { tabsOpen = !tabsOpen }
                        ) {}
                        androidx.compose.animation.AnimatedVisibility(
                            !wide || tabsOpen,
                            enter = androidx.compose.animation.expandVertically(sidebarSpring(), expandFrom = Alignment.Top) + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkVertically(sidebarSpring(), shrinkTowards = Alignment.Top) + androidx.compose.animation.fadeOut()
                        ) {
                        Box(Modifier.fillMaxWidth()) {
                            GroupBackings(entries, narrow)
                            if (at >= 0) {
                                val y by animateDpAsState((ROW + GAP) * at, spring(dampingRatio = 0.78f, stiffness = 420f), label = "openTab")
                                val pill = Modifier.offset(y = y).align(Alignment.TopCenter)
                                    .then(if (narrow) Modifier.size(ROW) else Modifier.fillMaxWidth().height(ROW))
                                // Floating, the glass would show the page under the sidebar rather than the
                                // sidebar it sits on, dark under one half and light under the other
                                if (floating) Box(pill.clip(CircleShape).background(colors.label.copy(alpha = 0.16f)))
                                else LiquidGlassSurface(shape = CircleShape, elevation = 6.dp, modifier = pill) {}
                            }
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GAP), horizontalAlignment = Alignment.CenterHorizontally) {
                                entries.forEach { entry ->
                                    when (entry) {
                                        is SidebarTabs.Site -> SiteRow(entry, narrow) { chosen[entry.site] = !entry.expanded }
                                        is SidebarTabs.Page -> PageRow(
                                            tab = entry.tab,
                                            active = entry.tab.id == activeId,
                                            narrow = narrow,
                                            favicon = faviconsByTab[entry.tab.id] ?: faviconsByHost[BrowserUtils.extractHost(entry.tab.url)],
                                            onSelect = {
                                                if (shape == "narrow" && entry.tab.id == activeId) {
                                                    peekedAt = activeId
                                                    peek = !peek
                                                }
                                                else onSelect(entry.tab.id)
                                            },
                                            onClose = { onClose(entry.tab.id) }
                                        )
                                    }
                                }
                            }
                        }
                        }
                        if (!narrow && library != null) LibrarySections(library)
                    }
                }
                }
                // Settings sits at the very bottom: under the resize button on the rail, across from it when wide
                val resize = @Composable {
                    if (resizable) SidebarButton(
                        if (narrow) SafariIcon.Expand else SafariIcon.Shrink,
                        if (narrow) "Widen Sidebar" else "Narrow Sidebar",
                        flat = floating,
                        onClick = { peek = false; onResize() }
                    )
                }
                val settings = @Composable {
                    SidebarButton(SafariIcon.Gear, "Settings", flat = floating, onClick = { peek = false; onSettings() })
                }
                if (narrow) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { resize(); settings() }
                else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { resize(); settings() }
            }
            Box(Modifier.align(Alignment.CenterEnd).width(1.dp).fillMaxHeight().background(colors.label.copy(alpha = 0.12f)))
        }
    }
}

/**
 * The sidebar's colour, measured from Safari on iPad. Dark, it lifts from the Start Page's black
 * to a lighter grey beside a light page, and floating over one it is lighter still. Light does the
 * reverse over a dark page. [light] is null where there is no web page.
 */
internal fun sidebarFill(dark: Boolean, light: Boolean?, floating: Boolean): Color = when {
    dark && light == true -> if (floating) Color(0xFF6E6E71) else Color(0xFF403F42)
    dark -> if (floating) Color(0xFF38373B) else Color(0xFF323135)
    light == false -> if (floating) Color(0xFFCBCBD0) else Color(0xFFDEDEE2)
    else -> if (floating) Color(0xFFF7F7F9) else Color(0xFFF2F2F5)
}

/** Scrolls the list just enough to show the open tab when it changes. */
@Composable
private fun KeepInSight(scroll: ScrollState, at: Int, height: Dp) {
    val density = LocalDensity.current
    LaunchedEffect(at, height) {
        if (at < 0) return@LaunchedEffect
        val top = with(density) { ((ROW + GAP) * at).roundToPx() }
        val bottom = top + with(density) { ROW.roundToPx() }
        val shown = with(density) { height.roundToPx() }
        if (top < scroll.value) scroll.animateScrollTo(top)
        else if (bottom > scroll.value + shown) scroll.animateScrollTo(bottom - shown)
    }
}

/** The grey capsule a site's heading and, when open, its tabs sit in. */
@Composable
private fun GroupBackings(entries: List<SidebarTabs.Entry>, narrow: Boolean) {
    val fill = SafariTheme.colors.label.copy(alpha = 0.08f)
    entries.forEachIndexed { index, entry ->
        if (entry !is SidebarTabs.Site) return@forEachIndexed
        val rows = if (entry.expanded) entry.tabs.size + 1 else 1
        Box(
            Modifier.offset(y = (ROW + GAP) * index)
                .fillMaxWidth()
                .height((ROW + GAP) * rows - GAP)
                .padding(horizontal = if (narrow) 3.dp else 0.dp)
                .clip(RoundedCornerShape(ROW / 2))
                .background(fill)
        )
    }
}

@Composable
private fun SiteRow(entry: SidebarTabs.Site, narrow: Boolean, onToggle: () -> Unit) {
    val colors = SafariTheme.colors
    Row(
        (if (narrow) Modifier.size(ROW) else Modifier.fillMaxWidth().height(ROW)).clip(CircleShape)
            .semantics { contentDescription = "${entry.site}, ${entry.tabs.size} tabs" }
            .iosBounceClick { onToggle() }
            .padding(horizontal = if (narrow) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (narrow) Arrangement.Center else Arrangement.spacedBy(4.dp)
    ) {
        val bold = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (!narrow) Text(entry.site, modifier = Modifier.weight(1f), style = bold, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${entry.tabs.size}", style = bold, color = colors.label)
        SafariGlyph(if (entry.expanded) SafariIcon.ChevronDown else SafariIcon.ChevronRight, colors.secondaryLabel, size = 11.dp)
    }
}

@Composable
private fun PageRow(
    tab: TabItem,
    active: Boolean,
    narrow: Boolean,
    favicon: Bitmap?,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val colors = SafariTheme.colors
    val title = if (tab.isStartPage) "Start Page" else tab.title.ifBlank { tab.url }
    Row(
        // On the rail a row is a circle, the same as the glass under the open tab
        (if (narrow) Modifier.size(ROW) else Modifier.fillMaxWidth().height(ROW)).clip(CircleShape)
            .semantics {
                role = Role.Tab
                selected = active
                contentDescription = title
            }
            .iosBounceClick { onSelect() }
            .padding(horizontal = if (narrow) 0.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (narrow) Arrangement.Center else Arrangement.spacedBy(6.dp)
    ) {
        // Open and wide, the icon of the current tab gives way to its close button
        val closes = active && !narrow
        Box(
            Modifier.size(26.dp).clip(CircleShape).then(if (closes) Modifier.iosBounceClick { onClose() } else Modifier),
            contentAlignment = Alignment.Center
        ) {
            when {
                closes -> SafariGlyph(SafariIcon.CloseCircle, colors.label, size = 16.dp)
                tab.isStartPage -> SafariGlyph(SafariIcon.Grid3x3, colors.label, size = 15.dp)
                else -> SiteMonogramAvatar(title = tab.title, url = tab.url, size = 17.dp, cornerRadius = 4.dp, favicon = favicon)
            }
        }
        if (!narrow) Text(
            title,
            modifier = Modifier.weight(1f),
            style = SafariTypography.caption.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.sp),
            color = colors.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A round glass button of the sidebar, the same glass and touch as the toolbar's. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SidebarButton(
    icon: SafariIcon,
    label: String,
    onLongClick: (() -> Unit)? = null,
    // Floating, glass would take its colour from the page under the sidebar, so a plain circle stands in
    flat: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val face: @Composable () -> Unit = {
        Box(
            Modifier.size(42.dp).clip(CircleShape)
                .semantics { contentDescription = label }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick?.let { held -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); held() } }
                ),
            contentAlignment = Alignment.Center
        ) {
            SafariGlyph(icon, SafariTheme.colors.toolbarIcon, size = 19.dp)
        }
    }
    if (flat) Box(Modifier.liquidPress().clip(CircleShape).background(SafariTheme.colors.label.copy(alpha = 0.12f))) { face() }
    else LiquidGlassSurface(shape = CircleShape, elevation = 10.dp, modifier = Modifier.liquidPress()) { face() }
}
