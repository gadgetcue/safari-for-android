package com.ios.safari.ui.sheets

import com.ios.safari.ui.components.IosRow
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.ColumnScope
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.IosSegmentedControl
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.engine.DownloadFolder
import com.ios.safari.data.SafariSettings
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ios.safari.ui.components.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ios.safari.data.DownloadItem
import com.ios.safari.ui.components.IosDropdownMenu
import com.ios.safari.ui.components.glassCard
import com.ios.safari.ui.components.glassCardShadow
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How long finished entries stay in the list, as in iOS Settings. The files are never touched. */
val downloadCleanupChoices = listOf("manual" to "Manually", "day" to "After One Day", "exit" to "When Safari Closes", "done" to "Upon Completion")

/** The kinds the list can be narrowed to. */
internal val downloadKinds = listOf("All", "Videos", "Audio", "Images", "Docs", "Other")

internal fun downloadKind(mimeType: String, fileName: String): String {
    val type = mimeType.lowercase()
    val extension = fileName.substringAfterLast('.', "").lowercase()
    return when {
        type.startsWith("video/") || extension in setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp") -> "Videos"
        type.startsWith("audio/") || extension in setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus") -> "Audio"
        type.startsWith("image/") || extension in setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "svg", "avif") -> "Images"
        type.startsWith("text/") || type == "application/pdf" || extension in setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "odt", "ods", "odp", "csv", "epub"
        ) -> "Docs"
        else -> "Other"
    }
}

/** "Today", "Yesterday" or "Earlier". */
internal fun downloadDay(at: Long, now: Long = System.currentTimeMillis()): String {
    val day = java.util.Calendar.getInstance().apply {
        timeInMillis = now
        set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }
    if (at >= day.timeInMillis) return "Today"
    day.add(java.util.Calendar.DAY_OF_MONTH, -1)
    return if (at >= day.timeInMillis) "Yesterday" else "Earlier"
}

/** Safari's download list: the total speed, what is coming in, and what came by day. */
@Composable
fun DownloadsSheetContent(
    downloads: List<DownloadItem>,
    settings: SafariSettings,
    onUpdateSettings: ((SafariSettings) -> SafariSettings) -> Unit,
    onCleanupChange: (String) -> Unit,
    onOpenDownload: (DownloadItem) -> Unit,
    onShareDownload: (DownloadItem) -> Unit,
    onRetryDownload: (DownloadItem) -> Unit,
    onCopyLink: (DownloadItem) -> Unit,
    onPauseDownload: (DownloadItem) -> Unit,
    onResumeDownload: (DownloadItem) -> Unit,
    onShowFolder: () -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearAll: () -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
    onPasteLink: () -> Unit = {}
) {
    var options by rememberSaveable { mutableStateOf(false) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = options) { options = false }
    val list = rememberLazyListState()
    val colors = SafariTheme.colors
    SheetFrame(
        title = if (options) "Options" else "Downloads",
        button = { modifier -> SheetIconButton(SafariIcon.Check, "Done", modifier, prominent = true, onClick = onDismiss) },
        scrolled = !options && list.canScrollBackward,
        leading = { modifier ->
            if (options) SheetIconButton(SafariIcon.Back, "Back", modifier) { options = false }
            else SheetIconButton(SafariIcon.Sliders, "Download options", modifier) { options = true }
        },
        below = if (options) null else ({
            IosSegmentedControl(downloadKinds, kind, { kind = it }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        })
    ) { behind, top ->
        if (options) {
            DownloadOptions(behind, top, downloads, settings, onUpdateSettings, onCleanupChange, onShowFolder, onClearAll, onError)
        } else {
            val shown = downloads.filter { kind == 0 || downloadKind(it.mimeType, it.fileName) == downloadKinds[kind] }
            val active = shown.filter { it.isActive }
            val byDay = shown.filterNot { it.isActive }.sortedByDescending { it.createdAt }.groupBy { downloadDay(it.createdAt) }
            val row: @Composable (DownloadItem) -> Unit = { item ->
                DownloadRow(
                    item = item,
                    onTap = {
                        when {
                            item.status == "failed" -> onRetryDownload(item)
                            item.status == "paused" && item.systemDownloadId < 0 -> onResumeDownload(item)
                            !item.isActive -> onOpenDownload(item)
                        }
                    },
                    onPause = { onPauseDownload(item) },
                    onResume = { onResumeDownload(item) },
                    onShare = { onShareDownload(item) },
                    onRetry = { onRetryDownload(item) },
                    onCopyLink = { onCopyLink(item) },
                    onShowFolder = onShowFolder,
                    onRemove = { onDeleteDownload(item.id) }
                )
            }
            LazyColumn(
                state = list,
                modifier = behind,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (kind == 0) item(key = "paste") {
                    DownloadCard {
                        IosRow(
                            "Paste Link", subtitle = "Download from a link you copied",
                            leadingIcon = SafariIcon.Download, leadingIconBg = colors.accent,
                            showChevron = true, onClick = onPasteLink
                        )
                    }
                }
                if (downloads.any { it.isActive }) item(key = "speed") {
                    SpeedCard(downloads, onPauseDownload, onResumeDownload)
                }
                if (shown.isEmpty()) item(key = "none") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SafariGlyph(SafariIcon.Download, colors.tertiaryLabel, size = 48.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(if (kind == 0) "No Downloads" else "No ${downloadKinds[kind]}", style = SafariTypography.title3, color = colors.label)
                        Text("Files you download in Safari will appear here.", style = SafariTypography.footnote, color = colors.secondaryLabel)
                    }
                }
                (listOf("Downloading" to active) + listOf("Today", "Yesterday", "Earlier").map { it to byDay[it].orEmpty() })
                    .filter { it.second.isNotEmpty() }
                    .forEach { (heading, files) ->
                        item(key = "h-$heading") { DownloadHeading(heading) }
                        item(key = "g-$heading") {
                            DownloadCard {
                                files.forEachIndexed { index, file ->
                                    key(file.id) {
                                        if (index > 0) IosDivider(70.dp)
                                        row(file)
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }
}

/** One glass card holding a section's files. */
@Composable
private fun DownloadCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = SafariTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().glassCardShadow(shape, colors.isDark).clip(shape).glassCard(shape, colors),
        content = content
    )
}

@Composable
private fun DownloadHeading(text: String) {
    Text(
        text,
        style = SafariTypography.footnote.copy(fontWeight = FontWeight.SemiBold),
        color = SafariTheme.colors.secondaryLabel,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp)
    )
}

/** The speed of everything coming in, split by network when mobile data is carrying some of it. */
@Composable
private fun SpeedCard(downloads: List<DownloadItem>, onPause: (DownloadItem) -> Unit, onResume: (DownloadItem) -> Unit) {
    val colors = SafariTheme.colors
    val active = downloads.filter { it.isActive }
    val running = active.filter { it.status == "downloading" }
    val total = running.sumOf { it.bytesPerSecond }
    val mobile = running.sumOf { it.mobileBytesPerSecond }.coerceAtMost(total)
    val pausable = running.filter { it.resumable }
    Column(
        Modifier.fillMaxWidth()
            .glassCardShadow(RoundedCornerShape(24.dp), colors.isDark)
            .glassCard(RoundedCornerShape(24.dp), colors)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val files = if (running.size == 1) "1 file" else "${running.size} files"
                Text(if (running.isEmpty()) "Paused" else "Downloading $files", style = SafariTypography.footnote, color = colors.secondaryLabel)
                val (figure, unit) = BrowserUtils.formatFileSize(total).let { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(figure, style = SafariTypography.title1, color = colors.label, modifier = Modifier.alignByBaseline())
                    Text("$unit/s", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryLabel, modifier = Modifier.alignByBaseline())
                }
            }
            val resume = pausable.isEmpty() && running.isEmpty()
            if (resume || pausable.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .iosBounceClick { if (resume) active.forEach(onResume) else pausable.forEach(onPause) }
                        .clip(CircleShape)
                        .background(colors.pillBackground)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SafariGlyph(if (resume) SafariIcon.Play else SafariIcon.Pause, colors.label, size = 13.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(if (resume) "Resume All" else "Pause All", style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
                }
            }
        }
        if (mobile > 0L) {
            Spacer(Modifier.height(10.dp))
            val wifi = total - mobile
            Row(Modifier.fillMaxWidth().height(7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (wifi > 0L) Box(Modifier.weight(wifi.toFloat()).fillMaxHeight().clip(CircleShape).background(colors.accent))
                Box(Modifier.weight(mobile.toFloat()).fillMaxHeight().clip(CircleShape).background(colors.green))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                NetworkSpeed(SafariIcon.Wifi, colors.accent, "Wi-Fi ${BrowserUtils.formatFileSize(wifi)}/s")
                NetworkSpeed(SafariIcon.CellBars, colors.green, "Mobile ${BrowserUtils.formatFileSize(mobile)}/s")
            }
        }
    }
}

@Composable
private fun NetworkSpeed(icon: SafariIcon, tint: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SafariGlyph(icon, tint, size = 15.dp, strokeWidth = 2f)
        Spacer(Modifier.width(6.dp))
        Text(text, style = SafariTypography.caption, color = SafariTheme.colors.secondaryLabel)
    }
}

@Composable
private fun DownloadOptions(
    modifier: Modifier,
    top: Dp,
    downloads: List<DownloadItem>,
    settings: SafariSettings,
    onUpdateSettings: ((SafariSettings) -> SafariSettings) -> Unit,
    onCleanupChange: (String) -> Unit,
    onShowFolder: () -> Unit,
    onClearAll: () -> Unit,
    onError: (String) -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val kept = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.isSuccess
        if (kept) onUpdateSettings { it.copy(downloadFolder = uri.toString()) }
        else onError("Safari can't keep access to that folder")
    }
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = top, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        IosInsetGroup(header = "Network", footer = "Combining only speeds up sites that allow split downloads. Off unless you turn it on, and not used with Wi-Fi Only or the VPN.") {
            IosRow("Wi-Fi Only", subtitle = "Waits for Wi-Fi before downloading", leadingIcon = SafariIcon.Wifi, leadingIconBg = colors.accent, trailing = {
                IosToggleSwitch(settings.downloadWifiOnly, { on -> onUpdateSettings { it.copy(downloadWifiOnly = on) } })
            })
            IosDivider(58.dp)
            IosRow("Combine Wi-Fi and Mobile", subtitle = "Uses both at once. Uses mobile data", leadingIcon = SafariIcon.CellBars, leadingIconBg = colors.green, trailing = {
                IosToggleSwitch(settings.downloadCombine, { on -> onUpdateSettings { it.copy(downloadCombine = on) } })
            })
        }
        IosInsetGroup(header = "Files") {
            IosRow("Save To", value = DownloadFolder.label(settings.downloadFolder), leadingIcon = SafariIcon.Folder, leadingIconBg = Color(0xFF5E5CE6), showChevron = true) { pick.launch(null) }
            if (settings.downloadFolder.isNotBlank()) {
                IosDivider(58.dp)
                IosRow("Use the Downloads Folder", leadingIcon = SafariIcon.Download, leadingIconBg = colors.accent) { onUpdateSettings { it.copy(downloadFolder = "") } }
            }
            IosDivider(58.dp)
            Box {
                IosRow(
                    "Remove List Items",
                    value = downloadCleanupChoices.firstOrNull { it.first == settings.downloadCleanup }?.second ?: "Manually",
                    leadingIcon = SafariIcon.Trash,
                    leadingIconBg = Color(0xFF8E8E93),
                    showChevron = true
                ) { choosing = true }
                IosDropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    downloadCleanupChoices.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label, color = colors.label) },
                            trailingIcon = { if (id == settings.downloadCleanup) SafariGlyph(SafariIcon.Check, colors.accent, size = 16.dp) },
                            onClick = { choosing = false; onCleanupChange(id) }
                        )
                    }
                }
            }
        }
        IosInsetGroup {
            IosRow("Show in Downloads Folder", titleColor = colors.accent) { onShowFolder() }
            if (downloads.any { !it.isActive }) {
                IosDivider()
                IosRow("Clear List", titleColor = colors.destructive) { onClearAll() }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    item: DownloadItem,
    onTap: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onCopyLink: () -> Unit,
    onShowFolder: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = SafariTheme.colors
    val scope = rememberCoroutineScope()
    val slide = remember(item.id) { Animatable(0f) }
    var menu by remember { mutableStateOf(false) }
    val drag = rememberDraggableState { delta -> scope.launch { slide.snapTo((slide.value + delta).coerceAtMost(0f)) } }

    Box(Modifier.fillMaxWidth()) {
        if (slide.value < 0f) {
            Box(Modifier.matchParentSize().background(colors.destructive), contentAlignment = Alignment.CenterEnd) {
                Text(
                    if (item.isActive) "Stop" else "Remove",
                    color = Color.White,
                    style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(end = 20.dp)
                )
            }
        }
        Row(
            modifier = Modifier
                .offset { IntOffset(slide.value.roundToInt(), 0) }
                .fillMaxWidth()
                // Covers the Remove behind it while the row is swiped
                .background(if (slide.value < 0f) colors.cardBackground else Color.Transparent)
                .draggable(
                    state = drag,
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        if (slide.value < -250f) onRemove() else slide.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 420f))
                    }
                )
                .combinedClickable(onClick = onTap, onLongClick = { menu = true })
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (tint, glyph) = when (downloadKind(item.mimeType, item.fileName)) {
                "Videos" -> Color(0xFFAF52DE) to SafariIcon.FileVideo
                "Audio" -> Color(0xFFFF2D55) to SafariIcon.Waveform
                "Images" -> colors.green to SafariIcon.FileImage
                "Docs" -> Color(0xFFFF9500) to SafariIcon.FileDoc
                else -> colors.accent to if (item.fileName.substringAfterLast('.', "").lowercase() in setOf("zip", "rar", "7z", "gz", "tar", "apk")) SafariIcon.FileArchive else SafariIcon.Download
            }
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(glyph, tint, size = 23.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.fileName, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    // A finished file says what it is beside how big it is
                    item.fileName.substringAfterLast('.', "").takeIf { item.status == "completed" && it.length in 1..4 }
                        ?.let { "${it.uppercase()} • ${BrowserUtils.describeDownload(item)}" }
                        ?: BrowserUtils.describeDownload(item),
                    style = SafariTypography.caption,
                    color = if (item.status == "failed") colors.destructive else colors.secondaryLabel,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(10.dp))
            // Downloads saved out of the page itself have no address worth copying
            val linked = item.url.startsWith("http", ignoreCase = true)
            val canPause = item.status == "downloading" && item.resumable
            val canResume = item.status == "paused" && item.systemDownloadId < 0
            val done = if (item.sizeBytes > 0L) (item.downloadedBytes.toFloat() / item.sizeBytes).coerceIn(0f, 1f) else 0f
            when {
                // Copy Link and Stop are in the menu that holding the row opens, and a swipe stops it too
                canPause -> RingButton(SafariIcon.Pause, "Pause", done, onPause)
                canResume -> RingButton(SafariIcon.Play, "Resume", done, onResume)
                item.isActive -> RingButton(SafariIcon.Close, "Stop", done, onRemove)
                item.status == "failed" -> RowButton(SafariIcon.Reload, "Try Again", onRetry)
                else -> RowButton(SafariIcon.Share, "Share", onShare)
            }
        }
        IosDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            val entry: @Composable (String, () -> Unit) -> Unit = { label, run ->
                DropdownMenuItem(text = { Text(label, color = colors.label) }, onClick = { menu = false; run() })
            }
            if (!item.isActive && item.status != "failed") {
                entry("Open", onTap)
                entry("Share", onShare)
                entry("Show in Folder", onShowFolder)
            }
            if (item.status == "downloading" && item.resumable) entry("Pause", onPause)
            if (item.status == "paused" && item.systemDownloadId < 0) entry("Resume", onResume)
            if (item.url.startsWith("http", ignoreCase = true)) entry("Copy Link", onCopyLink)
            entry(if (item.isActive) "Stop Download" else "Remove from List", onRemove)
        }
    }
}

/** A round button inside the ring of how far the file has got. */
@Composable
private fun RingButton(icon: SafariIcon, label: String, progress: Float, action: () -> Unit) {
    val colors = SafariTheme.colors
    val shown by animateFloatAsState(progress, label = "download")
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .drawBehind {
                val stroke = 3.dp.toPx()
                val inset = Offset(stroke / 2, stroke / 2)
                val around = Size(size.width - stroke, size.height - stroke)
                drawArc(colors.accent.copy(alpha = 0.18f), 0f, 360f, false, inset, around, style = Stroke(stroke))
                drawArc(colors.accent, -90f, 360f * shown, false, inset, around, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            .semantics { contentDescription = label }.clickable(onClickLabel = label) { action() },
        contentAlignment = Alignment.Center
    ) {
        SafariGlyph(icon, colors.accent, size = 16.dp, strokeWidth = 2.3f)
    }
}

@Composable
private fun RowButton(icon: SafariIcon, label: String, action: () -> Unit) {
    val colors = SafariTheme.colors
    Box(
        Modifier.padding(start = 6.dp).size(32.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.12f))
            .semantics { contentDescription = label }.clickable(onClickLabel = label) { action() },
        contentAlignment = Alignment.Center
    ) {
        SafariGlyph(icon, colors.accent, size = 15.dp, strokeWidth = 2.1f)
    }
}
