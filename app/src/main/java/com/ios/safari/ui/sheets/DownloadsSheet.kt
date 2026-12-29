package com.ios.safari.ui.sheets

import com.ios.safari.BuildConfig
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
import androidx.compose.material3.DropdownMenuItem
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
val downloadCleanupChoices = listOf("manual" to "Manually", "day" to "After One Day", "exit" to "When ${BuildConfig.APP_NAME} Closes", "done" to "Upon Completion")

/** Safari's download list: progress with a stop button, tap to open, swipe to remove, hold for more. */
@Composable
fun DownloadsSheetContent(
    downloads: List<DownloadItem>,
    cleanup: String,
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
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    var choosing by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        SheetHeader(
            title = "Downloads",
            onTrailingClick = onDismiss,
            leadingText = if (downloads.any { !it.isActive }) "Clear" else null,
            onLeadingClick = if (downloads.any { !it.isActive }) onClearAll else null
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (downloads.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SafariGlyph(SafariIcon.Download, colors.tertiaryLabel, size = 48.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("No Downloads", style = SafariTypography.title3, color = colors.label)
                        Text("Files you download in ${BuildConfig.APP_NAME} will appear here.", style = SafariTypography.footnote, color = colors.secondaryLabel)
                    }
                }
            }
            items(downloads, key = { it.id }) { item ->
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
                    onRemove = { onDeleteDownload(item.id) }
                )
            }
            item {
                Column(
                    Modifier.padding(top = 12.dp).fillMaxWidth()
                        .glassCardShadow(RoundedCornerShape(18.dp), colors.isDark)
                        .glassCard(RoundedCornerShape(18.dp), colors)
                ) {
                    Text(
                        "Show in Downloads Folder",
                        style = SafariTypography.subheadline,
                        color = colors.accent,
                        modifier = Modifier.fillMaxWidth().clickable { onShowFolder() }.padding(16.dp)
                    )
                    Box {
                        Row(Modifier.fillMaxWidth().clickable { choosing = true }.padding(16.dp)) {
                            Text("Remove List Items", style = SafariTypography.subheadline, color = colors.label, modifier = Modifier.weight(1f))
                            Text(
                                downloadCleanupChoices.firstOrNull { it.first == cleanup }?.second ?: "Manually",
                                style = SafariTypography.subheadline,
                                color = colors.secondaryLabel
                            )
                        }
                        IosDropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                            downloadCleanupChoices.forEach { (id, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, color = colors.label) },
                                    trailingIcon = { if (id == cleanup) SafariGlyph(SafariIcon.Check, colors.accent, size = 16.dp) },
                                    onClick = { choosing = false; onCleanupChange(id) }
                                )
                            }
                        }
                    }
                }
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
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = SafariTheme.colors
    val scope = rememberCoroutineScope()
    val slide = remember(item.id) { Animatable(0f) }
    var menu by remember { mutableStateOf(false) }
    val drag = rememberDraggableState { delta -> scope.launch { slide.snapTo((slide.value + delta).coerceAtMost(0f)) } }

    Box(Modifier.fillMaxWidth().glassCardShadow(RoundedCornerShape(18.dp), colors.isDark).clip(RoundedCornerShape(18.dp))) {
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
                .glassCard(RoundedCornerShape(18.dp), colors)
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
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(colors.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                val kind = item.fileName.substringAfterLast('.', "").take(4).uppercase()
                if (kind.isBlank()) SafariGlyph(SafariIcon.Download, colors.accent, size = 20.dp)
                else Text(kind, style = SafariTypography.caption.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = colors.accent, maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.fileName, style = SafariTypography.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.isActive && item.sizeBytes > 0L) {
                    val fraction by animateFloatAsState(
                        (item.downloadedBytes.toFloat() / item.sizeBytes).coerceIn(0f, 1f), label = "download"
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.18f))) {
                        Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(CircleShape).background(colors.accent))
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    BrowserUtils.describeDownload(item),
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
            if (canPause) RowButton(SafariIcon.Pause, "Pause", onPause)
            if (canResume) RowButton(SafariIcon.Play, "Resume", onResume)
            if (linked) RowButton(SafariIcon.Link, "Copy Link", onCopyLink)
            when {
                item.isActive -> RowButton(SafariIcon.Close, "Stop", onRemove)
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
            }
            if (item.status == "downloading" && item.resumable) entry("Pause", onPause)
            if (item.status == "paused" && item.systemDownloadId < 0) entry("Resume", onResume)
            if (item.url.startsWith("http", ignoreCase = true)) entry("Copy Link", onCopyLink)
            entry(if (item.isActive) "Stop Download" else "Remove from List", onRemove)
        }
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
