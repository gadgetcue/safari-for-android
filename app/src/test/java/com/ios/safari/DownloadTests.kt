package com.ios.safari

import com.ios.safari.data.DownloadItem
import com.ios.safari.data.TransferState
import com.ios.safari.engine.DownloadHub
import com.ios.safari.engine.DownloadNames
import com.ios.safari.engine.DownloadProgress
import com.ios.safari.engine.RangeDownload
import com.ios.safari.engine.SpeedMeter
import com.ios.safari.util.BrowserUtils
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

class DownloadTests {

    private val content = Random(7).nextBytes(3_000_000)
    private val ranged = AtomicInteger()
    private val busy = AtomicInteger()
    @Volatile private var ranges = true
    @Volatile private var delayMs = 0L
    @Volatile private var tag = "\"one\""
    @Volatile private var limit = Int.MAX_VALUE
    private val pool = Executors.newCachedThreadPool()
    private lateinit var server: ServerSocket
    private val part = File.createTempFile("download", ".part")

    private val address get() = "http://127.0.0.1:${server.localPort}/file"

    @Before
    fun start() {
        part.delete()
        server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        pool.execute {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                pool.execute { runCatching { socket.use(::serve) } }
            }
        }
    }

    private fun serve(socket: Socket) {
        val input = socket.getInputStream().bufferedReader()
        val path = input.readLine()?.split(' ')?.getOrNull(1) ?: return
        val headers = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }
            .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val out = socket.getOutputStream()
        fun head(status: String, length: Int, extra: String = "") =
            out.write("HTTP/1.1 $status\r\nContent-Length: $length\r\nConnection: close\r\n$extra\r\n".toByteArray())
        val counted = busy.incrementAndGet()
        try {
            val asked = headers["range"]
            val partial = ranges && asked != null && (headers["if-range"] == null || headers["if-range"] == tag)
            val from = if (partial) asked!!.removePrefix("bytes=").substringBefore('-').toInt() else 0
            val to = if (partial) asked!!.substringAfter('-').toIntOrNull() ?: (content.size - 1) else content.size - 1
            when {
                path != "/file" -> head("404 Not Found", 0)
                counted > limit -> head("503 Busy", 0)
                else -> {
                    if (partial) ranged.incrementAndGet()
                    val range = if (partial) "Content-Range: bytes $from-$to/${content.size}\r\n" else ""
                    head(if (partial) "206 Partial Content" else "200 OK", to - from + 1, "ETag: $tag\r\n$range")
                    var at = from
                    while (at <= to) {
                        val size = minOf(32_768, to - at + 1)
                        out.write(content, at, size)
                        at += size
                        if (delayMs > 0) Thread.sleep(delayMs)
                    }
                }
            }
            out.flush()
        } finally {
            busy.decrementAndGet()
        }
    }

    @After
    fun stop() {
        server.close()
        pool.shutdownNow()
        part.delete()
    }

    private fun download(state: TransferState) =
        RangeDownload(address, part, state, { emptyMap() }, minSegmentBytes = 500_000, retryDelaysMs = longArrayOf(50, 100, 200, 400, 800))

    @Test
    fun rangesAreFetchedInParallelAndLandInPlace() {
        val state = TransferState()
        assertEquals(RangeDownload.Result.Completed, download(state).run())
        assertEquals(4, state.segments.size)
        assertEquals(4, ranged.get())
        assertArrayEquals(content, part.readBytes())
    }

    @Test
    fun serverWithoutRangesGetsOneStream() {
        ranges = false
        val state = TransferState()
        assertEquals(RangeDownload.Result.Completed, download(state).run())
        assertEquals(1, state.segments.size)
        assertEquals(false, state.ranged)
        assertArrayEquals(content, part.readBytes())
    }

    private fun stopHalfway(state: TransferState) {
        delayMs = 20
        val first = download(state)
        val stopper = Thread {
            while (first.downloaded < 600_000) Thread.sleep(5)
            first.stop()
        }.apply { start() }
        assertEquals(RangeDownload.Result.Stopped, first.run())
        stopper.join()
        delayMs = 0
        assertTrue(first.downloaded in 600_000 until content.size.toLong())
    }

    @Test
    fun pausedDownloadCarriesOnWhereItStopped() {
        val state = TransferState()
        stopHalfway(state)
        val saved = state.segments.sumOf { it.done }
        val second = download(state)
        assertTrue(second.downloaded == saved && saved > 0)
        assertEquals(RangeDownload.Result.Completed, second.run())
        assertArrayEquals(content, part.readBytes())
    }

    @Test
    fun changedFileStartsAgain() {
        val state = TransferState()
        stopHalfway(state)
        tag = "\"two\""
        assertEquals(RangeDownload.Result.Completed, download(state).run())
        assertArrayEquals(content, part.readBytes())
    }

    @Test
    fun serverAllowingFewerConnectionsStillDelivers() {
        limit = 2
        delayMs = 2
        assertEquals(RangeDownload.Result.Completed, download(TransferState()).run())
        assertArrayEquals(content, part.readBytes())
    }

    @Test
    fun missingFileFails() {
        val run = RangeDownload(address.replace("/file", "/none"), part, TransferState(), { emptyMap() })
        assertEquals(RangeDownload.Result.Failed("Server error 404", false), run.run())
    }

    @Test
    fun namesComeFromHeaderThenAddressThenType() {
        val url = "https://example.com/get"
        assertEquals("app v2.apk", DownloadNames.resolve(url, "attachment; filename=\"app v2.apk\"", "application/octet-stream"))
        assertEquals("résumé.pdf", DownloadNames.resolve(url, "attachment; filename=\"r.pdf\"; filename*=UTF-8''r%C3%A9sum%C3%A9.pdf", ""))
        assertEquals("My File.zip", DownloadNames.resolve("https://e.com/a/My%20File.zip?x=1", "", "application/octet-stream"))
        assertEquals("tool.exe", DownloadNames.resolve("https://cdn.e.com/9f8a?response-content-disposition=attachment%3B%20filename%3Dtool.exe", "", ""))
    }

    @Test
    fun missingExtensionsAreFilledFromTheType() {
        assertEquals("get.apk", DownloadNames.resolve("https://e.com/get", "", "application/vnd.android.package-archive"))
        assertEquals("export.pdf", DownloadNames.resolve("https://e.com/export.php?id=4", "", "application/pdf"))
        assertEquals("data.bin", DownloadNames.resolve("https://e.com/data.bin", "", "application/octet-stream"))
        assertEquals("download", DownloadNames.resolve("https://e.com/", "", "application/octet-stream"))
        assertEquals("evil.sh", DownloadNames.resolve("https://e.com/x", "attachment; filename=\"../../evil.sh\"", ""))
        assertEquals("application/vnd.android.package-archive", DownloadNames.mimeFor("a.apk", "application/octet-stream"))
    }

    @Test
    fun progressShowsSpeedAndTimeLeft() {
        assertEquals("1 MB of 3 MB • 512 KB/s • 4 sec left", BrowserUtils.describeProgress("downloading", 1L shl 20, 3L shl 20, 512L shl 10))
        assertEquals("Paused • 1 MB of 3 MB", BrowserUtils.describeProgress("paused", 1L shl 20, 3L shl 20, 0))
        assertEquals("2 min 5 sec", BrowserUtils.formatDuration(125))
        val meter = SpeedMeter()
        assertEquals(0L, meter.add(0, 0))
        assertEquals(1000L, meter.add(1000, 1000))
    }

    @Test
    fun progressIsLaidOverTheList() {
        val items = listOf(
            DownloadItem(id = "a", fileName = "a", url = "u", status = "downloading"),
            DownloadItem(id = "lost", fileName = "b", url = "u", status = "paused"),
            DownloadItem(id = "system", fileName = "c", url = "u", status = "downloading", systemDownloadId = 3)
        )
        val merged = DownloadHub.merge(items, listOf(DownloadProgress("a", "a.zip", "application/zip", "paused", 5, 10, 0, true, "", "")))
        assertEquals(listOf("paused", "failed", "downloading"), merged.map { it.status })
        assertEquals("a.zip", merged[0].fileName)
        assertEquals(true, merged[0].resumable)
    }
    @Test
    fun aSecondNetworkTakesItsShareAndIsCountedApart() {
        val state = TransferState()
        delayMs = 5
        val run = RangeDownload(
            address, part, state, { emptyMap() }, connections = 6, minSegmentBytes = 100_000, pieces = 24,
            link = { worker, _ -> RangeDownload.Link(worker % 2 == 1) { it.openConnection() } }
        )
        assertEquals(RangeDownload.Result.Completed, run.run())
        assertEquals(24, state.segments.size)
        assertTrue(run.mobileBytes.get() in 1 until content.size.toLong())
        assertArrayEquals(content, part.readBytes())
    }

    @Test
    fun aSecondNetworkThatFailsIsDoneWithout() {
        val state = TransferState()
        val run = RangeDownload(
            address, part, state, { emptyMap() }, minSegmentBytes = 500_000, retryDelaysMs = longArrayOf(10, 20),
            link = { worker, failures ->
                if (worker % 2 == 1 && failures == 0) RangeDownload.Link(true) { throw java.io.IOException("no route") }
                else RangeDownload.Link.DEFAULT
            }
        )
        assertEquals(RangeDownload.Result.Completed, run.run())
        assertEquals(0L, run.mobileBytes.get())
        assertArrayEquals(content, part.readBytes())
    }

}
