package com.ios.safari.engine

import com.ios.safari.BuildConfig
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class OnlineWallpaper(
    val id: String,
    val name: String,
    val category: String,
    val dark: Boolean = false,
    val bytes: Long = 0
) {
    /** What the Start Page setting stores. The d or l says which colour of title reads on it. */
    val wallpaperId get() = "${OnlineWallpapers.PREFIX}${if (dark) "d" else "l"}:$id"
}

@Serializable
private data class Catalog(val wallpapers: List<OnlineWallpaper>)

/**
 * The wallpaper gallery. Nothing is inside the app: the list, the small previews and the pictures
 * come from the project's "wallpapers" branch when asked for, and are kept once fetched.
 * Every call that reads the network blocks, so run it off the main thread.
 */
object OnlineWallpapers {
    const val PREFIX = "online:"
    private const val BASE = "https://raw.githubusercontent.com/gadgetcue/safari-for-android/wallpapers/"
    private const val LIMIT = 8L * 1024 * 1024
    private val NAME = Regex("[a-z0-9-]{1,60}")
    private val json = Json { ignoreUnknownKeys = true }

    fun isOnline(wallpaperId: String) = name(wallpaperId) != null

    fun isDark(wallpaperId: String) = isOnline(wallpaperId) && wallpaperId.startsWith("${PREFIX}d:")

    /** The file name in a stored id, or null when it is not one of ours or could leave its folder. */
    fun name(wallpaperId: String): String? =
        wallpaperId.takeIf { it.startsWith("${PREFIX}d:") || it.startsWith("${PREFIX}l:") }
            ?.substring(PREFIX.length + 2)?.takeIf { NAME.matches(it) }

    fun parse(text: String): List<OnlineWallpaper> =
        json.decodeFromString<Catalog>(text).wallpapers.filter { NAME.matches(it.id) }

    private fun folder(context: Context) = File(context.filesDir, "online_wallpapers")

    fun file(context: Context, name: String) = File(folder(context), "$name.webp")

    fun downloaded(context: Context): Set<String> =
        folder(context).list()?.filter { it.endsWith(".webp") }?.map { it.removeSuffix(".webp") }?.toSet().orEmpty()

    /** The newest list, or the one kept from last time when there is no connection. */
    fun catalog(context: Context): List<OnlineWallpaper>? {
        val kept = File(folder(context), "catalog.json")
        fetch("catalog.json", kept) { runCatching { parse(it.readText()).isNotEmpty() }.getOrDefault(false) }
        return runCatching { parse(kept.readText()) }.getOrNull()
    }

    fun thumbnail(context: Context, name: String): Bitmap? {
        val kept = File(context.cacheDir, "wallpaper_thumbs/$name.webp")
        if (!kept.isFile) fetch("thumb/$name.webp", kept, ::isPicture)
        return BitmapFactory.decodeFile(kept.path)
    }

    /** Fetches the full picture unless it is already here. */
    fun download(context: Context, name: String): Boolean =
        file(context, name).isFile || fetch("full/$name.webp", file(context, name), ::isPicture)

    fun remove(context: Context, name: String) {
        file(context, name).delete()
    }

    /** Puts a downloaded wallpaper in the phone's gallery, under Pictures/${BuildConfig.APP_NAME}. */
    fun saveToPhotos(context: Context, wallpaper: OnlineWallpaper): Boolean = runCatching {
        val picture = checkNotNull(BitmapFactory.decodeFile(file(context, wallpaper.id).path))
        val fileName = "${BuildConfig.APP_NAME} ${wallpaper.name}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${BuildConfig.APP_NAME}")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val folder = File(pictures, BuildConfig.APP_NAME).apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, File(folder, fileName).path)
            }
        }
        val resolver = context.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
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

    private fun isPicture(file: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    /** Replaces [target] only when the whole file arrived and [valid] accepts it. */
    private fun fetch(path: String, target: File, valid: (File) -> Boolean): Boolean = runCatching {
        target.parentFile?.mkdirs()
        val part = File.createTempFile("part", null, target.parentFile)
        try {
            val connection = URL(BASE + path).openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            try {
                check(connection.responseCode == 200)
                connection.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            check(total <= LIMIT)
                            out.write(buffer, 0, read)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            check(valid(part) && part.renameTo(target))
            true
        } finally {
            part.delete()
        }
    }.getOrDefault(false)
}
