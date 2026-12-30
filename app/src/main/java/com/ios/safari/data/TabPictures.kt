package com.ios.safari.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.util.concurrent.Executors

/**
 * The picture of each open tab, kept on disk so that after a restart its card is not blank and the
 * page is not black while it loads again. Private tabs are never written.
 */
object TabPictures {
    private val disk = Executors.newSingleThreadExecutor()

    private fun folder(context: Context) = File(context.filesDir, "tab_pictures")

    private fun file(context: Context, tabId: String) =
        File(folder(context), tabId.filter { it.isLetterOrDigit() || it == '-' || it == '_' } + ".jpg")

    fun save(context: Context, tabId: String, picture: Bitmap) {
        disk.execute {
            runCatching {
                folder(context).mkdirs()
                val part = File(folder(context), "writing.tmp")
                part.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                part.renameTo(file(context, tabId))
            }
        }
    }

    fun remove(context: Context, tabId: String) {
        disk.execute { file(context, tabId).delete() }
    }

    fun clear(context: Context) {
        disk.execute { folder(context).deleteRecursively() }
    }

    /** Hands over the pictures of the tabs still open and deletes the rest. */
    fun load(context: Context, tabIds: List<String>, found: (String, Bitmap) -> Unit) {
        disk.execute {
            runCatching {
                val kept = tabIds.associateBy { file(context, it).name }
                folder(context).listFiles()?.forEach { saved ->
                    val id = kept[saved.name]
                    if (id == null) saved.delete() else BitmapFactory.decodeFile(saved.path)?.let { found(id, it) }
                }
            }
        }
    }
}
