package com.ios.safari.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.InputStream

/** Saving into a folder the person picked, in place of the phone's Downloads. */
object DownloadFolder {
    /** The picked folder's address, or blank. Set from Settings. */
    @Volatile var tree: String = ""

    /** Where the file went and the name it got, or null when the folder can no longer be written. */
    fun save(context: Context, name: String, mime: String, input: () -> InputStream): Pair<String, String>? {
        val picked = tree
        if (picked.isBlank()) return null
        return runCatching {
            val resolver = context.contentResolver
            val folder = Uri.parse(picked)
            val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
            val uri = checkNotNull(DocumentsContract.createDocument(resolver, parent, mime, name))
            try {
                checkNotNull(resolver.openOutputStream(uri)).use { out -> input().use { it.copyTo(out, 256 * 1024) } }
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver, uri) }
                throw e
            }
            val saved = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull()
            uri.toString() to (saved ?: name)
        }.getOrNull()
    }

    /** The folder's own name, for Settings. */
    fun label(picked: String): String =
        if (picked.isBlank()) "Downloads"
        else Uri.decode(picked.substringAfterLast('/')).substringAfterLast(':').substringAfterLast('/').ifBlank { "Phone" }
}
