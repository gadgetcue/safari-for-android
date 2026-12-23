package com.ios.safari.engine

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Keeps the filter lists current. New copies take effect the next time the app starts. */
object FilterUpdater {
    private const val EVERY = 4L * 24 * 60 * 60 * 1000
    private const val UBO = "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/"

    private val sources = mapOf(
        "easylist.txt" to listOf("https://easylist.to/easylist/easylist.txt"),
        "easyprivacy.txt" to listOf("https://easylist.to/easylist/easyprivacy.txt"),
        "ublock.txt" to listOf(
            "filters", "filters-2020", "filters-2021", "filters-2022", "filters-2023", "filters-2024",
            "filters-2025", "filters-2026", "filters-general", "filters-mobile", "privacy", "badware",
            "unbreak", "quick-fixes"
        ).map { "$UBO$it.txt" } +
            "https://raw.githubusercontent.com/brave/adblock-lists/master/brave-lists/brave-specific.txt"
    )

    private fun file(context: Context, name: String) = File(File(context.filesDir, "filters"), name)

    /** The downloaded copy, if it is newer than the one that came with this install. */
    fun fresh(context: Context, name: String): File? = file(context, name).takeIf {
        val installed = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        it.isFile && it.lastModified() > installed
    }

    /** Runs on the caller's background thread. A list is replaced only if every part arrived. */
    fun update(context: Context) {
        sources.forEach { (name, addresses) ->
            val target = file(context, name)
            val age = System.currentTimeMillis() - target.lastModified()
            if (target.isFile && age < EVERY) return@forEach
            runCatching {
                target.parentFile?.mkdirs()
                val part = File(target.path + ".part")
                part.outputStream().use { out ->
                    addresses.forEach { address ->
                        val connection = URL(address).openConnection() as HttpURLConnection
                        connection.connectTimeout = 10_000
                        connection.readTimeout = 20_000
                        try {
                            check(connection.responseCode == 200)
                            connection.inputStream.use { it.copyTo(out) }
                            out.write('\n'.code)
                        } finally {
                            connection.disconnect()
                        }
                    }
                }
                check(part.length() > 100_000 && part.renameTo(target))
            }
        }
    }
}
