package com.ios.safari.engine

import android.content.Context
import android.system.Os
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import java.util.zip.ZipFile

/**
 * The downloader's tools, fetched the first time they are wanted so the app itself stays small.
 * Python, FFmpeg and QuickJS are picked out of youtubedl-android's published packages, whose
 * contents never change and are checked against the fingerprints below. yt-dlp comes from its own
 * releases, checked against the fingerprints published with each.
 */
object EnginePack {
    /** One file inside a package: where its compressed bytes start, how long they are, and what it unpacks to. */
    internal data class Part(
        val from: String, val name: String, val offset: Long, val packed: Long, val size: Long, val sha256: String
    )

    private const val VERSION = "0.18.1"
    private val mirrors = listOf(
        "https://maven-central.storage-download.googleapis.com/maven2",
        "https://repo1.maven.org/maven2"
    )
    private const val RELEASES = "https://github.com/yt-dlp/yt-dlp/releases/latest/download"

    internal val parts = listOf(
        Part("library", "libpython.so", 3060768L, 1577L, 4384L, "58ba29cfc5a6d88281c07b2b480fb1d8cce1b78f280b002347f792cfd9cf5901"),
        Part("library", "libpython.zip.so", 3062405L, 14052725L, 14305904L, "7edecb6c9bd3a94456168d44911d8aea9f917bedef90c320a29500d92ac3eb62"),
        Part("library", "libqjs.so", 17115183L, 434446L, 916104L, "a0fe160a8cd76eec34132f945664856e96687d701e3b1ff28dff44ea1fad13bc"),
        Part("ffmpeg", "libffmpeg.so", 3193L, 140601L, 317120L, "1b8d5c371ea79e6e7a1930b31f2ad6a2731e48d75ceddc9c36dffda6e0092401"),
        Part("ffmpeg", "libffmpeg.zip.so", 143854L, 35438741L, 35624931L, "4664a895283f9f31786be39b0c484c1f96631f02c7c7f9c70a4a4a2da324a092"),
        Part("ffmpeg", "libffprobe.so", 35582652L, 79152L, 233664L, "a4d4a6d1562aa87934e99ee1a43f8090ec1040659cedb667d6edf3aa08408c5e")
    )

    /** What the first download costs, yt-dlp's 3 MB included. */
    val downloadBytes: Long = parts.sumOf { it.packed } + 3_100_000L

    fun home(context: Context) = File(context.noBackupFilesDir, "engine")

    fun installed(context: Context) = File(home(context), "ready-$VERSION").isFile && File(home(context), "yt-dlp").isFile

    /** Fetches whatever is missing. Parts already here are kept, so an interrupted install carries on. */
    @Synchronized
    fun install(context: Context, onProgress: (done: Long, total: Long) -> Unit = { _, _ -> }) {
        if (installed(context)) return
        val home = home(context).apply { mkdirs() }
        var done = 0L
        for (part in parts) {
            val file = File(home, part.name)
            if (!file.isFile || file.length() != part.size) fetch(part, file) { onProgress(done + it, downloadBytes) }
            done += part.packed
            onProgress(done, downloadBytes)
        }
        unpack(File(home, "libpython.zip.so"), File(home, "python"))
        unpack(File(home, "libffmpeg.zip.so"), File(home, "ffmpeg"))
        for (name in listOf("libpython.so", "libqjs.so", "libffmpeg.so", "libffprobe.so")) File(home, name).setExecutable(true)
        update(context)
        // Only now: had the update failed, the next try would have fetched them all over again
        for (name in listOf("libpython.zip.so", "libffmpeg.zip.so")) File(home, name).delete()
        File(home, "ready-$VERSION").createNewFile()
        onProgress(downloadBytes, downloadBytes)
    }

    /** Gets the newest yt-dlp, if it differs from the one here. */
    @Synchronized
    fun update(context: Context) {
        val home = home(context).apply { mkdirs() }
        val target = File(home, "yt-dlp")
        val wanted = open("$RELEASES/SHA2-256SUMS").use { it.bufferedReader().readText() }
            .lineSequence().map { it.split(Regex("\\s+")) }.firstOrNull { it.size == 2 && it[1] == "yt-dlp" }?.first()
            ?: error("yt-dlp's release has no fingerprint")
        if (target.isFile && sha256(target) == wanted) return
        val fresh = File(home, "yt-dlp.new")
        open("$RELEASES/yt-dlp").use { input -> fresh.outputStream().use { input.copyTo(it) } }
        check(sha256(fresh) == wanted) { "yt-dlp arrived damaged" }
        check(fresh.renameTo(target)) { "Couldn't save yt-dlp" }
    }

    private fun fetch(part: Part, target: File, onBytes: (Long) -> Unit) {
        val path = "io/github/junkfood02/youtubedl-android/${part.from}/$VERSION/${part.from}-$VERSION.aar"
        var failure: Exception? = null
        for (mirror in mirrors) {
            try {
                val temp = File(target.path + ".tmp")
                open("$mirror/$path", part.offset until part.offset + part.packed).use { raw ->
                    var read = 0L
                    val counted = object : java.io.FilterInputStream(raw) {
                        override fun read(b: ByteArray, off: Int, len: Int) =
                            super.read(b, off, len).also { if (it > 0) { read += it; onBytes(read) } }
                    }
                    InflaterInputStream(counted, Inflater(true)).use { input -> temp.outputStream().use { input.copyTo(it, 64 * 1024) } }
                }
                check(temp.length() == part.size && sha256(temp) == part.sha256) { "${part.name} arrived damaged" }
                check(temp.renameTo(target)) { "Couldn't save ${part.name}" }
                return
            } catch (e: Exception) {
                failure = e
            }
        }
        throw failure!!
    }

    private fun open(address: String, range: LongRange? = null): InputStream {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        if (range != null) connection.setRequestProperty("Range", "bytes=${range.first}-${range.last}")
        val code = connection.responseCode
        check(code == if (range != null) 206 else 200) { "Server answered $code" }
        return connection.inputStream
    }

    internal fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** The names in a zip that are links to another file, which java.util.zip does not say. */
    internal fun links(zip: File): Set<String> = RandomAccessFile(zip, "r").use { file ->
        fun le(bytes: ByteArray, at: Int, count: Int) =
            (0 until count).sumOf { (bytes[at + it].toLong() and 0xff) shl (8 * it) }
        // The end record is the last 22 bytes, or a little earlier if there is a comment
        val tail = ByteArray(minOf(file.length(), 65_557L).toInt())
        file.seek(file.length() - tail.size)
        file.readFully(tail)
        val end = (tail.size - 22 downTo 0).first { le(tail, it, 4) == 0x06054b50L }
        val directory = ByteArray(le(tail, end + 12, 4).toInt())
        file.seek(le(tail, end + 16, 4))
        file.readFully(directory)
        val names = HashSet<String>()
        var at = 0
        while (at + 46 <= directory.size) {
            val name = le(directory, at + 28, 2).toInt()
            val mode = le(directory, at + 38, 4) shr 16
            if (mode and 0xF000 == 0xA000L) names.add(String(directory, at + 46, name, Charsets.UTF_8))
            at += 46 + name + le(directory, at + 30, 2).toInt() + le(directory, at + 32, 2).toInt()
        }
        names
    }

    private fun unpack(zip: File, into: File) {
        into.deleteRecursively()
        val links = links(zip)
        val root = into.canonicalPath + File.separator
        ZipFile(zip).use { archive ->
            for (entry in archive.entries()) {
                val target = File(into, entry.name)
                check(target.canonicalPath.startsWith(root)) { "Bad path in ${zip.name}" }
                when {
                    entry.isDirectory -> target.mkdirs()
                    entry.name !in links -> {
                        target.parentFile?.mkdirs()
                        archive.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
                    }
                }
            }
            // After the files, so a link never gets written through
            for (name in links) {
                val entry = archive.getEntry(name) ?: continue
                val to = archive.getInputStream(entry).use { it.bufferedReader().readText() }
                val link = File(into, name)
                link.parentFile?.mkdirs()
                Os.symlink(to, link.path)
            }
        }
    }
}
