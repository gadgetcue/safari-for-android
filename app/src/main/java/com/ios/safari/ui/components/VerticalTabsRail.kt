package com.ios.safari.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ios.safari.data.TabItem
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariMotion
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import com.ios.safari.util.BrowserUtils

/**
 * Brand new iOS 27.3 Safari Vertical Tabs Liquid Glass Rail!
 * Shows compact favicons by default and expands smoothly to show full titles + close buttons.
 */
@Composable
fun VerticalTabsRail(
    tabs: List<TabItem>,
    activeTabId: String,
    faviconsByTab: Map<String, Bitmap>,
    faviconsByHost: Map<String, Bitmap>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onOpenTabOverview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SafariTheme.colors
    // Wide screens have room for tab titles, so show them from the start
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    var expanded by remember(wide) { mutableStateOf(wide) }
    val railWidth by animateDpAsState(
        targetValue = if (expanded) 196.dp else 56.dp,
        animationSpec = SafariMotion.iosSpring(dampingRatio = 0.80f, stiffness = 380f),
        label = "verticalRailWidth"
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevation = 14.dp,
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 8.dp, top = 8.dp, bottom = 76.dp)
            .width(railWidth)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Expand / Collapse Rail button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(colors.pillBackground)
                    .iosBounceClick { expanded = !expanded }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (expanded) Arrangement.SpaceBetween else Arrangement.Center
            ) {
                SafariGlyph(SafariIcon.VerticalTabs, colors.label, size = 18.dp)
                if (expanded) {
                    Text(
                        "Tabs",
                        style = SafariTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.label
                    )
                }
            }

            // Tab List
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val isActive = tab.id == activeTabId
                    val host = BrowserUtils.extractHost(tab.url)
                    Row(
                        modifier = Modifier
                            .liquidPress(grow = 1.04f)
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) colors.selectionTint else Color.Transparent)
                            .border(
                                width = if (isActive) 1.5.dp else 0.dp,
                                color = if (isActive) colors.accent else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectTab(tab.id) }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
                    ) {
                        SiteMonogramAvatar(
                            title = tab.title,
                            url = tab.url,
                            size = 28.dp,
                            cornerRadius = 9.dp,
                            favicon = faviconsByTab[tab.id] ?: faviconsByHost[host]
                        )
                        if (expanded) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (tab.isStartPage) "Start Page" else tab.title,
                                style = SafariTypography.caption.copy(
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = colors.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            SafariGlyph(
                                SafariIcon.Close,
                                colors.secondaryLabel,
                                size = 12.dp,
                                modifier = Modifier.clickable { onCloseTab(tab.id) }.padding(4.dp)
                            )
                        }
                    }
                }
            }

            // New Tab + All Tabs actions
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.16f))
                    .iosBounceClick { onNewTab() },
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Plus, colors.accent, size = 18.dp, strokeWidth = 2.2f)
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.pillBackground)
                    .iosBounceClick { onOpenTabOverview() },
                contentAlignment = Alignment.Center
            ) {
                SafariGlyph(SafariIcon.Tabs, colors.label, size = 17.dp)
            }
        }
    }
}
