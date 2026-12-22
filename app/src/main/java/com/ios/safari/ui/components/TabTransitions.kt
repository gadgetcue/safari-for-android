package com.ios.safari.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.ios.safari.data.TabItem
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The page that slides in beside the current one while the address bar is swiped. */
@Composable
fun NeighbourTabPage(tab: TabItem?, thumbnail: Bitmap?, modifier: Modifier = Modifier) {
    val colors = SafariTheme.colors
    Box(modifier.fillMaxSize().background(colors.background)) {
        if (tab != null && !tab.isStartPage && thumbnail != null && !thumbnail.isRecycled) {
            Image(
                bitmap = thumbnail.asImageBitmap(),
                contentDescription = tab.title,
                modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter
            )
        } else {
            Text(
                text = if (tab == null || tab.isStartPage) "Start Page" else tab.title,
                style = SafariTypography.headline,
                color = colors.secondaryLabel,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
