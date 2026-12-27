package com.ios.safari.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ios.safari.engine.OnlineWallpaper
import com.ios.safari.engine.OnlineWallpapers
import com.ios.safari.ui.components.IosRow
import com.ios.safari.ui.components.iosBounceClick
import com.ios.safari.ui.icons.SafariGlyph
import com.ios.safari.ui.icons.SafariIcon
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The "Online Wallpapers" page of Customize Start Page. */
@Composable
internal fun OnlineWallpaperGallery(selected: String, onPick: (String) -> Unit, onBack: () -> Unit) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    val wallpapers by produceState(emptyList<OnlineWallpaper>(), attempt) {
        loading = true
        value = withContext(Dispatchers.IO) { OnlineWallpapers.catalog(context) }.orEmpty()
        loading = false
    }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var downloaded by remember { mutableStateOf(OnlineWallpapers.downloaded(context)) }
    val open = wallpapers.firstOrNull { it.id == openId }

    fun back() = if (openId != null) openId = null else onBack()
    BackHandler { back() }

    SheetScaffold(
        open?.name ?: "Online Wallpapers",
        button = { at ->
            Box(
                at.size(44.dp).clip(CircleShape).background(colors.cardBackground).iosBounceClick(onClick = { back() }),
                contentAlignment = Alignment.Center
            ) { SafariGlyph(SafariIcon.Back, colors.label, size = 18.dp, strokeWidth = 2.2f) }
        }
    ) {
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when {
                open != null -> WallpaperDetail(
                    open,
                    inUse = selected == open.wallpaperId,
                    isDownloaded = open.id in downloaded,
                    onDownloadedChange = { downloaded = OnlineWallpapers.downloaded(context) },
                    onPick = onPick
                )
                wallpapers.isEmpty() && loading -> Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent)
                }
                wallpapers.isEmpty() -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground)) {
                    IosRow("Cannot load wallpapers", subtitle = "Check your connection")
                    IosRow("Try Again", titleColor = colors.accent, onClick = { attempt++ })
                }
                else -> {
                    val categories = wallpapers.map { it.category }.distinct()
                    val shown = category?.takeIf { it in categories } ?: categories.first()
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { name ->
                            Text(
                                name,
                                style = SafariTypography.body.copy(fontWeight = FontWeight.Medium),
                                color = if (name == shown) Color.White else colors.label,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (name == shown) colors.accent else colors.cardBackground)
                                    .iosBounceClick { category = name }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                    wallpapers.filter { it.category == shown }.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { wallpaper ->
                                val inUse = selected == wallpaper.wallpaperId
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .aspectRatio(300f / 650f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.cardBackground)
                                        .iosBounceClick { openId = wallpaper.id }
                                        .border(if (inUse) 3.dp else 0.dp, if (inUse) colors.accent else Color.Transparent, RoundedCornerShape(14.dp))
                                ) {
                                    Thumbnail(wallpaper)
                                    if (wallpaper.id in downloaded) {
                                        Box(
                                            Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Color(0x99000000)),
                                            contentAlignment = Alignment.Center
                                        ) { SafariGlyph(SafariIcon.Check, Color.White, size = 13.dp, strokeWidth = 2.4f) }
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Text(
                        "Original artwork made for this app. Downloaded only when you choose one.",
                        style = SafariTypography.caption,
                        color = colors.secondaryLabel,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Thumbnail(wallpaper: OnlineWallpaper) {
    val context = LocalContext.current
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, wallpaper.id) {
        value = withContext(Dispatchers.IO) { OnlineWallpapers.thumbnail(context, wallpaper.id)?.asImageBitmap() }
    }
    image?.let { Image(it, contentDescription = wallpaper.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
}

@Composable
private fun WallpaperDetail(
    wallpaper: OnlineWallpaper,
    inUse: Boolean,
    isDownloaded: Boolean,
    onDownloadedChange: () -> Unit,
    onPick: (String) -> Unit
) {
    val colors = SafariTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(wallpaper.id) { mutableStateOf(false) }
    var note by remember(wallpaper.id) { mutableStateOf<String?>(null) }

    fun fetchThen(after: suspend () -> Unit) {
        busy = true
        note = null
        scope.launch {
            val ok = withContext(Dispatchers.IO) { OnlineWallpapers.download(context, wallpaper.id) }
            onDownloadedChange()
            if (ok) after() else note = "Download failed. Check your connection."
            busy = false
        }
    }

    fun saveToPhotos() = fetchThen {
        val saved = withContext(Dispatchers.IO) { OnlineWallpapers.saveToPhotos(context, wallpaper) }
        note = if (saved) "Saved to Photos, in Pictures/Safari." else "Could not save to Photos."
    }

    // Only Android 9 and older ask before a picture is added to the gallery
    val askToWrite = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) saveToPhotos() else note = "Photos access was not allowed."
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.width(210.dp).aspectRatio(300f / 650f).clip(RoundedCornerShape(26.dp)).background(colors.cardBackground),
            contentAlignment = Alignment.Center
        ) {
            Thumbnail(wallpaper)
            if (busy) CircularProgressIndicator(color = Color.White)
        }
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.cardBackground)) {
        IosRow(
            if (inUse) "Current Background" else "Set as Background",
            titleColor = if (inUse) colors.secondaryLabel else colors.accent,
            onClick = if (inUse || busy) null else ({ fetchThen { onPick(wallpaper.wallpaperId) } })
        )
        IosRow(
            if (isDownloaded) "Downloaded" else "Download",
            value = if (wallpaper.bytes > 0) "${(wallpaper.bytes + 1023) / 1024} KB" else null,
            titleColor = if (isDownloaded) colors.secondaryLabel else colors.accent,
            onClick = if (isDownloaded || busy) null else ({ fetchThen { note = "Downloaded. It now works offline." } })
        )
        IosRow(
            "Save to Photos",
            titleColor = colors.accent,
            onClick = if (busy) null else ({
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                ) askToWrite.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else saveToPhotos()
            })
        )
        if (isDownloaded && !inUse) {
            IosRow(
                "Remove Download",
                titleColor = colors.destructive,
                onClick = if (busy) null else ({
                    OnlineWallpapers.remove(context, wallpaper.id)
                    note = null
                    onDownloadedChange()
                })
            )
        }
    }
    note?.let {
        Text(it, style = SafariTypography.caption, color = colors.secondaryLabel, modifier = Modifier.padding(horizontal = 4.dp))
    }
}
