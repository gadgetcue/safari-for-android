package com.ios.safari.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Finds the picture a site wants on the Home Screen. */
object WebAppIcon {
    private const val LIMIT = 2_000_000

    private fun bytes(address: String): ByteArray? = runCatching {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        try {
            if (connection.responseCode != 200) return null
            connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16384)
                while (out.size() <= LIMIT) {
                    val read = input.read(buffer)
                    if (read < 0) return out.toByteArray()
                    out.write(buffer, 0, read)
                }
                null
            }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun attribute(tag: String, name: String): String? =
        Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
            .find(tag)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.replace("&amp;", "&")

    private fun largest(sizes: String?): Int =
        sizes?.split(' ')?.maxOfOrNull { it.substringBefore('x').toIntOrNull() ?: 0 } ?: 0

    /** Icon addresses named by a page, best first: the Apple touch icon, then the manifest's. */
    fun candidates(pageUrl: String, html: String, manifest: (String) -> String?): List<String> {
        val base = runCatching { URL(pageUrl) }.getOrNull() ?: return emptyList()
        fun absolute(from: URL, href: String) = runCatching { URL(from, href).toString() }.getOrNull()
        val links = Regex("""<link\b[^>]*>""", RegexOption.IGNORE_CASE).findAll(html).map { it.value }.toList()
        fun linked(rel: String) = links.filter { attribute(it, "rel")?.lowercase()?.split(' ')?.contains(rel) == true }

        val touch = (linked("apple-touch-icon") + linked("apple-touch-icon-precomposed"))
            .sortedByDescending { largest(attribute(it, "sizes")) }
            .mapNotNull { tag -> attribute(tag, "href")?.let { absolute(base, it) } }

        val fromManifest = linked("manifest").firstNotNullOfOrNull { tag ->
            val address = attribute(tag, "href")?.let { absolute(base, it) } ?: return@firstNotNullOfOrNull null
            runCatching {
                val icons = JSONObject(manifest(address) ?: return@firstNotNullOfOrNull null).getJSONArray("icons")
                (0 until icons.length()).map { icons.getJSONObject(it) }
                    .sortedByDescending { largest(it.optString("sizes")) }
                    .mapNotNull { absolute(URL(address), it.getString("src")) }
            }.getOrNull()
        }.orEmpty()

        val icons = linked("icon").sortedByDescending { largest(attribute(it, "sizes")) }
            .mapNotNull { tag -> attribute(tag, "href")?.let { absolute(base, it) } }

        return (touch + listOfNotNull(absolute(base, "/apple-touch-icon.png")) + fromManifest + icons).distinct()
    }

    suspend fun fetch(pageUrl: String): Bitmap? = withContext(Dispatchers.IO) {
        if (Uri.parse(pageUrl).scheme?.startsWith("http") != true) return@withContext null
        val html = bytes(pageUrl)?.decodeToString().orEmpty()
        candidates(pageUrl, html) { bytes(it)?.decodeToString() }.take(6).firstNotNullOfOrNull { address ->
            val data = bytes(address) ?: return@firstNotNullOfOrNull null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outWidth > 2048 || bounds.outHeight > 2048) null
            else BitmapFactory.decodeByteArray(data, 0, data.size)
        }
    }

    /**
     * An adaptive launcher icon. Launchers show the middle two thirds, so a full icon fills
     * that; a small favicon sits in the middle of a white tile; no icon gets the first letter.
     */
    fun tile(source: Bitmap?, title: String): Bitmap {
        val size = 432
        val visible = size * 2 / 3
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val full = source != null && source.width >= 96
        if (source != null) {
            val corner = source.getPixel(0, 0)
            canvas.drawColor(if (full && Color.alpha(corner) == 255) corner else Color.WHITE)
            val side = if (full) visible.toFloat() else visible * 0.6f
            val left = (size - side) / 2f
            canvas.drawBitmap(source, null, RectF(left, left, left + side, left + side), paint)
        } else {
            canvas.drawColor(Color.rgb(142, 142, 147))
            paint.color = Color.WHITE
            paint.textSize = visible * 0.55f
            paint.textAlign = Paint.Align.CENTER
            paint.isFakeBoldText = true
            val letter = title.trim().take(1).uppercase().ifEmpty { "?" }
            canvas.drawText(letter, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
        }
        return out
    }
}
