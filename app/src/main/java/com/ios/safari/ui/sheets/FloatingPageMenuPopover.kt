package com.ios.safari.ui.sheets

import com.ios.safari.ui.components.liquidPress
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var page by remember(visible) { mutableStateOf(MenuPage.ROOT) }
    val origin = TransformOrigin(0.16f, if (fromTop) 0f else 1f)
    val shape = RoundedCornerShape(34.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(130))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.08f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.2f, transformOrigin = origin, animationSpec = SafariMotion.iosSpring(0.72f, 420f)),
        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.3f, transformOrigin = origin, animationSpec = SafariMotion.iosSpring(0.9f, 500f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = if (fromTop) 64.dp else 16.dp, bottom = if (fromTop) 16.dp else 74.dp, start = 14.dp),
            contentAlignment = if (fromTop) Alignment.TopStart else Alignment.BottomStart
        ) {
            LiquidGlassSurface(
                shape = shape,
                elevation = 32.dp,
                cornerRadiusDp = 34f,
                popupBlur = true,
                enableLiveBlur = com.ios.safari.ui.components.LocalBackdrop.current == null,
                tintColor = if (colors.isDark) Color(0xD91C1E24) else Color(0xD9F6F6F8),
                modifier = Modifier
                    .liquidPress(grow = 1.015f)
                    .fillMaxWidth(0.76f)
                    .widthIn(min = 256.dp, max = 286.dp)
                    .heightIn(max = 560.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val forward = targetState != MenuPage.ROOT
                        (slideInHorizontally(SafariMotion.iosSpring(0.86f, 420f)) { if (forward) it else -it / 3 } + fadeIn(tween(160)))
                            .togetherWith(slideOutHorizontally(SafariMotion.iosSpring(0.86f, 420f)) { if (forward) -it / 3 else it } + fadeOut(tween(120)))
                            .using(SizeTransform(clip = true) { _, _ -> SafariMotion.iosSpring(0.82f, 400f) })
                    },
                    label = "pageMenu"
                ) { current ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        fun run(action: () -> Unit): () -> Unit = { onDismiss(); action() }
                        if (current != MenuPage.ROOT) {
                            PopoverRow(SafariIcon.Back, current.title) { page = MenuPage.ROOT }
                            PopoverGroupDivider()
                        }
                        when (current) {
                            MenuPage.ROOT -> {
                                // iOS 27 lists every control in one scrolling menu
                                PopoverRow(SafariIcon.Reader, if (tab.isReaderMode) "Hide Reader" else "Show Reader", onClick = run(onToggleReader))
                                PopoverRow(SafariIcon.Waveform, "Listen to Page", onClick = run(onListenToPage))
                                PopoverRow(SafariIcon.Translate, "Translate", submenu = true) { page = MenuPage.TRANSLATE }
                                PopoverRow(SafariIcon.Search, "Find on Page", onClick = onFindOnPage)
                                PopoverRow(SafariIcon.Reader, "Highlights", onClick = onSummarize)
                                PopoverRow(SafariIcon.Puzzle, "Extensions", onClick = onExtensions)
                                PopoverRow(SafariIcon.Download, "Downloads", onClick = onDownloads)
                                PopoverGroupDivider()
                                PopoverRow(SafariIcon.Share, "Share", onClick = run(onShare))
                                PopoverRow(SafariIcon.BookmarkRibbon, "Add to Favorites", onClick = run(onQuickAddBookmark))
                                PopoverRow(SafariIcon.AddBookmark, "Add Bookmark to...", onClick = onAddBookmarkTo)
                                PopoverRow(SafariIcon.Glasses, "Add to Reading List", onClick = run(onAddToReadingList))
                                PopoverRow(SafariIcon.Mobile, "Add to Home Screen", onClick = run(onAddToHomeScreen))
                                PopoverRow(SafariIcon.Tabs, if (tab.isPinned) "Unpin Tab" else "Pin Tab", onClick = run(onTogglePin))
                                if (canWatch) {
                                    PopoverRow(SafariIcon.Eye, if (watchHours == null) "Notify Me" else "Notify Me: On", submenu = true) { page = MenuPage.NOTIFY }
                                }
                                PopoverGroupDivider()
                                PopoverZoomRow(zoomPercent, onAdjustZoom)
                                PopoverRow(
                                    if (tab.isDesktopMode) SafariIcon.Mobile else SafariIcon.Desktop,
                                    if (tab.isDesktopMode) "Request Mobile Website" else "Request Desktop Website",
                                    onClick = run(onToggleDesktop)
                                )
                                PopoverRow(SafariIcon.MoonStars, if (isAdaptiveDarkActive) "Adaptive Dark: On" else "Adaptive Dark: Off", onClick = onToggleAdaptiveDark)
                                PopoverRow(SafariIcon.EyeSlash, "Hide Distracting Items", onClick = onHideDistractions)
                                if (hiddenItemsCount > 0) {
                                    PopoverRow(SafariIcon.Eye, "Show Hidden ($hiddenItemsCount)", onClick = run(onRestoreDistractions))
                                }
                                PopoverRow(
                                    SafariIcon.ShieldBan,
                                    if (isAdBlockPaused) "Blocker: Paused" else "Blocker: On ($blockedOnPageCount)",
                                    onClick = onToggleAdBlockSite
                                )
                                PopoverGroupDivider()
                                PopoverRow(SafariIcon.Copy, "Print", onClick = run(onPrint))
                                PopoverRow(SafariIcon.LockShield, "Privacy Report", onClick = onOpenPrivacyReport)
                                PopoverRow(SafariIcon.Puzzle, "Settings", onClick = onOpenSettings)
                            }
                            MenuPage.TRANSLATE -> {
                                listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French", "de" to "German", "ja" to "Japanese").forEach { (code, label) ->
                                    PopoverRow(SafariIcon.Translate, label, onClick = run { onTranslate(code) })
                                }
                            }
                            MenuPage.NOTIFY -> {
                                listOf(1 to "Check hourly", 24 to "Check daily", 168 to "Check weekly").forEach { (hours, label) ->
                                    PopoverRow(SafariIcon.Eye, label, accentDot = if (watchHours == hours) Color(0xFF30D158) else null, onClick = run { onSetWatch(hours) })
                                }
                                if (watchHours != null) PopoverRow(SafariIcon.Stop, "Turn Off", onClick = run { onSetWatch(null) })
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class MenuPage(val title: String) {
    ROOT(""), TRANSLATE("Translate"), NOTIFY("Notify Me")
}

@Composable
private fun PopoverRow(
    icon: SafariIcon,
    label: String,
    accentDot: Color? = null,
    submenu: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SafariTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosBounceClick(scalePressed = 0.96f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SafariGlyph(icon, colors.label, size = 19.dp, strokeWidth = 1.9f)
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = SafariTypography.callout.copy(fontWeight = FontWeight.Medium),
            color = colors.label,
            modifier = Modifier.weight(1f)
        )
        if (accentDot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(accentDot))
        }
        if (submenu) Text("\u203A", color = colors.secondaryLabel, fontSize = 20.sp)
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
