package com.ios.safari.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.R
import com.ios.safari.engine.SafariController
import com.ios.safari.ui.components.*
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.sheets.rememberDefaultBrowser
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.ui.theme.screenConfiguration
import kotlinx.coroutines.launch

private const val PAGES = 5
private const val BROWSER_PAGE = 3

/** The welcome screens shown on first launch, laid out as iOS lays out its own. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(controller: SafariController) {
    val colors = SafariTheme.colors
    val settings = controller.persistedState.settings
    val landscape = screenConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val (isDefault, askDefault) = rememberDefaultBrowser()

    fun go(page: Int) {
        scope.launch { pager.animateScrollToPage(page.coerceIn(0, PAGES - 1), animationSpec = spring(dampingRatio = 1f, stiffness = 320f)) }
    }
    fun finish(link: String? = null) {
        controller.updateSettings { it.copy(onboardingDone = true) }
        if (link != null) controller.openNewTab(link, isPrivate = false, selectImmediately = true)
    }
    BackHandler {
        if (pager.currentPage > 0) go(pager.currentPage - 1) else finish()
    }
    // Android's own question has been answered: carry on
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(isDefault) { if (asked && isDefault) go(BROWSER_PAGE + 1) }

    // The glass buttons look through to this backdrop
    val backdrop = rememberBackdrop(settings.glassBlurEnabled, true)

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop).background(colors.background)) {
            Canvas(Modifier.fillMaxSize()) {
                glow(Color(0xFF53B4F8), Offset(size.width * 0.05f, size.height * 0.04f), 320.dp.toPx(), if (colors.isDark) 0.28f else 0.36f)
                glow(Color(0xFF8B7CF6), Offset(size.width, size.height * 0.96f), 300.dp.toPx(), if (colors.isDark) 0.26f else 0.24f)
            }
        }

        CompositionLocalProvider(LocalChromeBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    val footer: @Composable () -> Unit = {
                        Footer(
                            pager = pager,
                            button = when {
                                page == BROWSER_PAGE && !isDefault -> "Set as Default Browser"
                                page == PAGES - 1 -> "Start Browsing"
                                else -> "Continue"
                            },
                            onButton = {
                                when {
                                    page == BROWSER_PAGE && !isDefault -> { asked = true; askDefault() }
                                    page == PAGES - 1 -> finish()
                                    else -> go(page + 1)
                                }
                            },
                            other = if (page == BROWSER_PAGE && !isDefault) "Not Now" else null,
                            onOther = { go(page + 1) },
                            landscape = landscape
                        )
                    }
                    Page(landscape, header = { Header(page, landscape, isDefault) }, footer = footer) {
                        when (page) {
                            0 -> Features(landscape)
                            1 -> Choices(
                                listOf("compact" to "Compact", "bottom" to "Bottom", "top" to "Top"),
                                selected = settings.tabBarPosition, landscape = landscape,
                                onSelect = { id -> controller.updateSettings { it.copy(tabBarPosition = id) } }
                            ) { id -> MiniPhone(id, colors.isDark) }
                            2 -> Choices(
                                listOf("light" to "Light", "dark" to "Dark", "auto" to "Automatic"),
                                selected = settings.appearanceMode, landscape = landscape,
                                onSelect = { id -> controller.updateSettings { it.copy(appearanceMode = id) } }
                            ) { id -> MiniPhone("compact", id == "dark", split = id == "auto") }
                            PAGES - 1 -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                LinkPill("YouTube", SafariIcon.Play) { finish("https://www.youtube.com/@gadgetcue") }
                                LinkPill("Instagram", SafariIcon.Camera) { finish("https://www.instagram.com/gadgetcue/") }
                            }
                        }
                    }
                }

                if (pager.currentPage > 0) {
                    LiquidGlassCircleButton({ go(pager.currentPage - 1) }, Modifier.padding(start = 20.dp, top = 10.dp).align(Alignment.TopStart), size = 44.dp) {
                        SafariGlyph(SafariIcon.Back, colors.label)
                    }
                }
                if (pager.currentPage < PAGES - 1) {
                    LiquidGlassSurface(
                        Modifier.align(Alignment.TopEnd).padding(end = 20.dp, top = 10.dp).liquidPress().height(44.dp)
                            .clickable(remember { MutableInteractionSource() }, androidx.compose.foundation.LocalIndication.current) { finish() }
                    ) {
                        Text("Skip", style = SafariTypography.body.copy(fontWeight = FontWeight.SemiBold), color = colors.label,
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 18.dp))
                    }
                }
            }
        }
    }
}

private fun DrawScope.glow(color: Color, centre: Offset, radius: Float, alpha: Float) =
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), centre, radius), radius, centre)

/** Upright: heading, content, buttons. On its side: the heading has the left half to itself. */
@Composable
private fun Page(landscape: Boolean, header: @Composable () -> Unit, footer: @Composable () -> Unit, content: @Composable () -> Unit) {
    if (landscape) {
        Row(Modifier.fillMaxSize().padding(horizontal = 32.dp)) {
            Centred(Modifier.weight(0.8f).fillMaxHeight()) { header() }
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 24.dp, top = 58.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Centred(Modifier.weight(1f).fillMaxWidth()) { content() }
                footer()
            }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(start = 30.dp, end = 30.dp, top = 64.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Scrolls on a short screen or with large text
            Centred(Modifier.weight(1f).fillMaxWidth()) {
                header()
                Spacer(Modifier.height(36.dp))
                content()
            }
            footer()
        }
    }
}

/** Centres its content in the room there is, and scrolls it when there is not enough. */
@Composable
private fun Centred(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
private fun Header(page: Int, landscape: Boolean, isDefault: Boolean) {
    val colors = SafariTheme.colors
    val gap = if (landscape) 16.dp else 24.dp
    if (page == 0 || page == BROWSER_PAGE || page == PAGES - 1) {
        AppIcon(if (page == BROWSER_PAGE && !landscape) 120.dp else 96.dp)
        Spacer(Modifier.height(gap))
    }
    val gradient = Brush.horizontalGradient(
        if (colors.isDark) listOf(Color(0xFF53B4F8), Color(0xFFA79BFF)) else listOf(Color(0xFF007AFF), Color(0xFF7A5CF0))
    )
    val title = TextStyle(
        fontSize = if (landscape) 28.sp else 34.sp, lineHeight = if (landscape) 34.sp else 40.sp,
        fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, color = colors.label, textAlign = TextAlign.Center
    )
    Text(
        buildAnnotatedString {
            when (page) {
                0 -> append("Welcome to\nSafari")
                1 -> append("Choose your\ntab bar")
                2 -> append("Pick an\nappearance")
                BROWSER_PAGE -> append(if (isDefault) "Safari is your\ndefault browser" else "Make Safari your\ndefault browser")
                else -> {
                    append("Brought to you by\n")
                    withStyle(SpanStyle(brush = gradient)) { append("GadgetCue") }
                }
            }
        },
        style = title
    )
    val subtitle = when (page) {
        1 -> "You can change this any time in Settings."
        2 -> "Automatic follows your phone."
        BROWSER_PAGE -> "Links from other apps will open here."
        PAGES - 1 -> "Thank you for using Safari."
        else -> return
    }
    Spacer(Modifier.height(12.dp))
    Text(subtitle, style = SafariTypography.callout, color = colors.secondaryLabel, textAlign = TextAlign.Center)
}

/** The app's compass on its tile, in the appearance being shown. */
@Composable
private fun AppIcon(size: Dp) {
    val dark = SafariTheme.colors.isDark
    val shape = RoundedCornerShape(size * 0.23f)
    Box(
        Modifier.size(size).shadow(14.dp, shape, spotColor = Color(0xFF143C8C), ambientColor = Color(0xFF143C8C)).clip(shape)
            .background(Brush.verticalGradient(if (dark) listOf(Color(0xFF2C2C2E), Color(0xFF111113)) else listOf(Color.White, Color(0xFFF5F6F8)))),
        contentAlignment = Alignment.Center
    ) {
        // The launcher drawing keeps a margin for Android's masks, which is cut away here
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
    }
}

@Composable
private fun Features(landscape: Boolean) {
    val colors = SafariTheme.colors
    Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(if (landscape) 14.dp else 26.dp)) {
        listOf(
            Triple(SafariIcon.Shield, "Private by design", "Trackers and ads are blocked, and private tabs can be locked."),
            Triple(SafariIcon.Tabs, "Tabs, your way", "Tab groups, a fluid overview and a sidebar in landscape."),
            Triple(SafariIcon.Download, "Downloads built in", "Pause, resume and find your files in one place.")
        ).forEach { (icon, name, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                SafariGlyph(icon, colors.accent, size = 34.dp)
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(name, style = SafariTypography.headline, color = colors.label)
                    Text(text, style = SafariTypography.subheadline, color = colors.secondaryLabel)
                }
            }
        }
    }
}

/** Pictures side by side, one of them ticked, as in iOS's Display & Brightness. */
@Composable
private fun Choices(
    options: List<Pair<String, String>>, selected: String, landscape: Boolean,
    onSelect: (String) -> Unit, picture: @Composable (String) -> Unit
) {
    val colors = SafariTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(if (landscape) 28.dp else 16.dp)) {
        options.forEach { (id, name) ->
            val on = id == selected
            Column(
                Modifier.iosBounceClick(scalePressed = 0.96f) { onSelect(id) }.semantics { this.selected = on; role = Role.RadioButton },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (landscape) 8.dp else 12.dp)
            ) {
                val shape = RoundedCornerShape(20.dp)
                Box(Modifier.size(if (landscape) 86.dp else 94.dp, if (landscape) 138.dp else 190.dp)
                    .border(if (on) 3.dp else 1.dp, if (on) colors.accent else colors.separator, shape).clip(shape)) { picture(id) }
                Text(name, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.Medium), color = colors.label)
                if (!landscape) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape)
                            .then(if (on) Modifier.background(colors.accent) else Modifier.border(2.dp, colors.tertiaryLabel, CircleShape)),
                        contentAlignment = Alignment.Center
                    ) { if (on) SafariGlyph(SafariIcon.Check, Color.White, size = 16.dp, strokeWidth = 3f) }
                }
            }
        }
    }
}

/** A tiny phone showing where the bar goes, or what an appearance looks like. */
@Composable
private fun MiniPhone(bar: String, dark: Boolean, split: Boolean = false) {
    Canvas(Modifier.fillMaxSize()) {
        fun rect(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) = drawRoundRect(
            color, Offset(x, y), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(r)
        )
        val w = size.width
        val h = size.height
        val side = 12.dp.toPx()
        drawRect(if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7))
        // Automatic is half of each
        if (split) drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.95f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(w * 0.15f, h); close()
        }, Color(0xFF1C1C1E))
        val ink = Color(0xFF8E8E93).copy(alpha = 0.45f)
        rect(ink, side, h * 0.15f, w * 0.55f, 6.dp.toPx(), 3.dp.toPx())
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xCC53B4F8), Color(0xCC8B7CF6)), Offset(side, h * 0.22f), Offset(w - side, h * 0.47f)),
            Offset(side, h * 0.22f), androidx.compose.ui.geometry.Size(w - side * 2, h * 0.25f), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
        )
        rect(ink, side, h * 0.54f, w * 0.7f, 6.dp.toPx(), 3.dp.toPx())
        rect(ink, side, h * 0.60f, w * 0.45f, 6.dp.toPx(), 3.dp.toPx())
        val pill = if (split) Color(0xFF8E8E93) else if (dark) Color(0xFF3A3A3C) else Color.White
        val tall = 18.dp.toPx()
        val y = when (bar) {
            "top" -> 8.dp.toPx()
            "bottom" -> h - tall - 20.dp.toPx()
            else -> h - tall - 7.dp.toPx()
        }
        rect(Color.Black.copy(alpha = 0.14f), 10.dp.toPx(), y + 2.dp.toPx(), w - 20.dp.toPx(), tall, tall / 2)
        rect(pill, 10.dp.toPx(), y, w - 20.dp.toPx(), tall, tall / 2)
        if (bar != "compact") repeat(4) { i ->
            rect(ink, 20.dp.toPx() + i * (w - 48.dp.toPx()) / 3, h - 11.dp.toPx(), 8.dp.toPx(), 4.dp.toPx(), 2.dp.toPx())
        }
    }
}

@Composable
private fun LinkPill(name: String, icon: SafariIcon, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    LiquidGlassSurface(
        Modifier.liquidPress().height(48.dp)
            .clickable(remember { MutableInteractionSource() }, androidx.compose.foundation.LocalIndication.current, onClick = onClick)
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            SafariGlyph(icon, colors.label)
            Spacer(Modifier.width(9.dp))
            Text(name, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
        }
    }
}

/** Page dots, the blue glass button and, under it, the way past without doing it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Footer(
    pager: PagerState, button: String, onButton: () -> Unit, other: String?, onOther: () -> Unit, landscape: Boolean
) {
    val colors = SafariTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(PAGES) { i ->
            val on = i == pager.currentPage
            val width by animateDpAsState(if (on) 22.dp else 7.dp, spring(stiffness = 500f), label = "dot")
            Box(Modifier.size(width, 7.dp).clip(CircleShape).background(if (on) colors.accent else colors.tertiaryLabel))
        }
    }
    Spacer(Modifier.height(if (landscape) 10.dp else 18.dp))
    LiquidGlassSurface(
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().liquidPress().height(if (landscape) 48.dp else 54.dp)
            .clickable(remember { MutableInteractionSource() }, androidx.compose.foundation.LocalIndication.current, onClick = onButton),
        tintColor = colors.accent,
        borderColor = Color.White.copy(alpha = 0.3f),
        enableLiveBlur = false
    ) {
        Box(Modifier.matchParentSize().background(colors.accent))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.55f to Color.Transparent)))
        Text(button, style = SafariTypography.headline, color = Color.White, modifier = Modifier.align(Alignment.Center))
    }
    // Kept when empty, so the main button does not move from page to page
    Box(Modifier.height(if (landscape) 34.dp else 44.dp), contentAlignment = Alignment.Center) {
        if (other != null) Text(
            other, style = SafariTypography.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent,
            modifier = Modifier.iosBounceClick(onClick = onOther).padding(horizontal = 16.dp, vertical = 6.dp)
        )
    }
}
