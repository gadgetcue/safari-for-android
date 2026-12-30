package com.ios.safari.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ios.safari.data.BookmarkItem
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils

/** The bookmark folder shown as Favorites, chosen in Settings. */
val LocalFavoritesFolder = androidx.compose.runtime.compositionLocalOf { BookmarkItem.FAVORITES_FOLDER_ID }

/** How tall the Favorites bar is, with the gap under it. */
val FAVORITES_BAR = 40.dp

/** The row of Favorites under the toolbar, in the same glass as the bars. */
@Composable
fun FavoritesBar(
    favorites: List<BookmarkItem>,
    style: String,
    faviconsByHost: Map<String, Bitmap>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    LiquidGlassSurface(shape = CircleShape, elevation = 8.dp, modifier = modifier.fillMaxWidth().height(36.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            favorites.forEach { favorite ->
                Row(
                    modifier = Modifier
                        .iosBounceClick { onOpen(favorite.url) }
                        .semantics { contentDescription = favorite.title }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (style != "text") {
                        SiteMonogramAvatar(
                            favorite.title, favorite.url, size = 20.dp, cornerRadius = 5.dp,
                            favicon = faviconsByHost[BrowserUtils.extractHost(favorite.url)]
                        )
                    }
                    if (style != "icons") {
                        Text(
                            favorite.title, style = SafariTypography.footnote, color = colors.label,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Where the link under the pointer goes, at the foot of the page as Safari on iPad shows it. */
@Composable
fun LinkHoverPill(url: String, modifier: Modifier = Modifier) {
    LiquidGlassSurface(shape = CircleShape, elevation = 8.dp, modifier = modifier.widthIn(max = 420.dp)) {
        Text(
            url, style = SafariTypography.caption, color = SafariTheme.colors.label, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
