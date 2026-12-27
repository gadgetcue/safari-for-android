package com.ios.safari.ui.sheets

import kotlinx.coroutines.delay
import com.ios.safari.ui.theme.popupTint
import com.ios.safari.ui.components.LocalBackdrop
import com.ios.safari.ui.components.LiquidGlassSurface
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Animatable
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.ios.safari.data.TabItem
import com.ios.safari.util.BrowserUtils
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.SiteMonogramAvatar
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Safari's "Send As" choices. */
enum class SendAs(val label: String, val mime: String, val extension: String) {
    AUTOMATIC("Automatic", "text/plain", ""),
    PDF("PDF", "application/pdf", "pdf"),
    ARCHIVE("Web Archive", "multipart/related", "mht")
}

private class Target(val label: String, val component: ComponentName, val icon: ImageBitmap)

/** The apps on this phone that accept [mime]. */
private fun targets(context: Context, mime: String): List<Target> {
    val manager = context.packageManager
    return manager.queryIntentActivities(Intent(Intent.ACTION_SEND).setType(mime), 0)
        .filter { it.activityInfo.packageName != context.packageName && it.activityInfo.exported }
        .map {
            Target(
                it.loadLabel(manager).toString(),
                ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                it.loadIcon(manager).toBitmap(144, 144).asImageBitmap()
            )
        }
}

/**
 * Safari's share sheet: the page, the apps that can take it, the round actions, and the rest of the
 * list once "View More" is tapped. [export] writes the page to a file for PDF and Web Archive.
 */
@Composable
fun ShareSheetContent(
    tab: TabItem,
    favicon: Bitmap?,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    export: (SendAs, File, (Boolean) -> Unit) -> Unit,
    onCopyLink: () -> Unit,
    onAddReadingList: () -> Unit,
    onAddBookmark: () -> Unit,
    onAddBookmarkTo: () -> Unit,
    onAddFavorite: () -> Unit,
    onFindOnPage: () -> Unit,
    onCreateQrCode: () -> Unit,
    onPrint: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleDesktop: () -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    var sendAs by remember { mutableStateOf(SendAs.AUTOMATIC) }
    var options by remember { mutableStateOf(false) }
    val apps by produceState(emptyList<Target>(), sendAs) {
        value = withContext(Dispatchers.Default) { runCatching { targets(context, sendAs.mime) }.getOrDefault(emptyList()) }
    }

    /** Sends the page to [component], or lets the phone ask when there is none. */
    fun send(component: ComponentName?) {
        fun start(intent: Intent) {
            intent.putExtra(Intent.EXTRA_SUBJECT, tab.title)
            val chosen = if (component != null) intent.setComponent(component) else Intent.createChooser(intent, null)
            runCatching { context.startActivity(chosen) }.onFailure { onError("That app couldn't open this page") }
            onDismiss()
        }
        if (sendAs == SendAs.AUTOMATIC) {
            start(Intent(Intent.ACTION_SEND).setType(sendAs.mime).putExtra(Intent.EXTRA_TEXT, tab.url))
            return
        }
        // Only the file being shared is kept
        val folder = File(context.cacheDir, "share").apply { deleteRecursively(); mkdirs() }
        val name = tab.title.replace(Regex("[^\\p{L}\\p{N} ._-]"), " ").trim().take(60).ifBlank { "Page" }
        val file = File(folder, "$name.${sendAs.extension}")
        export(sendAs, file) { written ->
            if (!written || file.length() == 0L) {
                onError("Couldn't make a ${sendAs.label} of this page")
                return@export
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            start(
                Intent(Intent.ACTION_SEND).setType(sendAs.mime)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .apply { clipData = ClipData.newRawUri(name, uri) }
            )
        }
    }

    if (options) {
        BackHandler { options = false }
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.align(Alignment.CenterStart)) { CloseButton { options = false } }
                Text("Options", style = SafariTypography.headline, color = colors.label)
            }
            Spacer(Modifier.height(12.dp))
            IosInsetGroup(header = "Send As") {
                SendAs.entries.forEachIndexed { index, format ->
                    IosRow(
                        format.label,
                        trailing = if (sendAs == format) {
                            { SafariGlyph(SafariIcon.Check, colors.accent, size = 18.dp, strokeWidth = 2.3f) }
                        } else null,
                        onClick = { sendAs = format }
                    )
                    if (index < SendAs.entries.lastIndex) IosDivider()
                }
            }
            Text(
                "“Automatic” will pick the most suitable format for each app or action.",
                style = SafariTypography.caption,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        return
    }

    val list = rememberLazyListState()
    var headerHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val headerDp = with(density) { headerHeight.toDp() }
    // How far each row has gone under the header, as a blur on that row
    fun Modifier.under(index: Int) = graphicsLayer {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            // Offsets are counted from the end of the top padding, which is the header
            val hidden = if (item == null) 0f else (-item.offset).toFloat().coerceIn(0f, 60.dp.toPx())
            renderEffect = if (hidden > 1f) BlurEffect(hidden / 4f, hidden / 4f, TileMode.Decal) else null
        }
    }

    // View Less puts the list back at its top
    LaunchedEffect(expanded) { if (!expanded) list.scrollToItem(0) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            userScrollEnabled = expanded,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = headerDp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item { Box(Modifier.under(0)) { IosDivider(startIndent = 0.dp) } }
        item {
            LazyRow(Modifier.under(1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(apps) { app ->
                    Cell(app.label, onClick = { send(app.component) }) {
                        Image(app.icon, null, Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)))
                    }
                }
                item {
                    Cell("More", onClick = { send(null) }) {
                        Box(
                            Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(colors.pillBackground),
                            contentAlignment = Alignment.Center
                        ) { SafariGlyph(SafariIcon.EllipsisCircle, colors.secondaryLabel, size = 26.dp) }
                    }
                }
            }
        }
        item { Box(Modifier.under(2)) { IosDivider(startIndent = 0.dp) } }
        item {
            Row(Modifier.fillMaxWidth().under(3), horizontalArrangement = Arrangement.SpaceBetween) {
                RoundAction(SafariIcon.Copy, "Copy") { onCopyLink() }
                RoundAction(SafariIcon.BookmarkRibbon, "Add to Bookmarks") { onDismiss(); onAddBookmark() }
                RoundAction(SafariIcon.Glasses, "Add to Reading List") { onDismiss(); onAddReadingList() }
                RoundAction(
                    if (expanded) SafariIcon.ChevronUp else SafariIcon.ChevronDown,
                    if (expanded) "View Less" else "View More"
                ) { onExpand(!expanded) }
            }
        }
        if (expanded) {
            item {
                IosInsetGroup(Modifier.under(4)) {
                    Action("Add Bookmark to...", SafariIcon.Book, onAddBookmarkTo)
                    IosDivider()
                    Action("Add to Favorites", SafariIcon.Star) { onDismiss(); onAddFavorite() }
                    IosDivider()
                    Action("Find on Page", SafariIcon.FindDoc) { onDismiss(); onFindOnPage() }
                    IosDivider()
                    Action("Add to Home Screen", SafariIcon.PlusSquare, onAddToHomeScreen)
                }
            }
            item {
                IosInsetGroup(Modifier.under(5)) {
                    Action("Print", SafariIcon.Print) { onDismiss(); onPrint() }
                    IosDivider()
                    Action("Create QR Code", SafariIcon.QrCode, onCreateQrCode)
                    IosDivider()
                    Action("Open in Another Browser", SafariIcon.ExternalLink) { onDismiss(); onOpenExternal() }
                    IosDivider()
                    Action(
                        if (tab.isDesktopMode) "Request Mobile Website" else "Request Desktop Website",
                        SafariIcon.Desktop
                    ) { onDismiss(); onToggleDesktop() }
                }
            }
        }
    }
        // Only fades in once something is under it
        val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 } }
        val veil by animateFloatAsState(if (scrolled) 1f else 0f, label = "shareHeader")
        val paper = if (colors.isDark) Color(0xFF1C1C1E) else colors.groupedBackground
        Box(
            Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height }
                .drawBehind {
                    drawRect(Brush.verticalGradient(0f to paper.copy(alpha = 0.95f * veil), 0.65f to paper.copy(alpha = 0.8f * veil), 1f to Color.Transparent))
                }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                SiteMonogramAvatar(title = tab.title, url = tab.url, size = 56.dp, cornerRadius = 13.dp, favicon = favicon)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tab.title, style = SafariTypography.headline, color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(BrowserUtils.formatDisplayDomain(tab.url), style = SafariTypography.footnote, color = colors.secondaryLabel, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.clip(CircleShape).background(colors.pillBackground).clickable { options = true }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Options", style = SafariTypography.subheadline, color = colors.label)
                        Spacer(Modifier.width(3.dp))
                        SafariGlyph(SafariIcon.ChevronRight, colors.label, size = 13.dp, strokeWidth = 2.2f)
                    }
                }
                CloseButton(onDismiss)
            }
        }
    }
}

@Composable
private fun Action(title: String, icon: SafariIcon, onClick: () -> Unit) {
    IosRow(title, leadingIcon = icon, leadingIconTint = SafariTheme.colors.label, onClick = onClick)
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    val colors = SafariTheme.colors
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(colors.pillBackground).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { SafariGlyph(SafariIcon.Close, colors.label, size = 16.dp, strokeWidth = 2f) }
}

@Composable
private fun Cell(label: String, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Column(Modifier.width(72.dp).iosBounceClick { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        picture()
        Spacer(Modifier.height(6.dp))
        Text(
            label, style = SafariTypography.caption, color = SafariTheme.colors.label,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoundAction(icon: SafariIcon, label: String, onClick: () -> Unit) {
    val colors = SafariTheme.colors
    Cell(label, onClick) {
        Box(
            Modifier.size(58.dp).clip(CircleShape).background(colors.pillBackground),
            contentAlignment = Alignment.Center
        ) { SafariGlyph(icon, colors.label, size = 24.dp) }
    }
}

/**
 * Where the share sheet lives: a floating glass card that grows out of the address bar, and the
 * solid full sheet it stretches into with "View More".
 */
@Composable
fun ShareOverlay(
    visible: Boolean,
    expanded: Boolean,
    onExpand: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = SafariTheme.colors
    // 0 is gone, 1 is there. The card waits for the page menu to pour back first
    val shown = remember { Animatable(0f) }
    var present by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            present = true
            delay(170)
            shown.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 420f))
        } else {
            shown.animateTo(0f, tween(170, easing = FastOutLinearInEasing))
            present = false
        }
    }
    if (!present) return
    val full by animateFloatAsState(if (expanded) 1f else 0f, spring(dampingRatio = 0.86f, stiffness = 340f), label = "shareFull")
    var pulled by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val card = 372.dp + navBar
        val gap = lerp(8.dp, 0.dp, full.coerceIn(0f, 1f))
        val height = lerp(card, maxHeight - statusBar - 4.dp, full)
        val corner = 38.dp
        val shape = RoundedCornerShape(
            topStart = corner, topEnd = corner,
            bottomStart = lerp(corner, 0.dp, full.coerceIn(0f, 1f)), bottomEnd = lerp(corner, 0.dp, full.coerceIn(0f, 1f))
        )
        // Only the full sheet dims the page; the card leaves it as it is
        Box(
            Modifier.fillMaxSize()
                .background(colors.scrim.copy(alpha = colors.scrim.alpha * full.coerceIn(0f, 1f)))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
        )
        LiquidGlassSurface(
            shape = shape,
            elevation = 0.dp,
            cornerRadiusDp = 38f,
            popupBlur = true,
            enableLiveBlur = LocalBackdrop.current == null,
            tintColor = colors.popupTint,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = gap, end = gap, bottom = gap)
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    val t = shown.value
                    val scale = 0.22f + 0.78f * t
                    scaleX = scale
                    scaleY = scale
                    alpha = (t * 2.2f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationY = pulled
                }
                // Pull up for the whole list, down to close
                .pointerInput(expanded) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -60.dp.toPx() && !expanded) onExpand(true)
                            else if (total > 90.dp.toPx()) { if (expanded) onExpand(false) else onDismiss() }
                            pulled = 0f
                        },
                        onDragCancel = { pulled = 0f },
                        onVerticalDrag = { _, delta ->
                            total += delta
                            pulled = total.coerceAtLeast(0f)
                        }
                    )
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
        ) {
            Box(Modifier.fillMaxSize().background((if (colors.isDark) Color(0xFF1C1C1E) else colors.groupedBackground).copy(alpha = full.coerceIn(0f, 1f)))) {
                CompositionLocalProvider(LocalBackdrop provides null) { content() }
            }
        }
    }
}
