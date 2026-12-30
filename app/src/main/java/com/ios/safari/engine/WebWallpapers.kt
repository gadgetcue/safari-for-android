package com.ios.safari.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One picture found on a wallpaper service. */
data class WebWallpaper(
    val key: String,
    val thumb: String,
    val full: String,
    val title: String,
    /** Who made it and under what terms, as the service tells it. */
    val credit: String
)

data class WebPage(val wallpapers: List<WebWallpaper>, /** Null at the end. */ val next: Int?)

enum class WallpaperSource(val label: String, val first: Int) {
    WALLHAVEN("Wallhaven", 1),
    COMMONS("Wikimedia", 0)
}

/**
 * The online wallpaper gallery: searches free services that need no account, and keeps only the
 * picture the person chooses. Every call here that reads the network blocks.
 */
object WebWallpapers {
    private const val PREFIX = "web:"
    private const val AGENT = "SafariForAndroid (wallpaper gallery)"
    private const val LIMIT = 40L * 1024 * 1024
    private const val COMMONS_PAGE = 40

    // --- What the Start Page setting stores: web:d:<number> or web:l:<number> ---

    private val ID = Regex("web:([dl]):(\\d{1,19})")

    fun isWeb(wallpaperId: String) = ID.matches(wallpaperId)

    fun isDark(wallpaperId: String) = ID.matchEntire(wallpaperId)?.groupValues?.get(1) == "d"

    fun id(dark: Boolean, number: Long) = "$PREFIX${if (dark) "d" else "l"}:$number"

    /** Named like a picked photo, so backups carry it the same way. */
    fun file(context: Context, wallpaperId: String): File? =
        ID.matchEntire(wallpaperId)?.let { File(context.filesDir, "wallpaper_${it.groupValues[2]}.jpg") }

    // --- Searching ---

    fun searchUrl(source: WallpaperSource, query: String, page: Int): String {
        val words = query.trim()
        return when (source) {
            WallpaperSource.WALLHAVEN ->
                "https://wallhaven.cc/api/v1/search?categories=100&purity=100&ratios=portrait&atleast=1080x1920" +
                    (if (words.isEmpty()) "&sorting=toplist&topRange=1y" else "&sorting=favorites&q=${encode(words)}") +
                    "&page=$page"
            WallpaperSource.COMMONS ->
                "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6" +
                    "&gsrlimit=$COMMONS_PAGE&gsroffset=$page" +
                    "&gsrsearch=${encode("incategory:\"Featured pictures on Wikimedia Commons\" filetype:bitmap $words".trim())}" +
                    "&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=330" +
                    "&iiextmetadatafilter=Artist%7CLicenseShortName"
        }
    }

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")

    /** Null when the service cannot be reached or answers with something else. */
    fun search(source: WallpaperSource, query: String, page: Int): WebPage? = runCatching {
        val text = String(read(searchUrl(source, query, page), 4L * 1024 * 1024))
        if (source == WallpaperSource.WALLHAVEN) parseWallhaven(text) else parseCommons(text)
    }.getOrNull()

    private fun JsonElement?.obj() = this as? JsonObject
    private fun JsonElement?.text() = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement?.number() = text()?.toIntOrNull()
    private fun secure(url: String?) = url?.takeIf { it.startsWith("https://") }

    fun parseWallhaven(text: String): WebPage {
        val root = Json.parseToJsonElement(text).jsonObject
        val found = root.getValue("data").jsonArray.mapNotNull { element ->
            val item = element.obj() ?: return@mapNotNull null
            val key = item["id"].text() ?: return@mapNotNull null
            WebWallpaper(
                key = "wh-$key",
                thumb = secure(item["thumbs"].obj()?.get("original").text()) ?: return@mapNotNull null,
                full = secure(item["path"].text()) ?: return@mapNotNull null,
                title = item["resolution"].text() ?: "Wallpaper",
                credit = "From wallhaven.cc/w/$key. Rights stay with its maker."
            )
        }
        val meta = root["meta"].obj()
        val current = meta?.get("current_page").number() ?: 1
        val last = meta?.get("last_page").number() ?: current
        return WebPage(found, (current + 1).takeIf { current < last })
    }

    /** Only upright pictures are kept, since a wide one would be mostly cut away on a phone. */
    fun parseCommons(text: String): WebPage {
        val root = Json.parseToJsonElement(text).jsonObject
        val pages = root["query"].obj()?.get("pages").obj()?.values?.mapNotNull { it.obj() }.orEmpty()
        val found = pages.sortedBy { it["index"].number() ?: 0 }.mapNotNull { page ->
            val info = (page["imageinfo"] as? kotlinx.serialization.json.JsonArray)?.firstOrNull().obj() ?: return@mapNotNull null
            val width = info["width"].number() ?: return@mapNotNull null
            val height = info["height"].number() ?: return@mapNotNull null
            if (height <= width) return@mapNotNull null
            val thumb = secure(info["thumburl"].text()) ?: return@mapNotNull null
            // Commons serves set widths; a picture smaller than the large one is taken as it is
            val full = if (width > 1920) thumb.replace("330px-", "1920px-") else secure(info["url"].text()) ?: return@mapNotNull null
            val meta = info["extmetadata"].obj()
            fun value(name: String) = meta?.get(name).obj()?.get("value").text()?.let(::plain)?.takeIf { it.isNotBlank() }
            val title = page["title"].text().orEmpty().removePrefix("File:").substringBeforeLast('.')
            WebWallpaper(
                key = "wm-${page["pageid"].text()}",
                thumb = thumb,
                full = full,
                title = title.take(60),
                credit = listOfNotNull(value("Artist")?.take(80), value("LicenseShortName"), "Wikimedia Commons").joinToString(", ")
            )
        }
        val next = root["continue"].obj()?.get("gsroffset").number()
        return WebPage(found, next)
    }

    private fun plain(html: String) = html.replace(Regex("<[^>]*>"), " ").replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()

    // --- Pictures ---

    private fun read(url: String, limit: Long): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", AGENT)
        try {
            check(connection.responseCode == 200)
            return connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(out.size() + count <= limit)
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    fun thumbnail(context: Context, wallpaper: WebWallpaper): Bitmap? = runCatching {
        val kept = File(context.cacheDir, "web_thumbs/${wallpaper.key.replace(Regex("[^A-Za-z0-9-]"), "")}")
        if (!kept.isFile) {
            kept.parentFile?.mkdirs()
            val part = File.createTempFile("part", null, kept.parentFile)
            part.writeBytes(read(wallpaper.thumb, 2L * 1024 * 1024))
            part.renameTo(kept)
        }
        BitmapFactory.decodeFile(kept.path)
    }.getOrNull()

    /** The full picture, no bigger than a phone needs. */
    private fun fetch(wallpaper: WebWallpaper): Bitmap? = runCatching {
        val bytes = read(wallpaper.full, LIMIT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3200) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    /** Whether white titles read better on [picture], judged over the part the Start Page writes on. */
    private fun isDark(picture: Bitmap): Boolean {
        val small = Bitmap.createScaledBitmap(picture, 24, 48, true)
        var total = 0.0
        var count = 0
        for (y in 2 until 36) for (x in 0 until 24) {
            val c = small.getPixel(x, y)
            total += 0.2126 * linear(c shr 16) + 0.7152 * linear(c shr 8) + 0.0722 * linear(c)
            count++
        }
        return total / count < 0.22
    }

    private fun linear(channel: Int): Double {
        val c = (channel and 0xFF) / 255.0
        return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    /** Downloads it as the Start Page background and returns the new wallpaper id. */
    fun keep(context: Context, wallpaper: WebWallpaper): String? = runCatching {
        val picture = checkNotNull(fetch(wallpaper))
        val number = System.currentTimeMillis()
        val id = id(isDark(picture), number)
        val target = checkNotNull(file(context, id))
        val part = File(target.path + ".part")
        part.outputStream().use { check(picture.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
        // Only one background is kept
        context.filesDir.listFiles { f -> f.name.startsWith("wallpaper_") && f != part }?.forEach { it.delete() }
        check(part.renameTo(target))
        id
    }.getOrNull()

    /** Puts it in the phone's gallery, under Pictures/Safari. */
    fun saveToPhotos(context: Context, wallpaper: WebWallpaper): Boolean = runCatching {
        val picture = checkNotNull(fetch(wallpaper))
        val name = "Safari ${wallpaper.key}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Safari")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val folder = File(pictures, "Safari").apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, File(folder, name).path)
            }
        }
        val resolver = context.contentResolver
        val uri: Uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { check(picture.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }.isSuccess
}
