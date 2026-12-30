package com.ios.safari.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ios.safari.engine.WallpaperSource
import com.ios.safari.engine.WebWallpaper
import com.ios.safari.engine.WebWallpapers
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TOPICS = listOf("Popular", "Nature", "Mountains", "Ocean", "Space", "Abstract", "Minimal", "City", "Flowers")

/** The "Online Gallery" page of Customize Start Page. */
@Composable
internal fun WebWallpaperGallery(onPick: (String) -> Unit, onBack: () -> Unit) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var source by rememberSaveable { mutableStateOf(WallpaperSource.WALLHAVEN) }
    var query by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<WebWallpaper>()) }
    var next by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<WebWallpaper?>(null) }

    // Which search is on screen, so a slow answer to an earlier one is dropped
    val asked = "${source.name} $query $attempt"

    suspend fun load(page: Int) {
        val mine = "${source.name} $query $attempt"
        loading = true
        failed = false
        var at: Int? = page
        var added = emptyList<WebWallpaper>()
        var ok = true
        // A page of Wikimedia's can hold no upright picture at all, so look a little further
        var tries = 0
        while (at != null && added.size < 9 && tries++ < 4) {
            val result = withContext(Dispatchers.IO) { WebWallpapers.search(source, query, at!!) }
            if (result == null) {
                ok = false
                break
            }
            added = added + result.wallpapers
            at = result.next
        }
        if (mine != "${source.name} $query $attempt") return
        found = (if (page == source.first) added else found + added).distinctBy { it.key }
        next = at
        failed = !ok && added.isEmpty()
        loading = false
    }

    LaunchedEffect(asked) {
        found = emptyList()
        next = null
        load(source.first)
    }

    fun back() = if (open != null) open = null else onBack()
    BackHandler { back() }

    SheetScaffold(
        if (open != null) "Wallpaper" else "Online Gallery",
        button = { at -> SheetIconButton(SafariIcon.Back, "Back", at, onClick = { back() }) }
    ) {
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val shown = open
            if (shown != null) {
                WallpaperDetail(shown, onPick)
            } else {
                Chips(WallpaperSource.entries.map { it.label }, source.label) { label ->
                    source = WallpaperSource.entries.first { it.label == label }
                }
                Box(
                    Modifier.fillMaxWidth().height(40.dp).clip(CircleShape).background(colors.cardBackground).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SafariGlyph(SafariIcon.Search, colors.secondaryLabel, size = 16.dp)
                        Box(Modifier.weight(1f).padding(start = 8.dp)) {
                            if (typed.isEmpty()) Text("Search wallpapers", style = SafariTypography.body, color = colors.secondaryLabel)
                            BasicTextField(
                                typed,
                                { typed = it },
                                singleLine = true,
                                textStyle = SafariTypography.body.copy(color = colors.label),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { query = typed.trim(); focus.clearFocus() }),
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search wallpapers" }
                            )
                        }
                    }
                }
                Chips(TOPICS, TOPICS.firstOrNull { it.equals(query.ifEmpty { "Popular" }, true) }) { topic ->
                    query = if (topic == "Popular") "" else topic.lowercase()
                    typed = ""
                    focus.clearFocus()
                }
                found.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { wallpaper ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(0.56f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.cardBackground)
                                    .iosBounceClick { focus.clearFocus(); open = wallpaper }
                            ) { Thumbnail(wallpaper) }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground)
                when {
                    loading -> Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                    failed -> Column(card) {
                        IosRow("Cannot reach ${source.label}", subtitle = "Check your connection, or try the other service")
                        IosRow("Try Again", titleColor = colors.accent, onClick = { attempt++ })
                    }
                    next != null -> Column(card) {
                        IosRow("Show More", titleColor = colors.accent, onClick = { scope.launch { next?.let { load(it) } } })
                    }
                    found.isEmpty() -> Column(card) { IosRow("No wallpapers found") }
                }
                Text(
                    "Pictures come from ${if (source == WallpaperSource.WALLHAVEN) "wallhaven.cc" else "Wikimedia Commons"}. " +
                        "Nothing is stored until you choose one.",
                    style = SafariTypography.caption,
                    color = colors.secondaryLabel,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Chips(labels: List<String>, chosen: String?, onChoose: (String) -> Unit) {
    val colors = SafariTheme.colors
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { label ->
            Text(
                label,
                style = SafariTypography.body.copy(fontWeight = FontWeight.Medium),
                color = if (label == chosen) Color.White else colors.label,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (label == chosen) colors.accent else colors.cardBackground)
                    .iosBounceClick { onChoose(label) }
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun Thumbnail(wallpaper: WebWallpaper) {
    val context = LocalContext.current
    val image by produceState<Bitmap?>(null, wallpaper.key) {
        value = withContext(Dispatchers.IO) { WebWallpapers.thumbnail(context, wallpaper) }
    }
    image?.let {
        Image(it.asImageBitmap(), contentDescription = wallpaper.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun WallpaperDetail(wallpaper: WebWallpaper, onPick: (String) -> Unit) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(wallpaper.key) { mutableStateOf(false) }
    var note by remember(wallpaper.key) { mutableStateOf<String?>(null) }
    var isSet by remember(wallpaper.key) { mutableStateOf(false) }

    fun work(job: suspend () -> Unit) {
        busy = true
        note = null
        scope.launch {
            job()
            busy = false
        }
    }

    fun download() = work {
        val saved = withContext(Dispatchers.IO) { WebWallpapers.saveToPhotos(context, wallpaper) }
        note = if (saved) "Downloaded to Photos, in Pictures/Safari." else "Download failed. Check your connection."
    }

    // Only Android 9 and older ask before a picture is added to the gallery
    val askToWrite = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) download() else note = "Photos access was not allowed."
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.width(210.dp).aspectRatio(0.5f).clip(RoundedCornerShape(26.dp)).background(colors.cardBackground),
            contentAlignment = Alignment.Center
        ) {
            Thumbnail(wallpaper)
            if (busy) CircularProgressIndicator(color = Color.White)
        }
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground)) {
        IosRow(
            if (isSet) "Background Set" else "Set as Background",
            titleColor = if (isSet) colors.secondaryLabel else colors.accent,
            onClick = if (isSet || busy) null else ({
                work {
                    val id = withContext(Dispatchers.IO) { WebWallpapers.keep(context, wallpaper) }
                    if (id != null) {
                        onPick(id)
                        isSet = true
                    } else note = "Download failed. Check your connection."
                }
            })
        )
        IosRow(
            "Download",
            titleColor = colors.accent,
            onClick = if (busy) null else ({
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                ) askToWrite.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else download()
            })
        )
    }
    note?.let {
        Text(it, style = SafariTypography.caption, color = colors.secondaryLabel, modifier = Modifier.padding(horizontal = 4.dp))
    }
    Text(wallpaper.credit, style = SafariTypography.caption, color = colors.secondaryLabel, modifier = Modifier.padding(horizontal = 4.dp))
}
