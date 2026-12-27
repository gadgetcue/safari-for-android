package com.ios.safari.ui.sheets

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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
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
        item { IosDivider(startIndent = 0.dp) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
        item { IosDivider(startIndent = 0.dp) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                IosInsetGroup {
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
                IosInsetGroup {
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
