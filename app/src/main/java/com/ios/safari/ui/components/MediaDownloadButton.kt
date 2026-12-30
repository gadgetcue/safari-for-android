package com.ios.safari.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ios.safari.engine.MediaEngine
import com.ios.safari.engine.MediaPages
import com.ios.safari.engine.SafariController
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.delay

/** The glass pill over a page that has a video to keep. */
@Composable
fun MediaDownloadButton(controller: SafariController, tabId: String, url: String, modifier: Modifier = Modifier) {
    if (!MediaEngine.supported) return
    var found by remember(tabId, url) { mutableStateOf(MediaPages.videoByAddress(url) == true) }
    LaunchedEffect(tabId, url) {
        if (MediaPages.videoByAddress(url) != null) return@LaunchedEffect
        // Pages add their players late, so they are asked again now and then
        while (true) {
            controller.webViewManager.findVideo(tabId) { found = it }
            delay(2500)
        }
    }
    if (!found) return
    val colors = SafariTheme.colors
    LiquidGlassSurface(
        modifier = modifier.liquidPress().height(48.dp).clickable { controller.openMediaSheet(url) },
        shape = CircleShape
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            SafariGlyph(SafariIcon.Download, colors.accent, size = 22.dp)
            Spacer(Modifier.width(8.dp))
            Text("Download", style = SafariTypography.body.copy(fontWeight = FontWeight.SemiBold), color = colors.label)
        }
    }
}
