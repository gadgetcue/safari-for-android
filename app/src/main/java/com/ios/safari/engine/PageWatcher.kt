package com.ios.safari.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ios.safari.MainActivity
import com.ios.safari.R
import com.ios.safari.data.PageWatch
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** "Notify Me": re-reads a page on a schedule and says when its visible text changes. */
object PageWatcher {
    private const val CHANNEL = "page_changes"
    private const val MAX_CHARS = 2_000_000

    private val hidden = Regex("(?is)<(script|style|noscript|svg|template)\\b.*?</\\1>|<!--.*?-->")
    private val tags = Regex("(?s)<[^>]*>")
    private val spaces = Regex("\\s+")

    fun visibleText(html: String): String =
        html.replace(hidden, " ").replace(tags, " ").replace(spaces, " ").trim()

    fun fingerprint(html: String): String =
        MessageDigest.getInstance("SHA-256").digest(visibleText(html).toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun workName(url: String) = "watch:$url"
    fun prefs(context: Context) = context.getSharedPreferences("page_watch", Context.MODE_PRIVATE)

    fun schedule(context: Context, watch: PageWatch) {
        prefs(context).edit().remove(watch.url).apply()
        val request = PeriodicWorkRequestBuilder<PageWatchWorker>(watch.intervalHours.toLong(), TimeUnit.HOURS)
            .setInputData(workDataOf("url" to watch.url, "title" to watch.title))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(workName(watch.url), ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    fun cancel(context: Context, url: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(url))
        prefs(context).edit().remove(url).apply()
    }

    /** Returns null when the page could not be read, so a failed check is never reported as a change. */
    fun download(context: Context, url: String): String? = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", BrowserIdentity.userAgent(context))
        try {
            if (connection.responseCode !in 200..299) null
            else connection.inputStream.bufferedReader().use { reader ->
                val out = StringBuilder()
                val buffer = CharArray(8192)
                while (out.length < MAX_CHARS) {
                    val n = reader.read(buffer)
                    if (n < 0) break
                    out.append(buffer, 0, n)
                }
                out.toString()
            }
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    fun notifyChanged(context: Context, url: String, title: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Page changes", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, url.hashCode(),
            Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        manager.notify(
            url.hashCode(),
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Page changed")
                .setContentText(title)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }
}

class PageWatchWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val url = inputData.getString("url") ?: return Result.failure()
        // With the VPN switched on, a check never goes out around it
        if (Vpn.holdsBackgroundTraffic(applicationContext)) return Result.success()
        val html = PageWatcher.download(applicationContext, url) ?: return Result.success()
        val now = PageWatcher.fingerprint(html)
        val prefs = PageWatcher.prefs(applicationContext)
        val before = prefs.getString(url, null)
        prefs.edit().putString(url, now).apply()
        if (before != null && before != now) {
            PageWatcher.notifyChanged(applicationContext, url, inputData.getString("title") ?: url)
        }
        return Result.success()
    }
}
