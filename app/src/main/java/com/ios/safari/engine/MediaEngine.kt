package com.ios.safari.engine

import android.content.Context
import android.os.Build
import com.ios.safari.data.DownloadRecord
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** yt-dlp and FFmpeg, unpacked the first time they are asked for. Every call here blocks. */
object MediaEngine {
    private var ready = false
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /** Only the 64-bit ARM build carries the engine. */
    val supported: Boolean get() = Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"

    @Synchronized
    private fun prepare(context: Context) {
        if (!ready) {
            check(supported) { "Downloading from web pages needs a 64-bit phone" }
            YoutubeDL.getInstance().init(context)
            FFmpeg.getInstance().init(context)
            ready = true
        }
        // Sites change often, and an old yt-dlp stops working on them
        val prefs = context.getSharedPreferences("media_engine", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("checked", 0L) > DAY_MS) {
            runCatching {
                YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
                prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
            }
        }
    }

    internal fun request(context: Context, url: String): YoutubeDLRequest {
        prepare(context)
        // "--" is not needed: only web addresses get this far, so none can be read as an option
        require(url.startsWith("http://", true) || url.startsWith("https://", true)) { "Not a web link" }
        return YoutubeDLRequest(url)
            .addOption("--no-playlist")
            // YouTube hides its links behind a script that needs a JavaScript engine
            .addOption("--js-runtimes", "quickjs:" + File(context.applicationInfo.nativeLibraryDir, "libqjs.so").path)
    }

    /** What the page at [url] offers. */
    fun inspect(context: Context, url: String): MediaInfo {
        val request = request(context, url).addOption("--dump-single-json")
        return MediaFormats.parse(YoutubeDL.getInstance().execute(request).out)
    }
}

/**
 * A download yt-dlp makes from a web page: it fetches into its own folder, joins or converts with
 * FFmpeg, and leaves the result at [part]. Stopping keeps the pieces, so it carries on from them.
 */
class MediaDownload(
    private val context: Context,
    private val record: DownloadRecord,
    private val part: File,
    private val onNamed: (String) -> Unit
) : Transfer {
    @Volatile private var stopped = false
    @Volatile private var finished = 0L
    private val folder = folder(context, record.id)

    override val mobileBytes = AtomicLong()

    // Never shows as complete while FFmpeg is still at work
    override val downloaded: Long get() {
        if (finished > 0L) return finished
        val bytes = folder.listFiles()?.sumOf { it.length() } ?: 0L
        val total = record.state.total
        return if (total > 0L) bytes.coerceAtMost(total - total / 100) else bytes
    }

    override fun stop() {
        stopped = true
        YoutubeDL.getInstance().destroyProcessById(record.id)
    }

    override fun run(): RangeDownload.Result {
        // Lets the hub pause and resume it
        record.state.ranged = true
        return try {
            folder.mkdirs()
            val request = MediaEngine.request(context, record.url)
                .addOption("--continue")
                .addOption("-o", File(folder, "media.%(ext)s").path)
            MediaFormats.options(record.media).forEach { (name, value) ->
                if (value == null) request.addOption(name) else request.addOption(name, value)
            }
            if (stopped) return RangeDownload.Result.Stopped
            YoutubeDL.getInstance().execute(request, record.id) { _, _, _ ->
                // A stop that arrived before the process existed
                if (stopped) YoutubeDL.getInstance().destroyProcessById(record.id)
            }
            val made = File(folder, "media." + MediaFormats.extensionFor(record.media))
                .takeIf { it.isFile } ?: folder.listFiles()?.maxByOrNull { it.length() }
            if (stopped) return RangeDownload.Result.Stopped
            if (made == null) return RangeDownload.Result.Failed("Nothing was downloaded", false)
            if (made.extension != record.fileName.substringAfterLast('.')) {
                onNamed(record.fileName.substringBeforeLast('.') + "." + made.extension)
            }
            val size = made.length()
            part.parentFile?.mkdirs()
            if (!made.renameTo(part)) made.copyTo(part, overwrite = true)
            finished = size
            folder.deleteRecursively()
            RangeDownload.Result.Completed
        } catch (e: Exception) {
            if (stopped) RangeDownload.Result.Stopped
            else RangeDownload.Result.Failed(explain(e.message.orEmpty()), true)
        }
    }

    private fun explain(message: String): String {
        val line = message.lineSequence().lastOrNull { it.startsWith("ERROR:") }?.removePrefix("ERROR:")?.trim()
        return line?.substringAfter(": ")?.take(120) ?: "Download failed"
    }

    companion object {
        fun folder(context: Context, id: String) =
            File(File(context.getExternalFilesDir(null) ?: context.filesDir, "partial"), "$id.media")
    }
}
