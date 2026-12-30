package com.ios.safari.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/** One thing a video can be saved as. [bytes] is an estimate, 0 when the site doesn't say. */
data class MediaChoice(val key: String, val label: String, val bytes: Long)

/** What a web page offers to download. */
data class MediaInfo(
    val title: String,
    val seconds: Int,
    val thumbnail: String,
    val video: List<MediaChoice>,
    val audio: List<MediaChoice>,
    /** Everything on the page is copy protected, which Safari leaves alone. */
    val protected: Boolean
)

/** Reads yt-dlp's description of a page and turns a choice back into its options. */
object MediaFormats {
    private val heights = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)
    private val mp3Rates = listOf(320, 192, 128)

    private fun JsonObject.text(name: String) = (this[name] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.number(name: String) = (this[name] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.drm(name: String) = (this[name] as? JsonPrimitive)?.booleanOrNull == true

    private fun codecRank(codec: String) = when {
        codec.startsWith("av01") -> 4
        codec.startsWith("vp9") || codec.startsWith("vp09") -> 3
        codec.startsWith("hev") || codec.startsWith("hvc") -> 2
        codec.startsWith("avc") || codec.startsWith("h264") -> 1
        else -> 0
    }

    fun parse(json: String): MediaInfo {
        val root = Json.parseToJsonElement(json).jsonObject
        val seconds = root.number("duration") ?: 0.0
        val all = (root["formats"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: listOf(root)
        val formats = all.filterNot { it.drm("has_drm") || it.text("ext") == "mhtml" }
        val protected = formats.isEmpty() && (all.any { it.drm("has_drm") } || root.drm("_has_drm"))

        fun size(f: JsonObject): Long = (f.number("filesize") ?: f.number("filesize_approx")
            ?: f.number("tbr")?.let { it * 1000 / 8 * seconds })?.toLong() ?: 0L

        val soundOnly = formats.filter { it.text("vcodec") == "none" && it.text("acodec") != "none" }
        val m4a = soundOnly.filter { it.text("ext") == "m4a" }.maxByOrNull { it.number("tbr") ?: 0.0 }
        val sound = m4a ?: soundOnly.maxByOrNull { it.number("tbr") ?: 0.0 }

        val pictures = formats.filter { it.text("vcodec") != "none" }
        // The order yt-dlp picks in, so the size shown belongs to the file that arrives. A streamed
        // copy only states its peak rate, which is far above what it weighs
        val asDownloaded = compareBy<JsonObject>(
            { it.text("ext") == "mp4" },
            { it.number("height") ?: 0.0 },
            { codecRank(it.text("vcodec")) },
            { it.number("filesize") != null || it.number("filesize_approx") != null },
            { it.number("tbr") ?: 0.0 }
        )
        val video = heights.mapNotNull { height ->
            // A wide film is a little shorter than the standard it is sold as
            val best = pictures.filter { f ->
                val h = f.number("height")?.toInt() ?: return@filter false
                heights.firstOrNull { h >= it * 0.8 } == height
            }.maxWithOrNull(asDownloaded) ?: return@mapNotNull null
            val separate = best.text("acodec") == "none"
            val bytes = size(best).let { if (it > 0 && separate) it + (sound?.let(::size) ?: 0L) else it }
            MediaChoice("video:$height", "${height}p", bytes)
        }.ifEmpty {
            // Many sites give one file and don't say how big its picture is
            if (pictures.isEmpty() || protected) emptyList()
            else listOf(MediaChoice("video:best", "Best quality", size(pictures.last())))
        }

        val hasSound = !protected && formats.any { it.text("acodec") != "none" }
        val audio = if (!hasSound) emptyList() else
            mp3Rates.map { MediaChoice("mp3:$it", "$it kbps", (it * 1000 / 8 * seconds).toLong()) } +
                listOfNotNull(m4a?.let { MediaChoice("m4a", "Original (M4A)", size(it)) })

        return MediaInfo(root.text("title"), seconds.toInt(), root.text("thumbnail"), video, audio, protected)
    }

    fun extensionFor(choice: String) = when {
        choice.startsWith("mp3") -> "mp3"
        choice == "m4a" -> "m4a"
        else -> "mp4"
    }

    /** yt-dlp's options for a choice, as name and value pairs. */
    fun options(choice: String): List<Pair<String, String?>> = when {
        choice.startsWith("mp3:") -> listOf(
            "-f" to "ba/b", "-x" to null, "--audio-format" to "mp3", "--audio-quality" to "${choice.substringAfter(':')}K"
        )
        choice == "m4a" -> listOf("-f" to "ba[ext=m4a]/ba", "-x" to null, "--audio-format" to "m4a")
        else -> {
            val height = choice.substringAfter(':').toIntOrNull()
            // The same band as in parse, so the file is the size that was shown
            val limit = height?.let { "[height<=${(heights.getOrNull(heights.indexOf(it) - 1)?.let { above -> (above * 0.8).toInt() - 1 } ?: 4320)}]" }.orEmpty()
            listOf(
                "-f" to "bv*$limit[ext=mp4]+ba[ext=m4a]/bv*$limit+ba/b$limit/b",
                "--merge-output-format" to "mp4"
            )
        }
    }

    /** A title as a file name. */
    fun fileName(title: String, choice: String): String {
        val clean = title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), " ").replace(Regex("\\s+"), " ").trim(' ', '.')
        return clean.take(120).trim().ifEmpty { "Video" } + "." + extensionFor(choice)
    }
}
