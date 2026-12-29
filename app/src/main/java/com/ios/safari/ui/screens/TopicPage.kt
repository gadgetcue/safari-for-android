package com.ios.safari.ui.screens

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.ios.safari.ui.components.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
import com.ios.safari.ui.components.IosDropdownMenu
import com.ios.safari.ui.components.SiteMonogramAvatar
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils

/** The page behind a Recently Viewed card: what is in it, and the "..." menu. */
@Composable
internal fun TopicPage(
    group: TabGroup,
    tabs: List<TabItem>,
    otherGroups: List<TabGroup>,
    faviconsByHost: Map<String, Bitmap>,
    topPad: Dp,
    bottomPad: Dp,
    primaryText: Color,
    onBack: () -> Unit,
    onOpenTab: (String) -> Unit,
    onOpenAll: () -> Unit,
    onOpenInGroup: (String) -> Unit,
    onHide: () -> Unit
) {
    val colors = SafariTheme.colors
    val onPhoto = primaryText == Color.White
    val surface = if (onPhoto) Color(0x80241A22) else colors.cardBackground
    val text = if (onPhoto) Color.White else colors.label
    val faded = if (onPhoto) Color(0xB3FFFFFF) else colors.secondaryLabel
    var menu by remember { mutableStateOf(false) }
    var choosing by remember(menu) { mutableStateOf(false) }

    @Composable
    fun round(icon: SafariIcon, onClick: () -> Unit) = Box(
        Modifier.size(40.dp).iosBounceClick(onClick = onClick).clip(CircleShape).background(surface),
        contentAlignment = Alignment.Center
    ) { SafariGlyph(icon, text, size = 19.dp) }

    @Composable
    fun entry(label: String, icon: SafariIcon, color: Color = colors.label, trailing: SafariIcon? = null, onClick: () -> Unit) = DropdownMenuItem(
        text = { Text(label, color = color, style = SafariTypography.body) },
        leadingIcon = { SafariGlyph(icon, color, size = 18.dp) },
        trailingIcon = trailing?.let { { SafariGlyph(it, color, size = 13.dp) } },
        onClick = onClick
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad + 8.dp, bottom = bottomPad + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                round(SafariIcon.Back, onBack)
                Text(
                    group.name, style = SafariTypography.headline, color = primaryText, maxLines = 1,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                Box {
                    round(SafariIcon.EllipsisCircle) { menu = true }
                    IosDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Column(Modifier.animateContentSize(spring(dampingRatio = 0.8f, stiffness = 420f))) {
                            if (choosing) {
                                entry("Open in Tab Group", SafariIcon.TabGroups, trailing = SafariIcon.ChevronDown) { choosing = false }
                                HorizontalDivider(color = colors.separator)
                                otherGroups.forEach { other -> entry(other.name, SafariIcon.TabGroups) { menu = false; onOpenInGroup(other.id) } }
                            } else {
                                entry("Open All", SafariIcon.ArrowUpRight) { menu = false; onOpenAll() }
                                if (otherGroups.isNotEmpty()) {
                                    entry("Open in Tab Group", SafariIcon.TabGroups, trailing = SafariIcon.ChevronRight) { choosing = true }
                                }
                                entry("Hide Topic", SafariIcon.EyeSlash, colors.destructive) { menu = false; onHide() }
                            }
                        }
                    }
                }
            }
        }
        items(tabs.sortedByDescending { it.lastAccessed }, key = { it.id }) { tab ->
            val host = BrowserUtils.extractHost(tab.url)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(surface)
                    .iosBounceClick { onOpenTab(tab.id) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SiteMonogramAvatar(tab.title, tab.url, size = 56.dp, cornerRadius = 12.dp, favicon = faviconsByHost[host])
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(tab.title, style = SafariTypography.subheadline, color = text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(BrowserUtils.formatDisplayDomain(tab.url), style = SafariTypography.caption, color = faded, maxLines = 1)
                    Text(viewedAgo(tab.lastAccessed), style = SafariTypography.caption, color = faded)
                }
            }
        }
    }
}

internal fun viewedAgo(time: Long): String {
    val now = System.currentTimeMillis()
    if (now - time < DateUtils.MINUTE_IN_MILLIS) return "Just now"
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}
