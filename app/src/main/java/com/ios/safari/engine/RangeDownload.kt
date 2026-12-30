package com.ios.safari.engine

import com.ios.safari.data.DownloadSegment
import com.ios.safari.data.TransferState
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fetches one address into [part], over several connections when the server takes byte ranges and over
 * one when it does not. [state] is updated as bytes land, so a later run carries on where this one
 * stopped. Ranges are written straight to their place in the file, so there is nothing to join at the end.
 * Plain Java networking, so it can be tested without a device. A [RangeDownload] is run once.
 */
/** One running download, as [DownloadHub] drives it. */
interface Transfer {
    val downloaded: Long
    /** The bytes of [downloaded] that came over mobile data. */
    val mobileBytes: java.util.concurrent.atomic.AtomicLong
    fun stop()
    /** Blocks until the download ends one way or another. */
    fun run(): RangeDownload.Result
}

class RangeDownload(
    private val url: String,
    private val part: File,
    private val state: TransferState,
    private val headersFor: (String) -> Map<String, String>,
    private val onResponse: (finalUrl: String, contentType: String, disposition: String) -> Unit = { _, _, _ -> },
    private val connections: Int = 4,
    private val minSegmentBytes: Long = 1L shl 20,
    private val retryDelaysMs: LongArray = longArrayOf(1_000, 2_000, 4_000, 8_000, 15_000, 30_000, 30_000, 30_000),
    /** How many ranges a new file is cut into. More than [connections] lets a faster network take more of them. */
    private val pieces: Int = connections,
    /** The network a connection goes over. [failures] is how many times running its worker has failed. */
    private val link: (worker: Int, failures: Int) -> Link = { _, _ -> Link.DEFAULT }
) : Transfer {
    class Link(val mobile: Boolean, val open: (URL) -> java.net.URLConnection) {
        companion object {
            val DEFAULT = Link(false) { it.openConnection() }
        }
    }

    /** Bytes this run has had over mobile data, for the speed shown. */
    override val mobileBytes = java.util.concurrent.atomic.AtomicLong()

    sealed class Result {
        object Completed : Result()
        object Stopped : Result()
        data class Failed(val reason: String, val resumable: Boolean) : Result()
    }

    /** The server's file is not the one the saved ranges came from, or it stopped honouring ranges. */
    private class Changed : IOException("The file changed on the server")
    private class Refused(val code: Int) : IOException("Server error $code")

    private val stopSignal = CountDownLatch(1)
    private val open = ConcurrentHashMap.newKeySet<HttpURLConnection>()
    @Volatile private var aborted = false
    private val stopped get() = stopSignal.count == 0L

    /** Bytes saved so far, safe to read from any thread. */
    override val downloaded: Long get() = state.segments.sumOf { it.done }

    override fun stop() {
        stopSignal.countDown()
        // Unblocks reads that are waiting on the network
        Thread { open.forEach { runCatching { it.disconnect() } } }.start()
    }

    override fun run(): Result {
        var singleOnly = false
        repeat(3) {
            try {
                return attempt(singleOnly)
            } catch (_: Changed) {
                reset()
                singleOnly = true
            } catch (e: Refused) {
                return Result.Failed("Server error ${e.code}", state.ranged)
            } catch (e: IOException) {
                return if (stopped) Result.Stopped else Result.Failed(describe(e), state.ranged)
            } catch (e: Exception) {
                return Result.Failed(e.message ?: "Download failed", state.ranged)
            }
        }
        return Result.Failed("The file keeps changing on the server", false)
    }

    private fun describe(e: IOException): String =
        if (e.message?.contains("space", ignoreCase = true) == true) "Not enough storage" else "Connection lost"

    private fun reset() {
        state.total = -1L
        state.ranged = false
        state.validator = ""
        state.segments = emptyList()
        part.delete()
    }

    private fun attempt(singleOnly: Boolean): Result {
        aborted = false
        // Without ranges there is no way to ask for the rest, and a short part file means lost progress
        val needed = state.segments.filter { it.done > 0 }.maxOfOrNull { it.start + it.done } ?: 0L
        if (state.segments.isNotEmpty() && (!state.ranged || part.length() < needed)) reset()

        var first: HttpURLConnection? = null
        if (state.segments.isEmpty()) {
            first = probe(singleOnly) ?: return Result.Stopped
        }
        part.parentFile?.mkdirs()
        if (state.total > 0) {
            val missing = state.total - part.length()
            if (missing > 0 && (part.parentFile?.usableSpace ?: Long.MAX_VALUE).let { it in 1 until missing }) {
                first?.disconnect()
                return Result.Failed("Not enough storage", state.ranged)
            }
        }
        RandomAccessFile(part, "rw").use { if (state.total > 0) it.setLength(state.total) }

        val pending = ConcurrentLinkedQueue(state.segments.indices.filter { !state.segments[it].finished })
        if (pending.isEmpty()) {
            first?.disconnect()
            return Result.Completed
        }
        val workers = minOf(pending.size, connections)
        val alive = AtomicInteger(workers)
        val errors = ConcurrentLinkedQueue<Throwable>()
        val threads = (0 until workers).map { index ->
            // The connection that found out about the file goes on to fetch its first range
            val ready = if (index == 0) first else null
            val readyFor = if (ready != null) pending.poll() else null
            Thread({
                try {
                    work(index, pending, alive, readyFor, ready)
                } catch (e: Throwable) {
                    errors.add(e)
                    aborted = true
                    open.forEach { runCatching { it.disconnect() } }
                }
            }, "download-$index").apply { start() }
        }
        threads.forEach { it.join() }

        if (stopped) return Result.Stopped
        errors.firstOrNull { it is Changed }?.let { throw it }
        errors.firstOrNull()?.let { throw it }
        return if (state.segments.all { it.finished || it.end < 0 }) Result.Completed
        else Result.Failed("Connection lost", state.ranged)
    }

    /** Asks for the whole file as a range. A 206 answer means it can be split; a 200 is used as it is. */
    private fun probe(singleOnly: Boolean): HttpURLConnection? {
        var failures = 0
        while (!stopped) {
            try {
                var connection = connect(url, if (singleOnly) null else "bytes=0-", null)
                if (connection.responseCode == 416) {
                    close(connection)
                    connection = connect(url, null, null)
                }
                val code = connection.responseCode
                if (code != 200 && code != 206) {
                    close(connection)
                    throw Refused(code)
                }
                val total = if (code == 206) totalFrom(connection) else connection.contentLengthLong
                if (code == 206 && (total <= 0 || startFrom(connection) != 0L)) {
                    close(connection)
                    throw Changed()
                }
                state.total = total
                state.ranged = code == 206
                state.validator = connection.getHeaderField("ETag")?.takeUnless { it.startsWith("W/") }
                    ?: connection.getHeaderField("Last-Modified").orEmpty()
                state.segments = if (state.ranged) split(total) else listOf(DownloadSegment(0, if (total > 0) total - 1 else -1))
                onResponse(
                    connection.url.toString(),
                    connection.contentType.orEmpty(),
                    connection.getHeaderField("Content-Disposition").orEmpty()
                )
                return connection
            } catch (e: Changed) {
                throw e
            } catch (e: Refused) {
                if (e.code < 500 && e.code != 429 || failures >= retryDelaysMs.size) throw e
                pause(failures++)
            } catch (e: IOException) {
                if (stopped || failures >= retryDelaysMs.size) throw e
                pause(failures++)
            }
        }
        return null
    }

    private fun split(total: Long): List<DownloadSegment> {
        val count = (total / minSegmentBytes).coerceIn(1L, pieces.toLong())
        val size = total / count
        return (0 until count).map { i ->
            DownloadSegment(i * size, if (i == count - 1) total - 1 else (i + 1) * size - 1)
        }
    }

    private fun work(
        worker: Int,
        pending: ConcurrentLinkedQueue<Int>,
        alive: AtomicInteger,
        readyFor: Int?,
        ready: HttpURLConnection?
    ) {
        var index = readyFor ?: pending.poll()
        var connection = ready
        var failures = 0
        while (index != null && !stopped && !aborted) {
            val segment = state.segments[index]
            val before = segment.done
            val over = link(worker, failures)
            try {
                fetch(segment, connection, over)
                connection = null
                failures = 0
                index = pending.poll()
            } catch (e: Changed) {
                // A carrier can answer differently from the Wi-Fi: ask again the usual way before believing it
                if (!over.mobile || connection != null) throw e
                failures++
            } catch (e: IOException) {
                connection = null
                if (stopped || aborted) break
                // Without ranges a broken stream cannot be continued
                if (!state.ranged) throw e
                // Some servers allow fewer connections than asked for: hand this range back and leave
                if (e is Refused && e.code in setOf(403, 429, 503) && retire(alive)) {
                    pending.add(index)
                    return
                }
                if (segment.done > before) failures = 0
                if (failures >= retryDelaysMs.size) throw e
                pause(failures++)
            }
        }
        alive.decrementAndGet()
    }

    /** Lets a worker leave only while another one is still there to pick up its range. */
    private fun retire(alive: AtomicInteger): Boolean {
        while (true) {
            val now = alive.get()
            if (now <= 1) return false
            if (alive.compareAndSet(now, now - 1)) return true
        }
    }

    private fun pause(failures: Int) {
        stopSignal.await(retryDelaysMs[failures], TimeUnit.MILLISECONDS)
    }

    private fun fetch(segment: DownloadSegment, ready: HttpURLConnection?, over: Link) {
        val from = segment.start + segment.done
        val connection = ready ?: connect(url, "bytes=$from-${segment.end}", state.validator.ifEmpty { null }, over)
        // The connection that found out about the file was made the usual way
        val mobile = ready == null && over.mobile
        try {
            if (ready == null) {
                val code = connection.responseCode
                if (code == 200) throw Changed()
                if (code != 206) throw Refused(code)
                if (startFrom(connection) != from || totalFrom(connection) != state.total) throw Changed()
            }
            var left = if (segment.end < 0) Long.MAX_VALUE else segment.length - segment.done
            connection.inputStream.use { input ->
                RandomAccessFile(part, "rw").use { out ->
                    out.seek(from)
                    val buffer = ByteArray(64 * 1024)
                    while (left > 0 && !stopped && !aborted) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        segment.done += read
                        if (mobile) mobileBytes.addAndGet(read.toLong())
                        left -= read
                    }
                }
            }
            if (!stopped && !aborted && segment.end >= 0 && !segment.finished) throw IOException("Connection closed early")
        } finally {
            close(connection)
        }
    }

    private fun close(connection: HttpURLConnection) {
        open.remove(connection)
        connection.disconnect()
    }

    /** Follows redirects by hand so each host gets only its own cookies. */
    private fun connect(address: String, range: String?, ifRange: String?, over: Link = Link.DEFAULT): HttpURLConnection {
        var target = URL(address)
        repeat(10) {
            val connection = over.open(target) as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            headersFor(target.toString()).forEach { (name, value) -> connection.setRequestProperty(name, value) }
            // Compressed answers would not line up with byte ranges
            connection.setRequestProperty("Accept-Encoding", "identity")
            range?.let { connection.setRequestProperty("Range", it) }
            ifRange?.let { connection.setRequestProperty("If-Range", it) }
            open.add(connection)
            if (stopped) {
                close(connection)
                throw IOException("Stopped")
            }
            val code = connection.responseCode
            if (code !in setOf(301, 302, 303, 307, 308)) return connection
            val next = connection.getHeaderField("Location")
            close(connection)
            target = URL(target, next ?: throw Refused(code))
        }
        throw IOException("Too many redirects")
    }

    private fun startFrom(connection: HttpURLConnection): Long =
        connection.getHeaderField("Content-Range")?.substringAfter("bytes ")?.substringBefore('-')?.trim()?.toLongOrNull() ?: -1L

    private fun totalFrom(connection: HttpURLConnection): Long =
        connection.getHeaderField("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull() ?: -1L
}
