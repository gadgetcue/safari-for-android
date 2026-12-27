package com.ios.safari.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The large icons sites offer for a Home Screen, which Safari uses for its Favorites tiles. */
object TouchIcons {
    private val icons = mutableStateMapOf<String, Bitmap>()
    private val asked = java.util.Collections.synchronizedSet(HashSet<String>())

    fun get(host: String): Bitmap? = icons[host]

    fun file(context: Context, host: String) =
        File(File(context.filesDir, "touch_icons"), host.replace(Regex("[^A-Za-z0-9.-]"), "_") + ".png")

    suspend fun load(context: Context, host: String, url: String) {
        if (host.isBlank() || !asked.add(host)) return
        val file = file(context, host)
        val bitmap = withContext(Dispatchers.IO) { if (file.exists()) BitmapFactory.decodeFile(file.path) else null }
            ?: WebAppIcon.fetch(url)?.takeIf { it.width >= 96 }?.also { fetched ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        file.parentFile?.mkdirs()
                        file.outputStream().use { fetched.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    }
                }
            }
        if (bitmap != null) icons[host] = bitmap
    }
}
