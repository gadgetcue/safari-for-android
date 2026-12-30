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
        DownloadFolder.save(context, name, data.mimeType) { data.bytes.inputStream() }?.let { return it.first }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, data.mimeType)
            }
            val uri: Uri = checkNotNull(context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            try {
                checkNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(data.bytes) }
            } catch (e: Exception) {
                // No empty file is left in Downloads
                runCatching { context.contentResolver.delete(uri, null, null) }
                throw e
            }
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
    /** Remembers the file name a page gives a blob: link, which the download event leaves out. */
    val NAME_WATCH_JS = """
        (function() {
            if (window.__safariNames) return;
            var names = window.__safariNames = {};
            function note(a) {
                if (a && a.href && a.href.indexOf('blob:') === 0 && a.getAttribute('download')) {
                    names[a.href] = a.getAttribute('download');
                }
            }
            document.addEventListener('click', function(e) {
                note(e.target && e.target.closest && e.target.closest('a[download]'));
            }, true);
            var click = HTMLAnchorElement.prototype.click;
            HTMLAnchorElement.prototype.click = function() { note(this); return click.apply(this, arguments); };
            var dispatch = HTMLAnchorElement.prototype.dispatchEvent;
            HTMLAnchorElement.prototype.dispatchEvent = function(e) {
                if (e && e.type === 'click') note(this);
                return dispatch.apply(this, arguments);
            };
        })();
    """.trimIndent()

    fun blobReaderJs(url: String, token: String): String = """
        (function() {
            fetch(${org.json.JSONObject.quote(url)}).then(function(r) { return r.blob(); }).then(function(blob) {
                if (blob.size > 50 * 1024 * 1024) throw new Error('too large');
                var reader = new FileReader();
                var link = document.querySelector('a[download][href="' + ${org.json.JSONObject.quote(url)} + '"]');
                var name = (window.__safariNames || {})[${org.json.JSONObject.quote(url)}] || (link && link.getAttribute('download')) || '';
                reader.onload = function() { window.SafariBridge.saveBlob('$token', reader.result, name); };
                reader.readAsDataURL(blob);
            }).catch(function() { window.SafariBridge.saveBlob('$token', '', ''); });
        })();
    """.trimIndent()
}
