package com.ios.safari.engine

import java.net.HttpURLConnection
import java.net.URL

/** Telling which pages and links have something to download. */
object MediaPages {
    /** A video at least a quarter of the screen's width, so adverts and little previews don't count. */
    const val HAS_VIDEO_JS = """(function(){
        return Array.prototype.some.call(document.querySelectorAll('video'), function(v){
            var r = v.getBoundingClientRect();
            return r.width >= window.innerWidth / 4 && r.height >= 90 && !v.mediaKeys;
        });
    })()"""

    /**
     * YouTube plays little previews all over its lists, so there only a video's own page counts.
     * Null when the address alone does not settle it and the page has to be asked.
     */
    fun videoByAddress(url: String): Boolean? {
        val address = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        val host = address.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return false
        return when (host) {
            "youtu.be" -> address.path.length > 1
            "youtube.com", "music.youtube.com" -> address.path.let {
                (it == "/watch" && address.query.orEmpty().contains("v=")) || it.startsWith("/shorts/") || it.startsWith("/live/")
            }
            else -> null
        }
    }

    /** What YouTube hands any visitor, signed in or not. Nothing that names an account is in this list. */
    private val visitorCookies = setOf(
        "VISITOR_INFO1_LIVE", "VISITOR_PRIVACY_METADATA", "YSC", "PREF", "SOCS", "CONSENT", "GPS", "__Secure-ROLLOUT_TOKEN"
    )

    /** The extra options to try on YouTube, in order: the headset's app, the same over IPv4, then yt-dlp's choice. */
    val youTubeWays: List<List<String>> = listOf(
        listOf("--extractor-args", "youtube:player_client=visionos"),
        listOf("--extractor-args", "youtube:player_client=visionos", "--force-ipv4"),
        emptyList()
    )

    fun isYouTube(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
        return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
    }

    /** The visitor cookies in a Cookie header, as the file yt-dlp reads; null when there are none. */
    fun visitorCookieFile(header: String?): String? {
        val kept = header.orEmpty().split(';').map { it.trim() }
            .filter { it.substringBefore('=') in visitorCookies && '=' in it }
        if (kept.isEmpty()) return null
        return kept.joinToString("\n", prefix = "# Netscape HTTP Cookie File\n", postfix = "\n") {
            ".youtube.com\tTRUE\t/\tTRUE\t2147483647\t${it.substringBefore('=')}\t${it.substringAfter('=')}"
        }
    }

    /** The line yt-dlp gave as the reason; its warnings are left out. */
    fun errorLine(output: String): String =
        output.lineSequence().lastOrNull { it.startsWith("ERROR:") }?.removePrefix("ERROR:")?.trim().orEmpty()

    private val link = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    /** The first web address in what was copied, which is often a sentence with a link in it. */
    fun firstLink(text: String): String? = link.find(text)?.value?.trimEnd('.', ',', ')', ']', '!', '?', ';', ':', '\'')

    /** What the server says is at [url], or null when it won't say. Blocks. */
    fun contentType(url: String): String? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.requestMethod = "HEAD"
        try {
            if (connection.responseCode in 200..299) connection.contentType?.substringBefore(';')?.trim()?.lowercase() else null
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
