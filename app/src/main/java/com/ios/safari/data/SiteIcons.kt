package com.ios.safari.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.util.concurrent.Executors

/**
 * The small icons pages show, kept so lists still have them after a restart. Only pages from
 * normal tabs are saved, and clearing history removes them.
 */
object SiteIcons {
    private val disk = Executors.newSingleThreadExecutor()

    private fun folder(context: Context) = File(context.filesDir, "site_icons")

    fun save(context: Context, host: String, icon: Bitmap) {
        val app = context.applicationContext
        disk.execute {
            runCatching {
                folder(app).mkdirs()
                File(folder(app), host.replace(Regex("[^A-Za-z0-9.-]"), "_") + ".png")
                    .outputStream().use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    fun load(context: Context, found: (String, Bitmap) -> Unit) {
        val app = context.applicationContext
        disk.execute {
            folder(app).listFiles()?.forEach { file ->
                BitmapFactory.decodeFile(file.path)?.let { found(file.name.removeSuffix(".png"), it) }
            }
        }
    }

    fun clear(context: Context) {
        val app = context.applicationContext
        disk.execute { folder(app).deleteRecursively() }
    }
}
