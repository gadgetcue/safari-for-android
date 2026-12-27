package com.ios.safari.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ios.safari.data.StartPageConfig
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.IosToggleSwitch
import com.ios.safari.ui.components.PhotoWallpaper
import com.ios.safari.ui.components.PhotoWallpaperBackground
import com.ios.safari.ui.components.ReorderColumn
import com.ios.safari.ui.components.SafariWallpaperBackground
import com.ios.safari.ui.components.SafariWallpapers
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

private fun sectionTitle(id: String) = when (id) {
    "favorites" -> "Favorites" to SafariIcon.Star
    "recentlyViewed" -> "Recently Viewed" to SafariIcon.Clock
    "privacy" -> "Privacy Report" to SafariIcon.Shield
    "readingList" -> "Reading List" to SafariIcon.Glasses
    "suggestions" -> "Suggestions" to SafariIcon.Sparkles
    else -> "Recently Closed Tabs" to SafariIcon.History
}

private fun StartPageConfig.isShown(id: String) = when (id) {
    "favorites" -> showFavorites
    "recentlyViewed" -> showRecentlyViewed
    "privacy" -> showPrivacyReport
    "readingList" -> showReadingList
    "suggestions" -> showSuggestions
    else -> showRecentlyClosed
}

private fun StartPageConfig.shown(id: String, value: Boolean) = when (id) {
    "favorites" -> copy(showFavorites = value)
    "recentlyViewed" -> copy(showRecentlyViewed = value, hiddenTopics = if (value) emptyList() else hiddenTopics)
    "privacy" -> copy(showPrivacyReport = value)
    "readingList" -> copy(showReadingList = value)
    "suggestions" -> copy(showSuggestions = value)
    else -> copy(showRecentlyClosed = value)
}

@Composable
fun CustomizeStartPageSheetContent(
    config: StartPageConfig,
    onUpdate: ((StartPageConfig) -> StartPageConfig) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = uri?.let { PhotoWallpaper.save(context, it) }
        if (id != null) onUpdate { it.copy(wallpaperId = id) }
    }
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground)

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text("Customize Start Page", style = SafariTypography.headline, color = colors.label, modifier = Modifier.align(Alignment.Center))
            Box(
                Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).background(colors.cardBackground).iosBounceClick(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) { SafariGlyph(SafariIcon.Close, colors.label, size = 16.dp, strokeWidth = 2.2f) }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ReorderColumn(config.orderedSections(), 52.dp, onReorder = { order -> onUpdate { it.copy(sectionOrder = order) } }, modifier = card) { id, handle ->
                val (title, icon) = sectionTitle(id)
                Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SafariGlyph(icon, colors.label, size = 19.dp)
                    Text(title, color = colors.label, style = SafariTypography.body, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    IosToggleSwitch(config.isShown(id), { value -> onUpdate { it.shown(id, value) } })
                    Box(handle.size(44.dp), contentAlignment = Alignment.Center) {
                        SafariGlyph(SafariIcon.FilterLines, colors.tertiaryLabel, size = 18.dp)
                    }
                }
            }

            val hasImage = config.wallpaperId != "none"
            Column(card) {
                IosRow("Background Image", trailing = {
                    IosToggleSwitch(hasImage, { on -> onUpdate { it.copy(wallpaperId = if (on) "ocean" else "none") } })
                })
                AnimatedVisibility(hasImage, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    // The "+" tile for your own photo comes first
                    val tiles = listOf("+") + SafariWallpapers.all.map { it.first }
                    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        tiles.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { id ->
                                    val selected = if (id == "+") PhotoWallpaper.isPhoto(config.wallpaperId) else config.wallpaperId == id
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .aspectRatio(0.72f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.groupedBackground)
                                            .iosBounceClick {
                                                if (id == "+") pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                else onUpdate { it.copy(wallpaperId = id) }
                                            }
                                            .border(if (selected) 3.dp else 0.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (id != "+") SafariWallpaperBackground(wallpaperId = id, isPrivate = false)
                                        else {
                                            if (selected) PhotoWallpaperBackground(config.wallpaperId)
                                            SafariGlyph(SafariIcon.Plus, if (selected) Color.White else colors.accent, size = 26.dp, strokeWidth = 2.2f)
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            Column(card) { IosRow(title = "Reset to Defaults", titleColor = colors.destructive, onClick = onReset) }
            Spacer(Modifier.height(12.dp))
        }
    }
}
