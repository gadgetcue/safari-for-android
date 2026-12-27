package com.ios.safari.engine

import java.net.URLDecoder

/**
 * Works out what a downloaded file is called: the server's Content-Disposition header first, then the
 * address, with the extension filled in from the content type. Android's URLUtil.guessFileName falls
 * back to "downloadfile.bin" for many servers, which is why it is not used.
 */
object DownloadNames {

    private val mimeByExtension = mapOf(
        "apk" to "application/vnd.android.package-archive", "apks" to "application/octet-stream",
        "xapk" to "application/octet-stream", "pdf" to "application/pdf", "zip" to "application/zip",
        "rar" to "application/vnd.rar", "7z" to "application/x-7z-compressed", "gz" to "application/gzip",
        "tar" to "application/x-tar", "exe" to "application/vnd.microsoft.portable-executable",
        "dmg" to "application/x-apple-diskimage", "iso" to "application/x-iso9660-image",
        "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png", "gif" to "image/gif",
        "webp" to "image/webp", "svg" to "image/svg+xml", "heic" to "image/heic", "avif" to "image/avif",
        "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "wav" to "audio/x-wav", "ogg" to "audio/ogg",
        "flac" to "audio/flac", "mp4" to "video/mp4", "webm" to "video/webm", "mkv" to "video/x-matroska",
        "mov" to "video/quicktime", "txt" to "text/plain", "csv" to "text/csv", "html" to "text/html",
        "json" to "application/json", "xml" to "text/xml", "epub" to "application/epub+zip",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "ics" to "text/calendar", "vcf" to "text/x-vcard", "torrent" to "application/x-bittorrent"
    )

    // The first extension listed for a type wins, so "jpeg" never beats "jpg"
    private val extensionByMime = HashMap<String, String>().apply {
        mimeByExtension.forEach { (ext, mime) -> if (mime != "application/octet-stream") putIfAbsent(mime, ext) }
        put("application/x-zip-compressed", "zip")
        put("application/x-rar-compressed", "rar")
        put("audio/mp3", "mp3")
        put("application/x-msdownload", "exe")
    }

    /** Addresses ending in these are scripts that hand out some other file. */
    private val scripts = setOf("php", "asp", "aspx", "jsp", "cgi", "ashx", "do", "action", "pl")

    fun extensionOf(name: String): String =
        name.substringAfterLast('.', "").lowercase().takeIf { it.length in 1..8 && it.all(Char::isLetterOrDigit) }.orEmpty()

    /** The type to record for a file: the extension knows better than a generic header. */
    fun mimeFor(name: String, serverType: String): String {
        val server = serverType.substringBefore(';').trim().lowercase()
        return mimeByExtension[extensionOf(name)]?.takeIf { it != "application/octet-stream" }
            ?: server.takeIf { '/' in it && '*' !in it }
            ?: "application/octet-stream"
    }

    fun resolve(url: String, contentDisposition: String, mimeType: String, originalUrl: String = url): String {
        val header = fromDisposition(contentDisposition)
        val name = header
            ?: fromQuery(url) ?: fromQuery(originalUrl)
            ?: fromPath(url, scriptsToo = false) ?: fromPath(originalUrl, scriptsToo = false)
            ?: fromPath(url, scriptsToo = true)
            ?: "download"
        return withExtension(sanitize(name), mimeType)
    }

    /** Keeps a real extension, and only adds one when there is none or it belongs to a script. */
    fun withExtension(name: String, mimeType: String): String {
        val current = extensionOf(name)
        val wanted = extensionByMime[mimeType.substringBefore(';').trim().lowercase()]
        return when {
            wanted == null -> name
            current.isEmpty() -> "$name.$wanted"
            current in scripts && wanted != "html" -> name.substringBeforeLast('.') + ".$wanted"
            else -> name
        }
    }

    fun sanitize(name: String): String {
        val clean = name.replace('\\', '/').substringAfterLast('/')
            .replace(Regex("[:*?\"<>|\\p{Cntrl}]"), "_").trim('.', ' ')
        if (clean.isEmpty()) return "download"
        if (clean.length <= 120) return clean
        val ext = extensionOf(clean)
        return if (ext.isEmpty()) clean.take(120) else clean.take(119 - ext.length) + "." + ext
    }

    fun fromDisposition(header: String): String? {
        if (header.isBlank()) return null
        // RFC 5987: filename*=UTF-8''%E2%82%AC.pdf wins over the plain form
        Regex("""filename\*\s*=\s*"?([\w-]+)'[^']*'([^";]+)""", RegexOption.IGNORE_CASE).find(header)?.let {
            decode(it.groupValues[2].trim(), it.groupValues[1])?.takeIf(String::isNotBlank)?.let { name -> return name }
        }
        val quoted = Regex("""filename\s*=\s*"((?:\\.|[^"\\])*)"""", RegexOption.IGNORE_CASE).find(header)
            ?.groupValues?.get(1)?.replace(Regex("""\\(.)"""), "$1")
        val raw = quoted ?: Regex("""filename\s*=\s*([^;]+)""", RegexOption.IGNORE_CASE).find(header)
            ?.groupValues?.get(1)?.trim()?.trim('\'')
        if (raw.isNullOrBlank()) return null
        // Some servers percent-encode the plain form too
        return if (Regex("%[0-9a-fA-F]{2}").containsMatchIn(raw)) decode(raw, "UTF-8") ?: raw else raw
    }

    private fun decode(text: String, charset: String): String? =
        runCatching { URLDecoder.decode(text.replace("+", "%2B"), charset) }.getOrNull()

    /** Signed storage links (GitHub, S3, Azure) and many download scripts put the name in the query. */
    private fun fromQuery(url: String): String? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        val query = url.substringBefore('#').substringAfter('?', "")
        val pairs = query.split('&').mapNotNull {
            val key = it.substringBefore('=').lowercase()
            val value = decode(it.substringAfter('=', ""), "UTF-8")
            if (value.isNullOrBlank()) null else key to value
        }.toMap()
        (pairs["response-content-disposition"] ?: pairs["rscd"])?.let(::fromDisposition)?.let { return it }
        return listOf("filename", "file", "fn", "name").firstNotNullOfOrNull { key ->
            pairs[key]?.substringAfterLast('/')?.takeIf { extensionOf(it).let { e -> e.isNotEmpty() && e !in scripts } }
        }
    }

    private fun fromPath(url: String, scriptsToo: Boolean): String? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        val path = url.substringAfter("://").substringBefore('#').substringBefore('?')
        if ('/' !in path) return null
        val segment = path.trimEnd('/').substringAfter('/', "").substringAfterLast('/')
        val name = decode(segment, "UTF-8") ?: segment
        if (name.isBlank()) return null
        val ext = extensionOf(name)
        return name.takeIf { scriptsToo || (ext.isNotEmpty() && ext !in scripts) }
    }
}
