package com.ios.safari.engine

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.CookieManager
import androidx.core.content.ContextCompat
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.DownloadRecord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** How far one download has got, as shown in the list and the notification. */
data class DownloadProgress(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val status: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val resumable: Boolean,
    val localPath: String,
    val error: String,
    /** The part of [bytesPerSecond] that comes over mobile data. */
    val mobileBytesPerSecond: Long = 0L
)

/** Speed over the last few seconds, so the figure does not jump with every packet. */
class SpeedMeter(private val windowMs: Long = 4_000L) {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    fun add(timeMs: Long, bytes: Long): Long {
        if (samples.isNotEmpty() && bytes < samples.last().second) samples.clear()
        samples.addLast(timeMs to bytes)
        while (samples.size > 2 && timeMs - samples[1].first >= windowMs) samples.removeFirst()
        val (since, then) = samples.first()
        return if (timeMs - since < 400) 0L else (bytes - then) * 1000 / (timeMs - since)
    }
}

/**
 * Owns every download Safari runs itself. It lives as long as the app's process, so closing the browser
 * window does not stop a transfer, and [DownloadService] keeps the process alive while one is running.
 */
object DownloadHub {

    private class Task(val record: DownloadRecord) {
        var run: Transfer? = null
        val meter = SpeedMeter()
        var speed = 0L
        val mobileMeter = SpeedMeter()
        var mobileSpeed = 0L
        var cookies: ((String) -> String?)? = null
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val tasks = LinkedHashMap<String, Task>()
    private val listeners = LinkedHashSet<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var ticking = false
    private val settled = ArrayList<DownloadProgress>()

    private val tick = object : Runnable {
        override fun run() {
            val running = synchronized(this@DownloadHub) {
                val now = android.os.SystemClock.elapsedRealtime()
                val active = tasks.values.filter { it.run != null }
                active.forEach { task ->
                    val bytes = task.run!!.downloaded
                    task.record.bytes = bytes
                    task.speed = task.meter.add(now, bytes)
                    task.mobileSpeed = task.mobileMeter.add(now, task.run!!.mobileBytes.get())
                    save(task.record)
                }
                ticking = active.isNotEmpty()
                ticking
            }
            changed()
            if (running) main.postDelayed(this, TICK_MS)
        }
    }

    private const val TICK_MS = 800L
    const val WAITING = "Waiting for Wi-Fi"

    @Synchronized
    fun attach(context: Context) {
        if (app != null) return
        val application = context.applicationContext ?: context
        app = application
        recordsFolder(application).listFiles { file -> file.extension == "json" }?.forEach { file ->
            val record = runCatching { json.decodeFromString<DownloadRecord>(file.readText()) }.getOrNull() ?: return@forEach
            // Nothing is running in a new process: what was mid-way waits for the person
            if (record.status == "downloading") {
                record.status = if (record.state.ranged) "paused" else "failed"
                save(record)
            }
            record.bytes = record.state.segments.sumOf { it.done }.coerceAtLeast(if (record.status == "completed") record.bytes else 0L)
            tasks[record.id] = Task(record)
        }
        DownloadNetwork.watch(application) { main.post { networkChanged() } }
    }

    fun addListener(listener: () -> Unit) = synchronized(this) { listeners.add(listener) }.let { }

    fun removeListener(listener: () -> Unit) = synchronized(this) { listeners.remove(listener) }.let { }

    private fun changed() {
        val current = synchronized(this) { listeners.toList() }
        main.post { current.forEach { it() } }
    }

    @Synchronized
    fun snapshot(): List<DownloadProgress> = tasks.values.map(::progressOf)

    /** Downloads that paused, failed or finished since this was last asked, for their notifications. */
    @Synchronized
    fun takeSettled(): List<DownloadProgress> = settled.toList().also { settled.clear() }

    private fun progressOf(task: Task): DownloadProgress {
        val r = task.record
        return DownloadProgress(
            id = r.id,
            fileName = r.fileName,
            mimeType = r.mimeType,
            status = r.status,
            downloadedBytes = r.bytes,
            totalBytes = r.state.total,
            bytesPerSecond = if (r.status == "downloading") task.speed else 0L,
            resumable = r.state.ranged,
            localPath = r.localPath,
            error = r.error,
            mobileBytesPerSecond = if (r.status == "downloading") task.mobileSpeed else 0L
        )
    }

    /** [cookies] is asked for each address the download visits. */
    fun start(context: Context, record: DownloadRecord, cookies: (String) -> String?) {
        attach(context)
        synchronized(this) {
            val task = Task(record).apply { this.cookies = cookies }
            tasks[record.id] = task
            save(record)
            launch(task)
        }
        wakeService(context)
    }

    fun pause(id: String) {
        synchronized(this) {
            val task = tasks[id] ?: return
            if (task.record.status != "downloading" || !task.record.state.ranged) return
            task.record.status = "paused"
            task.run?.let { task.record.bytes = it.downloaded; it.stop() }
            save(task.record)
            settled.add(progressOf(task))
        }
        changed()
        refreshService()
    }

    /** Holds downloads back while they may only use Wi-Fi and there is none, and lets them go when there is. */
    fun networkChanged() {
        val context = app ?: return
        if (DownloadNetwork.waits(context)) {
            val running = synchronized(this) { tasks.values.filter { it.run != null && it.record.status == "downloading" }.map { it.record.id } }
            if (running.isEmpty()) return
            synchronized(this) { running.forEach { id -> tasks[id]?.let { hold(it) } } }
            changed()
            refreshService()
        } else {
            val held = synchronized(this) { tasks.values.filter { it.record.status == "paused" && it.record.error == WAITING }.map { it.record.id } }
            held.forEach { resume(context, it) }
            updateMobile()
        }
    }

    private fun hold(task: Task) {
        task.record.status = "paused"
        task.record.error = WAITING
        task.run?.let { task.record.bytes = it.downloaded; it.stop() }
        save(task.record)
        settled.add(progressOf(task))
    }

    /** Mobile data is kept up only while a download could be using it. */
    private fun updateMobile() {
        val context = app ?: return
        val busy = synchronized(this) { tasks.values.any { it.record.status == "downloading" } }
        DownloadNetwork.holdMobile(context, busy && DownloadNetwork.combining())
    }

    /** Carries on a paused download, or tries a failed one again, keeping what it already has. */
    fun resume(context: Context, id: String): Boolean {
        attach(context)
        synchronized(this) {
            val task = tasks[id] ?: return false
            if (task.record.status != "paused" && task.record.status != "failed") return false
            task.record.status = "downloading"
            task.record.error = ""
            save(task.record)
            // A run that is still winding down starts the next one itself
            if (task.run == null) launch(task)
        }
        wakeService(context)
        changed()
        return true
    }

    /** Stops a download and throws its partial file away. Finished files are left where they are. */
    fun remove(id: String) {
        val context = app ?: return
        synchronized(this) {
            val task = tasks.remove(id) ?: return
            task.run?.stop()
            MediaDownload.folder(context, id).deleteRecursively()
            recordFile(context, id).delete()
            if (task.run == null) partFile(context, id).delete()
        }
        DownloadService.clearNotification(context, id)
        changed()
        refreshService()
    }

    /** Drops the bookkeeping of an entry taken off the list, leaving its notification alone. */
    fun forget(id: String) {
        val context = app ?: return
        synchronized(this) {
            if (tasks[id]?.run != null) return
            tasks.remove(id) ?: return
            MediaDownload.folder(context, id).deleteRecursively()
            recordFile(context, id).delete()
            partFile(context, id).delete()
        }
    }

    private fun launch(task: Task) {
        val context = app ?: return
        val record = task.record
        val part = partFile(context, record.id)
        val both = DownloadNetwork.combining()
        val run: Transfer = if (record.media.isNotEmpty()) MediaDownload(context, record, part) { fileName ->
            synchronized(this) {
                record.fileName = fileName
                record.mimeType = DownloadNames.mimeFor(fileName, record.mimeType)
                save(record)
            }
            changed()
        } else RangeDownload(
            url = record.url,
            part = part,
            state = record.state,
            connections = if (both) 6 else 4,
            pieces = if (both) 24 else 4,
            link = { worker, failures -> DownloadNetwork.link(context, worker, failures) },
            headersFor = { address ->
                buildMap {
                    if (record.userAgent.isNotBlank()) put("User-Agent", record.userAgent)
                    val cookie = task.cookies?.invoke(address)
                        ?: if (record.isPrivate || record.profile.isNotEmpty()) null else CookieManager.getInstance().getCookie(address)
                    if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                }
            },
            onResponse = { finalUrl, type, disposition ->
                synchronized(this) {
                    val header = disposition.ifBlank { record.contentDisposition }
                    val serverType = type.ifBlank { record.mimeType }
                    record.fileName = DownloadNames.resolve(finalUrl, header, serverType, record.url)
                    record.mimeType = DownloadNames.mimeFor(record.fileName, serverType)
                    save(record)
                }
                changed()
            }
        )
        task.run = run
        if (DownloadNetwork.waits(context)) {
            // Not started at all; it goes when Wi-Fi comes
            task.run = null
            record.status = "paused"
            record.error = WAITING
            save(record)
            settled.add(progressOf(task))
            main.post { changed(); refreshService() }
            return
        }
        updateMobile()
        Thread({ finish(task, run, part, run.run()) }, "download").start()
        if (!ticking) {
            ticking = true
            main.postDelayed(tick, TICK_MS)
        }
    }

    private fun finish(task: Task, run: Transfer, part: File, result: RangeDownload.Result) {
        val context = app ?: return
        val record = task.record
        // Copying a large file takes a while, so it happens outside the lock
        val published = if (result is RangeDownload.Result.Completed) {
            val size = part.length()
            runCatching { publish(context, part, record) }.getOrNull()?.let { it to size }
        } else null

        synchronized(this) {
            if (tasks[record.id] !== task) {
                // Removed while it was running
                part.delete()
                return
            }
            task.run = null
            task.speed = 0L
            record.bytes = run.downloaded
            when (result) {
                is RangeDownload.Result.Completed -> if (published != null) {
                    record.status = "completed"
                    record.localPath = published.first.first
                    record.fileName = published.first.second
                    record.bytes = published.second
                    record.state.total = published.second
                    record.state.segments = emptyList()
                    part.delete()
                } else {
                    // The data is all here, so trying again only repeats the save
                    record.status = "failed"
                    record.error = "Couldn't save the file"
                }
                is RangeDownload.Result.Stopped -> if (record.status == "downloading") {
                    // Resumed before the paused run had finished stopping
                    launch(task)
                }
                is RangeDownload.Result.Failed -> {
                    record.status = if (result.resumable) "paused" else "failed"
                    record.error = result.reason
                    // Half a file that cannot be continued is only taking up space
                    if (!result.resumable) part.delete()
                }
            }
            save(record)
            if (result !is RangeDownload.Result.Stopped) settled.add(progressOf(task))
        }
        // The service first: the list may drop a finished entry as soon as it hears of it
        refreshService()
        changed()
    }

    /** Moves a finished file into Downloads and returns where it went and the name it got. */
    private fun publish(context: Context, part: File, record: DownloadRecord): Pair<String, String> {
        // A picked folder that has gone falls back to Downloads rather than losing the file
        DownloadFolder.save(context, record.fileName, record.mimeType) { part.inputStream() }?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, record.fileName)
                put(MediaStore.Downloads.MIME_TYPE, record.mimeType)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri: Uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            try {
                checkNotNull(resolver.openOutputStream(uri)).use { out -> part.inputStream().use { it.copyTo(out, 256 * 1024) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            // The system renames a file whose name is taken
            val name = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull()
            return uri.toString() to (name ?: record.fileName)
        }
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        @Suppress("DEPRECATION")
        val folder = if (allowed) Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        else checkNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS))
        folder.mkdirs()
        var target = File(folder, record.fileName)
        var number = 1
        while (target.exists()) target = File(folder, "${number++}-${record.fileName}")
        if (!part.renameTo(target)) part.copyTo(target)
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(record.mimeType), null)
        return target.path to target.name
    }

    private fun recordsFolder(context: Context) = File(context.filesDir, "downloads").apply { mkdirs() }

    private fun recordFile(context: Context, id: String) = File(recordsFolder(context), "$id.json")

    private fun partFile(context: Context, id: String) =
        File(File(context.getExternalFilesDir(null) ?: context.filesDir, "partial"), "$id.part")

    private fun save(record: DownloadRecord) {
        val context = app ?: return
        runCatching {
            val tmp = File(recordsFolder(context), "${record.id}.tmp")
            tmp.writeText(json.encodeToString(record))
            tmp.renameTo(recordFile(context, record.id))
        }
    }

    private fun wakeService(context: Context) {
        // Refused when the app is in the background; the download still runs while the process lives
        runCatching { ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java)) }
    }

    private fun refreshService() {
        // Whatever changed may have ended the last download that mobile data was up for
        updateMobile()
        main.post { DownloadService.refresh() }
    }

    /** Lays what the hub knows over the list the browser keeps. Downloads handed to Android are left alone. */
    fun merge(items: List<DownloadItem>, progress: List<DownloadProgress>): List<DownloadItem> {
        val byId = progress.associateBy { it.id }
        return items.map { item ->
            if (item.systemDownloadId >= 0) return@map item
            val now = byId[item.id] ?: return@map if (item.isActive) item.copy(status = "failed", bytesPerSecond = 0L) else item
            item.copy(
                fileName = now.fileName,
                mimeType = now.mimeType,
                status = now.status,
                downloadedBytes = now.downloadedBytes,
                sizeBytes = if (now.totalBytes > 0L) now.totalBytes else item.sizeBytes,
                bytesPerSecond = now.bytesPerSecond,
                mobileBytesPerSecond = now.mobileBytesPerSecond,
                resumable = now.resumable,
                localPath = now.localPath.ifEmpty { item.localPath },
                error = now.error
            )
        }
    }
}
