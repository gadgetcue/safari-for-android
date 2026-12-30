package com.ios.safari.ui.sheets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ios.safari.engine.EnginePack
import com.ios.safari.engine.MediaChoice
import com.ios.safari.engine.MediaInfo
import com.ios.safari.engine.MediaSession
import com.ios.safari.ui.components.IosDivider
import com.ios.safari.ui.components.IosInsetGroup
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosSegmentedControl
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils

/** Choosing what to keep from a page: the video in a size, or its sound. */
@Composable
fun MediaSheetContent(session: MediaSession, onDownload: (MediaChoice) -> Unit, onDismiss: () -> Unit) {
    val colors = SafariTheme.colors
    val scroll = rememberScrollState()
    SheetFrame(
        title = "Download",
        button = {},
        scrolled = scroll.value > 0,
        leading = { modifier -> SheetIconButton(SafariIcon.Close, "Close", modifier, onClick = onDismiss) }
    ) { behind, top ->
        Column(
            behind.verticalScroll(scroll).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(top))
            val info = session.info
            when (session.step) {
                MediaSession.Step.NEEDS_TOOLS -> Notice(
                    "Get the Download Tools",
                    "A one-time ${BrowserUtils.formatFileSize(EnginePack.downloadBytes)} download, needed for videos and MP3.",
                    "Download Tools"
                ) { session.getTools() }
                MediaSession.Step.GETTING_TOOLS -> {
                    Notice("Getting the Tools", "${(session.progress * 100).toInt()}% — you can close this; it carries on.")
                    LinearProgressIndicator(
                        progress = { session.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(6.dp),
                        color = colors.accent, trackColor = colors.separator
                    )
                }
                MediaSession.Step.LOOKING -> {
                    Spacer(Modifier.height(40.dp))
                    CircularProgressIndicator(color = colors.accent)
                    Spacer(Modifier.height(16.dp))
                    Text("Looking at the page…", style = SafariTypography.footnote, color = colors.secondaryLabel)
                }
                MediaSession.Step.PROBLEM -> Notice("Can't Download", session.problem, "Try Again") { session.retry() }
                MediaSession.Step.CHOOSING -> if (info != null) Choices(session, info, onDownload)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Notice(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    val colors = SafariTheme.colors
    Spacer(Modifier.height(16.dp))
    SafariGlyph(SafariIcon.Download, colors.accent, size = 52.dp)
    Spacer(Modifier.height(14.dp))
    Text(title, style = SafariTypography.title3, color = colors.label, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(text, style = SafariTypography.footnote, color = colors.secondaryLabel, textAlign = TextAlign.Center)
    if (action != null) {
        Spacer(Modifier.height(24.dp))
        BigButton(action, onAction)
    }
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(52.dp).iosBounceClick(onClick = onClick).clip(CircleShape).background(SafariTheme.colors.accent),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = SafariTypography.headline, color = Color.White)
    }
}

@Composable
private fun Choices(session: MediaSession, info: MediaInfo, onDownload: (MediaChoice) -> Unit) {
    val colors = SafariTheme.colors
    var tab by remember(info) { mutableIntStateOf(if (info.video.isEmpty()) 1 else 0) }
    val audio = tab == 1
    val rows = if (audio) info.audio else info.video
    // 720p and 192 kbps to start with, or the nearest there is
    var picked by remember(info, tab) {
        mutableStateOf(rows.firstOrNull { it.key == if (audio) "mp3:192" else "video:720" } ?: rows.firstOrNull())
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(96.dp).height(54.dp).clip(RoundedCornerShape(12.dp)).background(colors.separator)) {
            session.picture?.let {
                Image(it.asImageBitmap(), null, Modifier.size(96.dp, 54.dp), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                info.title, style = SafariTypography.body.copy(fontWeight = FontWeight.SemiBold), color = colors.label,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            val length = if (info.seconds > 0) " • %d:%02d".format(info.seconds / 60, info.seconds % 60) else ""
            Text(BrowserUtils.extractHost(session.url) + length, style = SafariTypography.footnote, color = colors.secondaryLabel)
        }
    }
    if (info.video.isNotEmpty() && info.audio.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        IosSegmentedControl(listOf("Video", "MP3 Audio"), tab, { tab = it })
    }
    Spacer(Modifier.height(14.dp))
    IosInsetGroup {
        rows.forEachIndexed { index, choice ->
            if (index > 0) IosDivider()
            IosRow(
                choice.label,
                value = if (choice.bytes > 0) BrowserUtils.formatFileSize(choice.bytes) else null,
                trailing = {
                    Box(Modifier.size(22.dp)) {
                        if (choice == picked) SafariGlyph(SafariIcon.Check, colors.accent, size = 20.dp)
                    }
                },
                onClick = { picked = choice }
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    BigButton(
        when {
            !audio -> "Download Video"
            picked?.key == "m4a" -> "Download Audio"
            else -> "Download MP3"
        }
    ) { picked?.let(onDownload) }
}
