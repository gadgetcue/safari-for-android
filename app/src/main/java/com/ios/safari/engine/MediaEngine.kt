package com.ios.safari.engine

import android.content.Context
import android.os.Build
import android.system.Os
import android.system.OsConstants
import android.util.Log
import android.webkit.CookieManager
import com.ios.safari.data.DownloadRecord
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** Runs yt-dlp, with FFmpeg and QuickJS beside it. Every call here blocks. */
object MediaEngine {
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /** The tools are only published for 64-bit ARM here. */
    val supported: Boolean get() = Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"

    /** Sites change often, and an old yt-dlp stops working on them, so it is looked for daily. */
    private fun keepCurrent(context: Context) {
        val prefs = context.getSharedPreferences("media_engine", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("checked", 0L) <= DAY_MS) return
        runCatching {
            EnginePack.update(context)
            prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
        }
    }

    private fun worthLogging(line: String) = line.startsWith("ERROR") || line.startsWith("WARNING") ||
        line.startsWith("[debug]") && listOf("yt-dlp version", "Python ", "JS runtimes", "playability status", "Request Handlers").any { it in line }

    /** One run of yt-dlp. [kill] stops it and whatever it started. */
    class Run(private val process: Process, private val cookies: File?, private val log: Boolean) {
        @Volatile private var group = 0

        fun kill() {
            if (group > 0) runCatching { Os.kill(-group, OsConstants.SIGKILL) }
            process.destroy()
        }

        /** What it printed, once it has finished; an error says why it failed. */
        fun await(): String {
            val errors = StringBuilder()
            val reader = Thread {
                runCatching {
                    process.errorStream.bufferedReader().forEachLine { line ->
                        if (line.startsWith("SAFARI_PID ")) group = line.substringAfter(' ').toIntOrNull() ?: 0
                        else {
                            // Why a page failed can only be seen here
                            if (log && worthLogging(line)) Log.w("SafariDownload", line.take(600))
                            if (!line.startsWith("[debug]") && (line.startsWith("ERROR:") || errors.length < 8_000)) errors.appendLine(line)
                        }
                    }
                }
            }.apply { start() }
            val out = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("")
            val code = process.waitFor()
            reader.join()
            cookies?.delete()
            check(code == 0) { errors.toString() }
            return out
        }
    }

    /** [ordinary] is a tab that is neither private nor in another profile: only then are its visitor cookies lent. */
    private fun start(context: Context, url: String, options: List<String>, ordinary: Boolean, lend: Boolean): Run {
        check(supported) { "Downloading from web pages needs a 64-bit phone" }
        require(url.startsWith("http://", true) || url.startsWith("https://", true)) { "Not a web link" }
        EnginePack.install(context)
        keepCurrent(context)

        val home = EnginePack.home(context)
        val script = File(home, "run.py")
        // Swapped in whole: another run may be reading it at this moment
        val fresh = File.createTempFile("run", ".py", home)
        context.assets.open("engine/run.py").use { input -> fresh.outputStream().use { input.copyTo(it) } }
        check(fresh.renameTo(script)) { "Couldn't start the download tools" }
        val linker = "/system/bin/linker64".takeIf { Build.VERSION.SDK_INT >= 29 }
        // YouTube is warier of a visitor it has never seen than of the browser it was just open in
        val cookies = if (ordinary && lend) {
            MediaPages.visitorCookieFile(runCatching { CookieManager.getInstance().getCookie("https://www.youtube.com") }.getOrNull())
                ?.let { text -> File.createTempFile("visitor", ".txt", context.cacheDir).apply { writeText(text) } }
        } else null
        val command = listOfNotNull(
            linker, File(home, "libpython.so").path, script.path,
            "--no-playlist", "--no-cache-dir",
            // YouTube hides its links behind a script that needs a JavaScript engine
            "--js-runtimes", "quickjs:" + File(home, "libqjs.so").path,
            "--ffmpeg-location", File(home, "libffmpeg.so").path
        ) + (if (ordinary) listOf("--verbose") else emptyList()) + (cookies?.let { listOf("--cookies", it.path) } ?: emptyList()) + options + listOf("--", url)

        val builder = ProcessBuilder(command)
        val python = File(home, "python/usr")
        builder.environment().apply {
            put("LD_LIBRARY_PATH", "${python.path}/lib:${File(home, "ffmpeg/usr/lib").path}")
            put("SSL_CERT_FILE", "${python.path}/etc/tls/cert.pem")
            put("PYTHONHOME", python.path)
            put("HOME", home.path)
            put("TMPDIR", context.cacheDir.path)
            put("SAFARI_ENGINE", home.path)
            if (linker != null) put("SAFARI_LINKER", linker)
        }
        return Run(builder.start(), cookies, ordinary)
    }

    /**
     * Runs yt-dlp on [url] and returns what it printed. YouTube's bot check does not treat every
     * way of asking alike, so when it refuses one the next is tried. [onRun] gets each run, so
     * that it can be stopped.
     */
    internal fun fetch(context: Context, url: String, options: List<String>, ordinary: Boolean, onRun: (Run) -> Unit): String {
        val ways = if (MediaPages.isYouTube(url)) MediaPages.youTubeWays else listOf(emptyList())
        var last = 0
        while (true) {
            val way = ways[last]
            // The visitor cookies go only with yt-dlp's own choice of client, which can use them
            val run = start(context, url, way + options, ordinary, lend = way.isEmpty() && MediaPages.isYouTube(url))
            onRun(run)
            try {
                return run.await()
            } catch (e: IllegalStateException) {
                if (last == ways.lastIndex || "not a bot" !in MediaPages.errorLine(e.message.orEmpty())) throw e
                last++
            }
        }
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
    @Volatile private var running: MediaEngine.Run? = null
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
        running?.kill()
    }

    override fun run(): RangeDownload.Result {
        // Lets the hub pause and resume it
        record.state.ranged = true
        return try {
            folder.mkdirs()
            val options = mutableListOf("--continue", "-o", File(folder, "media.%(ext)s").path)
            MediaFormats.options(record.media).forEach { (name, value) ->
                options.add(name)
                if (value != null) options.add(value)
            }
            if (stopped) return RangeDownload.Result.Stopped
            MediaEngine.fetch(context, record.url, options, ordinary = !record.isPrivate && record.profile.isEmpty()) {
                running = it
                // A stop that arrived while it was starting
                if (stopped) it.kill()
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

    private fun explain(message: String): String =
        MediaPages.errorLine(message).substringAfter(": ").take(120).ifEmpty { "Download failed" }

    companion object {
        fun folder(context: Context, id: String) =
            File(File(context.getExternalFilesDir(null) ?: context.filesDir, "partial"), "$id.media")
    }
}
