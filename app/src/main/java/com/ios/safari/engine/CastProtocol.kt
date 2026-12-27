package com.ios.safari.engine

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.URI

/** One message of the Cast protocol: who, to whom, on which channel, and a line of JSON. */
data class CastMessage(val source: String, val destination: String, val namespace: String, val payload: String)

/**
 * The wire format of Google Cast, written out by hand: a length, then a small protobuf. It is all the
 * app needs of Google's Cast library, which would bring Play services with it.
 */
object CastWire {

    fun encode(message: CastMessage): ByteArray {
        val out = ByteArrayOutputStream()
        // 1: protocol version 0
        varint(out, 1 shl 3); varint(out, 0)
        text(out, 2, message.source)
        text(out, 3, message.destination)
        text(out, 4, message.namespace)
        // 5: the payload is text
        varint(out, 5 shl 3); varint(out, 0)
        text(out, 6, message.payload)
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): CastMessage {
        var at = 0
        fun number(): Int {
            var value = 0
            var shift = 0
            while (true) {
                val b = bytes[at++].toInt()
                value = value or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0) return value
                shift += 7
            }
        }
        val fields = HashMap<Int, String>()
        while (at < bytes.size) {
            val tag = number()
            if (tag and 7 == 2) {
                val length = number()
                fields[tag shr 3] = String(bytes, at, length, Charsets.UTF_8)
                at += length
            } else {
                number()
            }
        }
        return CastMessage(fields[2].orEmpty(), fields[3].orEmpty(), fields[4].orEmpty(), fields[6].orEmpty())
    }

    fun write(out: DataOutputStream, message: CastMessage) {
        val bytes = encode(message)
        out.writeInt(bytes.size)
        out.write(bytes)
        out.flush()
    }

    fun read(input: DataInputStream): CastMessage {
        val length = input.readInt()
        require(length in 1..MAX_MESSAGE) { "Bad message length $length" }
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return decode(bytes)
    }

    private const val MAX_MESSAGE = 1 shl 20

    private fun varint(out: ByteArrayOutputStream, value: Int) {
        var rest = value
        while (rest and 0x7F.inv() != 0) {
            out.write((rest and 0x7F) or 0x80)
            rest = rest ushr 7
        }
        out.write(rest)
    }

    private fun text(out: ByteArrayOutputStream, field: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        varint(out, (field shl 3) or 2)
        varint(out, bytes.size)
        out.write(bytes)
    }
}

/** What of a page's video can be handed to a TV for it to play by itself. */
sealed interface CastMedia {
    val startAt: Float

    /** A file or stream the TV can fetch for itself. */
    data class Link(val url: String, val type: String, override val startAt: Float) : CastMedia

    /** A YouTube video, which the TV's own YouTube plays. */
    data class YouTube(val id: String, override val startAt: Float) : CastMedia

    companion object {
        /**
         * Null when there is nothing to send: most streaming sites feed their player piece by piece
         * (a blob: address), which means nothing anywhere else.
         */
        fun of(page: String, source: String, startAt: Float): CastMedia? {
            youTubeId(page)?.let { return YouTube(it, startAt) }
            if (!source.startsWith("https://") && !source.startsWith("http://")) return null
            val path = source.substringBefore('?').substringBefore('#').lowercase()
            val type = when {
                path.endsWith(".m3u8") -> "application/x-mpegurl"
                path.endsWith(".mpd") -> "application/dash+xml"
                path.endsWith(".webm") -> "video/webm"
                else -> "video/mp4"
            }
            return Link(source, type, startAt)
        }

        fun youTubeId(page: String): String? {
            val uri = runCatching { URI(page) }.getOrNull() ?: return null
            val host = uri.host?.lowercase() ?: return null
            val parts = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            val id = when {
                host == "youtu.be" -> parts.firstOrNull()
                host != "youtube.com" && !host.endsWith(".youtube.com") -> null
                parts.firstOrNull() == "watch" ->
                    uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("v=") }?.removePrefix("v=")
                parts.firstOrNull() in listOf("shorts", "live", "embed") -> parts.getOrNull(1)
                else -> null
            }
            return id?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
        }
    }
}
