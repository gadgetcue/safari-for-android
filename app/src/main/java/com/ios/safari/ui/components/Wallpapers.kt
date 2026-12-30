package com.ios.safari.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import com.ios.safari.engine.WebWallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/** A photo the person picked, kept as a copy so it survives the original being moved. */
object PhotoWallpaper {
    private const val PREFIX = "photo:"

    fun isPhoto(id: String) = id.startsWith(PREFIX)

    fun file(context: Context, id: String) = File(context.filesDir, "wallpaper_${id.removePrefix(PREFIX)}.jpg")

    /** Returns the new wallpaper id, or null when the picture cannot be read. */
    fun save(context: Context, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null
        // Camera photos record their turn separately from their pixels
        val turn = context.contentResolver.openInputStream(uri)?.use {
            when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                3 -> 180f
                6 -> 90f
                8 -> 270f
                else -> 0f
            }
        } ?: 0f
        val upright = if (turn == 0f) bitmap else android.graphics.Bitmap.createBitmap(
            bitmap, 0, 0, bitmap.width, bitmap.height, android.graphics.Matrix().apply { postRotate(turn) }, true
        )
        val id = PREFIX + System.currentTimeMillis()
        // The old photo goes only once the new one is safely written
        val target = file(context, id)
        val written = runCatching {
            target.outputStream().use { upright.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        }.getOrDefault(false)
        if (!written) {
            target.delete()
            return null
        }
        context.filesDir.listFiles { f -> f.name.startsWith("wallpaper_") && f.name != target.name }?.forEach { it.delete() }
        id
    }.getOrNull()
}

@Composable
fun PhotoWallpaperBackground(id: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val image = remember(id) {
        runCatching { BitmapFactory.decodeFile(PhotoWallpaper.file(context, id).path)?.asImageBitmap() }.getOrNull()
    }
    Box(modifier.fillMaxSize().background(Color(0xFF1C1C1E))) {
        if (image != null) {
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            // Keeps white titles readable on a bright photo
            Box(Modifier.fillMaxSize().background(Color(0x40000000)))
        }
    }
}

/** The last gallery picture drawn, so going back to the Start Page does not decode it again. */
private var lastWeb: Pair<String, ImageBitmap>? = null

/** The picture chosen in the online gallery, with a light scrim so the titles stand out. */
@Composable
fun WebWallpaperBackground(id: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val image by produceState(lastWeb?.takeIf { it.first == id }?.second, id) {
        value = lastWeb?.takeIf { it.first == id }?.second ?: withContext(Dispatchers.IO) {
            WebWallpapers.file(context, id)?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
                ?.also { lastWeb = id to it }
        }
    }
    val dark = WebWallpapers.isDark(id)
    Box(modifier.fillMaxSize().background(Color(if (dark) 0xFF1C1C1E else 0xFFF2F2F7))) {
        image?.let {
            Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(if (dark) 0x40000000 else 0x33FFFFFF)))
        }
    }
}

/** A plain background in any colour the person picks, stored as "color:RRGGBB". */
object ColorWallpaper {
    private const val PREFIX = "color:"

    fun isColor(id: String) = rgb(id) != null

    fun id(rgb: Int) = PREFIX + "%06X".format(rgb and 0xFFFFFF)

    fun rgb(id: String): Int? =
        id.takeIf { it.startsWith(PREFIX) && it.length == PREFIX.length + 6 }?.removePrefix(PREFIX)?.toIntOrNull(16)

    /** Whether white text reads better on it than black. */
    fun isDark(rgb: Int): Boolean {
        fun linear(channel: Int): Double {
            val c = (channel and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(rgb shr 16) + 0.7152 * linear(rgb shr 8) + 0.0722 * linear(rgb) < 0.2
    }
}

/** Wallpapers that need white titles. */
fun isDarkWallpaper(id: String) = ColorWallpaper.rgb(id)?.let { ColorWallpaper.isDark(it) } == true || PhotoWallpaper.isPhoto(id) || WebWallpapers.isDark(id) || id in setOf("obsidian", "peaks", "starlight", "tide", "ember")

/**
 * Whether the Start Page should dress itself dark or light to suit this background, or null to
 * follow the appearance setting. A colour or picture decides for itself, so titles stay readable.
 */
fun wallpaperTone(id: String, appDark: Boolean): Boolean? = when {
    ColorWallpaper.isColor(id) -> isDarkWallpaper(id)
    // A light picture is dimmed in dark mode
    WebWallpapers.isWeb(id) -> appDark || WebWallpapers.isDark(id)
    isDarkWallpaper(id) -> true
    else -> null
}

/**
 * Whether the strip of a downloaded picture that lies behind the clock is dark, as it shows in light
 * mode: cut to fill a screen [aspect] (width over height) and under the light veil. The gallery's own
 * light or dark label speaks for the whole picture, and a light one can still have a dark sky.
 */
fun darkBehindClock(width: Int, height: Int, aspect: Float, pixel: (Int, Int) -> Int): Boolean {
    if (width <= 0 || height <= 0 || aspect <= 0f) return false
    val shownWidth = minOf(width, (height * aspect).toInt()).coerceAtLeast(1)
    val shownHeight = minOf(height, (width / aspect).toInt()).coerceAtLeast(1)
    val left = (width - shownWidth) / 2
    val top = (height - shownHeight) / 2
    var total = 0.0
    var count = 0
    for (y in top until top + (shownHeight / 20).coerceAtLeast(1)) {
        for (x in left until left + shownWidth step (shownWidth / 40).coerceAtLeast(1)) {
            val c = pixel(x, y)
            val grey = 0.2126 * (c shr 16 and 0xFF) + 0.7152 * (c shr 8 and 0xFF) + 0.0722 * (c and 0xFF)
            total += grey * 0.8 + 255 * 0.2
            count++
        }
    }
    return total / count < 140
}

private fun DrawScope.ridge(base: Float, height: Float, waves: Float, phase: Float, color: Color) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(0f, h)
        for (step in 0..64) {
            val x = step / 64f
            val y = base + height * (sin(x * waves * 2f * PI.toFloat() + phase) * 0.6f + sin(x * waves * 5.3f + phase * 2f) * 0.4f)
            lineTo(x * w, y * h)
        }
        lineTo(w, h)
        close()
    }
    drawPath(path, color)
}

/** Draws the scenic wallpapers. Returns false for ids it does not know. */
fun DrawScope.drawScene(id: String): Boolean {
    val w = size.width
    val h = size.height
    when (id) {
        "peaks" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF17204A), Color(0xFF6B4E8E), Color(0xFFE8927C))))
            drawCircle(Color(0xFFFFE3B0), w * 0.09f, Offset(w * 0.72f, h * 0.38f))
            ridge(0.56f, 0.09f, 1.3f, 0.6f, Color(0xFF584478))
            ridge(0.68f, 0.08f, 1.7f, 2.4f, Color(0xFF3B2F5E))
            ridge(0.82f, 0.06f, 1.1f, 4.1f, Color(0xFF221C40))
        }
        "dunes" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFBFE3F5), Color(0xFFFBE7C6))))
            ridge(0.55f, 0.06f, 0.8f, 1.0f, Color(0xFFF2C98A))
            ridge(0.68f, 0.07f, 0.9f, 3.2f, Color(0xFFE5AC68))
            ridge(0.83f, 0.06f, 0.7f, 5.0f, Color(0xFFCB8A4E))
        }
        "tide" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF06283D), Color(0xFF1363A0))))
            listOf(0xFF1B7BB5, 0xFF2397C4, 0xFF35B3CC, 0xFF5CCBCB, 0xFF97E0CF).forEachIndexed { i, c ->
                ridge(0.34f + i * 0.14f, 0.035f, 1.4f + i * 0.2f, i * 1.7f, Color(c))
            }
        }
        "meadow" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFCDEBFF), Color(0xFFF1FAEE))))
            ridge(0.62f, 0.07f, 0.9f, 0.3f, Color(0xFFA8D88A))
            ridge(0.74f, 0.06f, 1.2f, 2.8f, Color(0xFF7DBF6B))
            ridge(0.87f, 0.04f, 1.6f, 4.6f, Color(0xFF559E55))
        }
        "starlight" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF05071A), Color(0xFF14204A), Color(0xFF2B2F6B))))
            var seed = 7L
            fun next(): Float {
                seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
                return (seed % 10000L) / 10000f
            }
            repeat(160) { drawCircle(Color.White.copy(alpha = 0.25f + next() * 0.7f), w * (0.0012f + next() * 0.0028f), Offset(next() * w, next() * h * 0.82f)) }
            ridge(0.86f, 0.04f, 1.2f, 1.9f, Color(0xFF070A1C))
        }
        "petals" -> {
            drawRect(Brush.linearGradient(listOf(Color(0xFFFFEEF4), Color(0xFFFFD9E6), Color(0xFFEBDCFF))))
            val colors = listOf(Color(0x66FF6F9C), Color(0x55FF9EBB), Color(0x559B7BFF))
            val center = Offset(w * 0.68f, h * 0.62f)
            repeat(12) { i ->
                rotate(i * 30f, center) {
                    drawOval(colors[i % 3], Offset(center.x - w * 0.09f, center.y - w * 0.56f), Size(w * 0.18f, w * 0.52f))
                }
            }
        }
        "ember" -> {
            drawRect(Color(0xFF140A10))
            listOf(Triple(0.2f, 0.25f, 0xCCD9480F), Triple(0.85f, 0.45f, 0xAAC2255C), Triple(0.35f, 0.8f, 0x99F08C00)).forEach { (x, y, c) ->
                val at = Offset(w * x, h * y)
                drawCircle(Brush.radialGradient(listOf(Color(c), Color.Transparent), at, w * 0.85f), w * 0.85f, at)
            }
        }
        else -> return false
    }
    return true
}
