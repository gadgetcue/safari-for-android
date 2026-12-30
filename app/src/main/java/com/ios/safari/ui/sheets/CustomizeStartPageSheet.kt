package com.ios.safari.ui.sheets

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import com.ios.safari.ui.components.ColorWallpaper
import com.ios.safari.engine.WebWallpapers
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.selected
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
    "downloads" -> "Downloads" to SafariIcon.Download
    else -> "Recently Closed Tabs" to SafariIcon.History
}

private fun StartPageConfig.isShown(id: String) = when (id) {
    "favorites" -> showFavorites
    "recentlyViewed" -> showRecentlyViewed
    "privacy" -> showPrivacyReport
    "readingList" -> showReadingList
    "suggestions" -> showSuggestions
    "downloads" -> showDownloads
    else -> showRecentlyClosed
}

private fun StartPageConfig.shown(id: String, value: Boolean) = when (id) {
    "favorites" -> copy(showFavorites = value)
    "recentlyViewed" -> copy(showRecentlyViewed = value, hiddenTopics = if (value) emptyList() else hiddenTopics)
    "privacy" -> copy(showPrivacyReport = value)
    "readingList" -> copy(showReadingList = value)
    "suggestions" -> copy(showSuggestions = value)
    "downloads" -> copy(showDownloads = value)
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
    var gallery by rememberSaveable { mutableStateOf(false) }
    if (gallery) {
        WebWallpaperGallery(
            onPick = { id -> onUpdate { it.copy(wallpaperId = id) } },
            onBack = { gallery = false }
        )
        return
    }

    SheetScaffold(
        "Customize Start Page",
        button = { at ->
            SheetIconButton(SafariIcon.Close, "Close", at, onClick = onDismiss)
        }
    ) {
        Column(
            Modifier.padding(top = 8.dp),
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
            var lastImage by rememberSaveable { mutableStateOf("ocean") }
            if (hasImage) lastImage = config.wallpaperId
            Column(card) {
                IosRow("Background", trailing = {
                    IosToggleSwitch(hasImage, { on -> onUpdate { it.copy(wallpaperId = if (on) lastImage else "none") } })
                })
                IosRow("Online Gallery", value = if (WebWallpapers.isWeb(config.wallpaperId)) "In Use" else null, showChevron = true, onClick = { gallery = true })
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

            SolidColourCard(config.wallpaperId, card) { id -> onUpdate { it.copy(wallpaperId = id) } }

            Column(card) { IosRow(title = "Reset to Defaults", titleColor = colors.destructive, onClick = onReset) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Ready-made solid colours, from darkest greys to soft tints, and the wheel for any other. */
private val SOLIDS = listOf(
    "Black" to 0x000000, "Grey" to 0x1C1C1E, "Slate" to 0x48484A, "Silver" to 0xD1D1D6, "Paper" to 0xF2F2F7, "White" to 0xFFFFFF,
    "Navy" to 0x0B1F4B, "Blue" to 0x1463D6, "Sky" to 0xBFE0FF, "Teal" to 0x0F6E73, "Mint" to 0xC9F2DE, "Forest" to 0x17492B,
    "Plum" to 0x4A1D5E, "Lavender" to 0xE3D7FA, "Rose" to 0xFAD3DE, "Crimson" to 0x8F1D2C, "Orange" to 0xF08030, "Sand" to 0xF3E3C3
)

@Composable
private fun SolidColourCard(wallpaperId: String, card: Modifier, onPick: (String) -> Unit) {
    val colors = SafariTheme.colors
    val solid = ColorWallpaper.rgb(wallpaperId)
    val custom = solid != null && SOLIDS.none { it.second == solid }
    var wheel by rememberSaveable { mutableStateOf(custom) }
    Column(card.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Solid Colour", style = SafariTypography.body, color = colors.label, modifier = Modifier.padding(start = 4.dp))
        // The last circle opens the wheel
        (SOLIDS.map { it as Pair<String, Int?> } + ("Custom colour" to null)).chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, rgb) ->
                    val selected = if (rgb == null) wheel || custom else solid == rgb && !wheel
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .semantics { contentDescription = name; this.selected = selected }
                            .iosBounceClick {
                                wheel = rgb == null
                                onPick(ColorWallpaper.id(rgb ?: solid ?: 0x3B6EA5))
                            }
                            .border(2.5.dp, if (selected) colors.accent else Color.Transparent, CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(if (rgb != null) SolidColor(Color(0xFF000000.toInt() or rgb)) else Brush.sweepGradient(HUES))
                            // A hairline, so black and white show on a card of their own shade
                            .border(1.dp, colors.separator, CircleShape)
                    )
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        AnimatedVisibility(wheel && solid != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ColourPicker(solid ?: 0x3B6EA5) { onPick(ColorWallpaper.id(it)) }
            }
        }
    }
}

private val HUES = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

/** A colour wheel (hue round it, strength out from the middle) and a brightness bar under it. */
@Composable
private fun ColourPicker(rgb: Int, onPick: (Int) -> Unit) {
    // Kept here: a grey or black has no hue of its own to read back from the colour
    val hsv = remember {
        val start = FloatArray(3)
        android.graphics.Color.colorToHSV(0xFF000000.toInt() or rgb, start)
        mutableStateListOf(start[0], start[1], start[2])
    }
    // A preset tile picked while the wheel is open moves the wheel to it
    LaunchedEffect(rgb) {
        if (android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1], hsv[2])) and 0xFFFFFF != rgb) {
            val now = FloatArray(3)
            android.graphics.Color.colorToHSV(0xFF000000.toInt() or rgb, now)
            repeat(3) { hsv[it] = now[it] }
        }
    }
    fun colour(h: Float, s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    fun push() = onPick(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1], hsv[2])) and 0xFFFFFF)
    val pick by rememberUpdatedState<(Offset, Float) -> Unit> { at, size ->
        val x = at.x - size / 2f
        val y = at.y - size / 2f
        hsv[0] = (Math.toDegrees(kotlin.math.atan2(y, x).toDouble()).toFloat() + 360f) % 360f
        hsv[1] = (kotlin.math.hypot(x, y) / (size / 2f)).coerceIn(0f, 1f)
        // Picking on the wheel while the bar is at black would otherwise change nothing
        if (hsv[2] < 0.15f) hsv[2] = 1f
        push()
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .size(220.dp)
                .semantics { contentDescription = "Colour wheel" }
                .pointerInput(Unit) { detectTapGestures { pick(it, size.width.toFloat()) } }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        pick(change.position, size.width.toFloat())
                    }
                }
        ) {
            drawCircle(Brush.sweepGradient(HUES))
            drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent)))
            drawCircle(Color.Black.copy(alpha = (1f - hsv[2]).coerceIn(0f, 1f)))
            val angle = Math.toRadians(hsv[0].toDouble())
            val reach = hsv[1] * size.width / 2f
            val knob = center + Offset((kotlin.math.cos(angle) * reach).toFloat(), (kotlin.math.sin(angle) * reach).toFloat())
            drawCircle(colour(hsv[0], hsv[1], hsv[2]), 11.dp.toPx(), knob)
            drawCircle(Color.White, 11.dp.toPx(), knob, style = Stroke(3.dp.toPx()))
        }
        ColourTrack("Brightness", hsv[2], listOf(Color.Black, colour(hsv[0], hsv[1], 1f))) { hsv[2] = it; push() }
    }
}

@Composable
private fun ColourTrack(label: String, at: Float, colors: List<Color>, onMove: (Float) -> Unit) {
    val move by rememberUpdatedState(onMove)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(at, 0f..1f)
                setProgress { move(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                detectTapGestures { move((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    move((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val r = size.height / 2f
        drawRoundRect(Brush.horizontalGradient(colors), cornerRadius = CornerRadius(r, r))
        val knob = Offset(r + (size.width - 2 * r) * at.coerceIn(0f, 1f), r)
        drawCircle(Color.White, r - 2.dp.toPx(), knob, style = Stroke(3.dp.toPx()))
    }
}
