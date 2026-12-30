package com.ios.safari.engine

import android.content.Context
import android.os.Build
import android.system.Os
import android.system.OsConstants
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

    /** One run of yt-dlp. [kill] stops it and whatever it started. */
    class Run(private val process: Process) {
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
                        else if (errors.length < 8_000) errors.appendLine(line)
                    }
                }
            }.apply { start() }
            val out = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("")
            val code = process.waitFor()
            reader.join()
            check(code == 0) { errors.toString() }
            return out
        }
    }

    internal fun start(context: Context, url: String, options: List<String>): Run {
        check(supported) { "Downloading from web pages needs a 64-bit phone" }
        require(url.startsWith("http://", true) || url.startsWith("https://", true)) { "Not a web link" }
        EnginePack.install(context)
        keepCurrent(context)

        val home = EnginePack.home(context)
        val script = File(home, "run.py")
        context.assets.open("engine/run.py").use { input -> script.outputStream().use { input.copyTo(it) } }
        val linker = "/system/bin/linker64".takeIf { Build.VERSION.SDK_INT >= 29 }
        val command = listOfNotNull(
            linker, File(home, "libpython.so").path, script.path,
            "--no-playlist", "--no-cache-dir",
            // YouTube hides its links behind a script that needs a JavaScript engine
            "--js-runtimes", "quickjs:" + File(home, "libqjs.so").path,
            "--ffmpeg-location", File(home, "libffmpeg.so").path
        ) + options + listOf("--", url)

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
        return Run(builder.start())
    }

    /** What the page at [url] offers. */
    fun inspect(context: Context, url: String): MediaInfo =
        MediaFormats.parse(start(context, url, listOf("--dump-single-json")).await())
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
            val started = MediaEngine.start(context, record.url, options)
            running = started
            // A stop that arrived while it was starting
            if (stopped) started.kill()
            started.await()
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
