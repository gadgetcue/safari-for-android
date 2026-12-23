package com.ios.safari.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.MimeTypeMap
import java.io.File
import java.net.URLDecoder

/** Saves downloads whose bytes live in the page itself (data: and blob: links). */
object LocalDownload {

    class Data(val mimeType: String, val bytes: ByteArray)

    fun parseDataUrl(url: String): Data? {
        if (!url.startsWith("data:")) return null
        val comma = url.indexOf(',')
        if (comma < 0) return null
        val meta = url.substring(5, comma)
        val body = url.substring(comma + 1)
        return runCatching {
            val bytes = if (meta.endsWith(";base64", ignoreCase = true)) {
                Base64.decode(body, Base64.DEFAULT)
            } else {
                URLDecoder.decode(body.replace("+", "%2B"), "UTF-8").toByteArray()
            }
            Data(meta.substringBefore(';').ifBlank { "text/plain" }, bytes)
        }.getOrNull()
    }

    fun fileName(suggested: String, mimeType: String): String {
        val clean = suggested.substringAfterLast('/').replace(Regex("[\\\\:*?\"<>|\\p{Cntrl}]"), "_").trim('.', ' ').take(120)
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        val base = clean.ifBlank { "download" }
        return if (extension == null || '.' in base && !base.endsWith(".bin")) base else base.removeSuffix(".bin") + ".$extension"
    }

    /** Returns where the file went: a content: address on Android 10 and later, a path before that. */
    fun save(context: Context, name: String, data: Data): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, data.mimeType)
            }
            val uri: Uri = checkNotNull(context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            checkNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(data.bytes) }
            return uri.toString()
        }
        val folder = checkNotNull(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS))
        var file = File(folder, name)
        var number = 1
        while (file.exists()) file = File(folder, "${number++}-$name")
        file.writeBytes(data.bytes)
        return file.path
    }

    /** Reads a blob: address from inside the page that made it and hands it back with a one-time token. */
    fun blobReaderJs(url: String, token: String): String = """
        (function() {
            fetch(${org.json.JSONObject.quote(url)}).then(function(r) { return r.blob(); }).then(function(blob) {
                if (blob.size > 50 * 1024 * 1024) throw new Error('too large');
                var reader = new FileReader();
                reader.onload = function() { window.SafariBridge.saveBlob('$token', reader.result); };
                reader.readAsDataURL(blob);
            }).catch(function() { window.SafariBridge.saveBlob('$token', ''); });
        })();
    """.trimIndent()
}
