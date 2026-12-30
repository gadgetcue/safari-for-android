package com.ios.safari.data

import kotlinx.serialization.Serializable

/** One byte range of a file. [end] is inclusive, or -1 when the server did not say how big the file is. */
@Serializable
data class DownloadSegment(val start: Long, val end: Long, @field:Volatile var done: Long = 0L) {
    val length: Long get() = if (end < 0) -1L else end - start + 1
    val finished: Boolean get() = end >= 0 && done >= length
}

/** What is needed to carry on a half-finished file. */
@Serializable
data class TransferState(
    var total: Long = -1L,
    var ranged: Boolean = false,
    /** ETag or Last-Modified, so a file that changed on the server is not stitched to its old half. */
    var validator: String = "",
    var segments: List<DownloadSegment> = emptyList()
)

/** A download run by Safari itself, saved next to its partial file. */
@Serializable
data class DownloadRecord(
    val id: String,
    val url: String,
    var fileName: String,
    var mimeType: String,
    val contentDisposition: String = "",
    val userAgent: String = "",
    val isPrivate: Boolean = false,
    /** The Safari profile's store it was started from; blank for Personal. */
    val profile: String = "",
    /** Set for a download the media engine makes from a web page: what was chosen (see MediaChoice). */
    val media: String = "",
    var status: String = "downloading",
    var localPath: String = "",
    var error: String = "",
    var bytes: Long = 0L,
    val state: TransferState = TransferState()
)
