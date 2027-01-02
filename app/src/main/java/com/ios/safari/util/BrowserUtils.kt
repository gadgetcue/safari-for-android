package com.ios.safari.util

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.SearchEngine
import com.ios.safari.data.TabItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.DecimalFormat
import java.util.Calendar
import java.util.Locale

object BrowserUtils {

    /** Whether two addresses ask a server for the same thing. */
    private val hostAndPort = Regex("^([\\w-]+(\\.[\\w-]+)+|localhost):\\d+([/?#].*)?$")

    /** A typed address with https:// put on when it has no scheme, "host:8080" included. */
    fun withScheme(address: String): String = address.trim().let {
        if (':' in it && !hostAndPort.matches(it)) it else "https://$it"
    }

    fun isSameAddress(a: String, b: String): Boolean =
        a.substringBefore('#').trimEnd('/').equals(b.substringBefore('#').trimEnd('/'), ignoreCase = true)


    private val urlPattern = Regex(
        "^(https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:\\d+)?([/?#].*)?$|^localhost(:\\d+)?(/.*)?$|^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(/.*)?$"
    )

    fun resolveInputToUrl(
        input: String,
        searchEngine: SearchEngine,
        httpsUpgrade: Boolean = true
    ): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return TabItem.START_PAGE_URL
        if (trimmed.startsWith("safari://") || trimmed.startsWith("about:") || trimmed.startsWith("file://")) {
            return trimmed
        }
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            return if (httpsUpgrade && !isLocalAddress(trimmed.substring(7))) {
                "https://" + trimmed.substring(7)
            } else trimmed
        }
        if (trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        if (!trimmed.contains(' ') && urlPattern.matches(trimmed)) {
            val scheme = if (httpsUpgrade && !isLocalAddress(trimmed)) "https://" else "http://"
            return "$scheme$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return searchEngine.searchUrlTemplate.replace("%s", encoded)
    }

    /** This phone or the home network, such as a router's page: these rarely have a certificate. */
    internal fun isLocalAddress(address: String): Boolean {
        val host = address.substringBefore('/').substringBefore('?').substringBefore(':').lowercase()
        return host == "localhost" || host.endsWith(".local") ||
            Regex("(127|10|192\\.168|172\\.(1[6-9]|2\\d|3[01])|169\\.254)(\\.\\d{1,3}){2,3}").matches(host)
    }

    fun formatDisplayDomain(url: String): String {
        if (url.isBlank() || url == TabItem.START_PAGE_URL) return "Start Page"
        return try {
            val uri = Uri.parse(url)
            val host = uri.host ?: return url
            host.removePrefix("www.").removePrefix("m.")
        } catch (_: Exception) {
            url.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')
        }
    }

    fun isGoogleHost(host: String): Boolean =
        Regex("(^|\\.)(google\\.(com?\\.)?[a-z]{2,3}|recaptcha\\.net)$").containsMatchIn(host.lowercase())

    fun extractHost(url: String): String {
        return try {
            Uri.parse(url).host?.lowercase()?.removePrefix("www.") ?: ""
        } catch (_: Exception) {
            url.substringAfter("://", "").substringBefore('/').substringBefore(':').lowercase().removePrefix("www.")
        }
    }

    fun isSecureUrl(url: String): Boolean = url.startsWith("https://", ignoreCase = true)

    fun parseHexColor(raw: String?): Color? {
        if (raw.isNullOrBlank()) return null
        return try {
            val value = raw.trim()
            val colorInt = when {
                value.startsWith("#") && value.length == 4 -> {
                    val r = value[1]; val g = value[2]; val b = value[3]
                    android.graphics.Color.parseColor("#$r$r$g$g$b$b")
                }
                value.startsWith("#") -> android.graphics.Color.parseColor(value)
                value.startsWith("rgb", ignoreCase = true) -> {
                    val nums = Regex("\\d+").findAll(value).map { it.value.toInt().coerceIn(0, 255) }.toList()
                    if (nums.size >= 3) android.graphics.Color.rgb(nums[0], nums[1], nums[2]) else return null
                }
                else -> return null
            }
            Color(colorInt)
        } catch (_: Exception) {
            null
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var idx = 0
        while (value >= 1024 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        val df = DecimalFormat(if (idx == 0) "#" else "#.#")
        return "${df.format(value)} ${units[idx]}"
    }

    fun describeDownload(item: DownloadItem): String =
        describeProgress(item.status, item.downloadedBytes, item.sizeBytes, item.bytesPerSecond, item.error)

    fun describeProgress(status: String, downloaded: Long, total: Long, bytesPerSecond: Long, error: String = ""): String {
        val done = if (downloaded > 0L) formatFileSize(downloaded) else "0 B"
        val amount = if (total > 0L) "$done of ${formatFileSize(total)}" else "$done downloaded"
        return when (status) {
            "downloading" -> buildList {
                add(amount)
                if (bytesPerSecond > 0L) {
                    add("${formatFileSize(bytesPerSecond)}/s")
                    if (total > downloaded) add("${formatDuration((total - downloaded + bytesPerSecond - 1) / bytesPerSecond)} left")
                }
            }.joinToString(" • ")
            "paused" -> "${error.ifBlank { "Paused" }} • $amount"
            "failed" -> if (error.isBlank()) "Failed • Tap to try again" else "$error • Tap to try again"
            else -> formatFileSize(total)
        }
    }

    fun formatDuration(seconds: Long): String = when {
        seconds < 60 -> "$seconds sec"
        seconds < 3600 -> "${seconds / 60} min" + (seconds % 60).let { if (seconds < 600 && it > 0) " $it sec" else "" }
        else -> "${seconds / 3600} hr ${seconds % 3600 / 60} min"
    }

    fun formatDayBucket(timestamp: Long): String {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        // Counted between midnights, so New Year and daylight saving changes don't matter
        val dayDiff = ((startOfDay(now.timeInMillis) - startOfDay(timestamp) + 43_200_000L) / 86_400_000L).toInt()
        return when {
            dayDiff == 0 -> "Today"
            dayDiff == 1 -> "Yesterday"
            dayDiff in 2..6 -> cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.getDefault()) ?: "Earlier"
            else -> "${cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.getDefault())} ${cal.get(Calendar.DAY_OF_MONTH)}"
        }
    }

    fun startOfDay(timestamp: Long): Long = Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun generateQrCodeBitmap(content: String, sizePx: Int = 560): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(
                        x,
                        y,
                        if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                    )
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun buildTranslateUrl(url: String, targetLang: String = "en"): String {
        val encoded = URLEncoder.encode(url, "UTF-8")
        return "https://translate.google.com/translate?sl=auto&tl=$targetLang&u=$encoded"
    }

    suspend fun fetchSearchSuggestions(query: String, engine: SearchEngine): List<String> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(q, "UTF-8")
                val urlStr = engine.suggestionUrlTemplate.replace("%s", encoded)
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                parseSuggestionsJson(text)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    internal fun parseSuggestionsJson(raw: String): List<String> {
        return try {
            val element = Json.parseToJsonElement(raw.trim())
            if (element is kotlinx.serialization.json.JsonArray) {
                val arr = element.jsonArray
                if (arr.size >= 2 && arr[1] is kotlinx.serialization.json.JsonArray) {
                    arr[1].jsonArray
                        .take(6)
                        .mapNotNull { it.jsonPrimitive.content.takeIf(String::isNotBlank) }
                } else emptyList()
            } else {
                val obj = element.jsonObject
                obj["r"]?.jsonArray
                    ?.take(6)
                    ?.mapNotNull { it.jsonObject["k"]?.jsonPrimitive?.content?.takeIf(String::isNotBlank) }
                    ?: emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
