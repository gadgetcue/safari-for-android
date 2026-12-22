package com.ios.safari.engine

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.ios.safari.data.DownloadItem

data class DownloadSnapshot(
    val status: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val localPath: String? = null
)

/** Reads the real state of downloads that were handed to Android's DownloadManager. */
class DownloadTracker(context: Context) {

    private val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    /** Returns null if the system could not be asked. An id missing from the map is unknown to the system. */
    fun query(ids: List<Long>): Map<Long, DownloadSnapshot>? {
        if (ids.isEmpty()) return emptyMap()
        return try {
            val query = DownloadManager.Query().setFilterById(*ids.toLongArray())
            manager?.query(query)?.use { c ->
                val id = c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
                val status = c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
                val done = c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val total = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val uri = c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)
                buildMap {
                    while (c.moveToNext()) {
                        val local = c.getString(uri)?.let(Uri::parse)
                        put(
                            c.getLong(id),
                            DownloadSnapshot(
                                status = statusName(c.getInt(status)),
                                downloadedBytes = c.getLong(done),
                                totalBytes = c.getLong(total),
                                localPath = local?.takeIf { it.scheme == "file" }?.path
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Stops an unfinished download and removes its partial file. */
    fun cancel(id: Long) {
        try {
            manager?.remove(id)
        } catch (_: Exception) {
            // The system already dropped it
        }
    }

    companion object {
        fun statusName(systemStatus: Int): String = when (systemStatus) {
            DownloadManager.STATUS_SUCCESSFUL -> "completed"
            DownloadManager.STATUS_FAILED -> "failed"
            DownloadManager.STATUS_PAUSED -> "paused"
            else -> "downloading"
        }

        /** Applies [snapshots] to the [checkedIds] that were asked about, leaving every other item untouched. */
        fun merge(
            items: List<DownloadItem>,
            checkedIds: Set<Long>,
            snapshots: Map<Long, DownloadSnapshot>
        ): List<DownloadItem> = items.map { item ->
            if (!item.isActive || item.systemDownloadId !in checkedIds) return@map item
            val snap = snapshots[item.systemDownloadId] ?: return@map item.copy(status = "failed")
            item.copy(
                status = snap.status,
                downloadedBytes = snap.downloadedBytes.coerceAtLeast(0L),
                sizeBytes = if (snap.totalBytes > 0L) snap.totalBytes else item.sizeBytes,
                localPath = snap.localPath ?: item.localPath
            )
        }
    }
}
