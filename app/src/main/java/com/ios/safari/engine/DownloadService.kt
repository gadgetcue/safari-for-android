package com.ios.safari.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ios.safari.MainActivity
import com.ios.safari.R
import com.ios.safari.util.BrowserUtils

/** Keeps the app alive while files are downloading and shows one notification for each. */
class DownloadService : Service() {

    private val refresher: () -> Unit = { update() }
    private var foreground = 0
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        DownloadHub.attach(this)
        manager(this).createNotificationChannel(
            NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW)
        )
        DownloadHub.addListener(refresher)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android wants a notification up straight away, whatever the request was
        if (foreground == 0) {
            val lead = DownloadHub.snapshot().firstOrNull { it.status == "downloading" }
            if (lead != null) enterForeground(notificationId(lead.id), notificationFor(lead))
            else enterForeground(PLACEHOLDER_ID, builder().setContentTitle("Downloads").build())
        }
        val id = intent?.getStringExtra(EXTRA_ID)
        if (id != null) when (intent.action) {
            ACTION_PAUSE -> DownloadHub.pause(id)
            ACTION_RESUME -> DownloadHub.resume(this, id)
            ACTION_CANCEL -> DownloadHub.remove(id)
        }
        update()
        return START_NOT_STICKY
    }

    private fun enterForeground(id: Int, notification: Notification): Boolean = try {
        ServiceCompat.startForeground(
            this, id, notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        )
        foreground = id
        true
    } catch (_: Exception) {
        false
    }

    private fun update() {
        if (instance !== this) return
        val all = DownloadHub.snapshot()
        val running = all.filter { it.status == "downloading" }
        val notifications = manager(this)

        if (running.isNotEmpty()) {
            val lead = running.firstOrNull { notificationId(it.id) == foreground } ?: running.first()
            enterForeground(notificationId(lead.id), notificationFor(lead))
            notifications.cancel(PLACEHOLDER_ID)
            holdAwake(true)
        }
        // Anything that left the running state gets its closing notification once
        val closing = DownloadHub.takeSettled().filter { done -> running.none { it.id == done.id } }
        if (running.isEmpty()) {
            holdAwake(false)
            ServiceCompat.stopForeground(
                this,
                if (foreground == PLACEHOLDER_ID) ServiceCompat.STOP_FOREGROUND_REMOVE else ServiceCompat.STOP_FOREGROUND_DETACH
            )
            foreground = 0
        }
        (running.filter { notificationId(it.id) != foreground } + closing).forEach {
            notifications.notify(notificationId(it.id), notificationFor(it))
        }
        if (running.isEmpty()) stopSelf()
    }

    private fun notificationFor(download: DownloadProgress): Notification {
        val active = download.status == "downloading"
        val builder = builder()
            .setContentTitle(download.fileName)
            .setContentText(
                BrowserUtils.describeProgress(
                    download.status, download.downloadedBytes, download.totalBytes, download.bytesPerSecond, download.error
                )
            )
            .setOngoing(active)
            .setAutoCancel(!active)
        if (download.status == "completed") {
            builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
        } else {
            if (download.status == "paused" || download.status == "failed") builder.setSmallIcon(android.R.drawable.stat_notify_error)
            if (download.status != "failed") {
                val known = download.totalBytes > 0
                val percent = if (known) (download.downloadedBytes * 100 / download.totalBytes).toInt().coerceIn(0, 100) else 0
                builder.setProgress(100, percent, !known && active)
            }
            when {
                active && download.resumable -> builder.addAction(0, "Pause", action(ACTION_PAUSE, download.id))
                download.status == "paused" -> builder.addAction(0, "Resume", action(ACTION_RESUME, download.id))
                download.status == "failed" -> builder.addAction(0, "Try Again", action(ACTION_RESUME, download.id))
            }
            builder.addAction(0, "Cancel", action(ACTION_CANCEL, download.id))
        }
        return builder.build()
    }

    private fun builder(): NotificationCompat.Builder {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setAction(ACTION_SHOW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setColor(getColor(R.color.download_accent))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setSilent(true)
    }

    private fun action(name: String, id: String): PendingIntent {
        val intent = Intent(this, DownloadService::class.java).setAction(name)
            .setData(android.net.Uri.parse("download:$id"))
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getForegroundService(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun holdAwake(hold: Boolean) {
        if (hold && wake?.isHeld != true) {
            wake = (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "safari:download")
                .apply { acquire(WAKE_LIMIT_MS) }
        } else if (!hold) {
            wake?.takeIf { it.isHeld }?.release()
            wake = null
        }
    }

    /** Android 15 gives data transfers a few hours a day, after which the service has to let go. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        DownloadHub.snapshot().filter { it.status == "downloading" && it.resumable }.forEach { DownloadHub.pause(it.id) }
        update()
        stopSelf()
    }

    override fun onDestroy() {
        DownloadHub.removeListener(refresher)
        holdAwake(false)
        instance = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "com.safari.browser.SHOW_DOWNLOADS"
        private const val ACTION_PAUSE = "com.safari.browser.PAUSE_DOWNLOAD"
        private const val ACTION_RESUME = "com.safari.browser.RESUME_DOWNLOAD"
        private const val ACTION_CANCEL = "com.safari.browser.CANCEL_DOWNLOAD"
        private const val EXTRA_ID = "id"
        private const val CHANNEL = "downloads"
        private const val PLACEHOLDER_ID = 7001
        private const val WAKE_LIMIT_MS = 6L * 60 * 60 * 1000

        private var instance: DownloadService? = null

        private fun manager(context: Context) = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        private fun notificationId(id: String) = id.hashCode().let { if (it == 0 || it == PLACEHOLDER_ID) 1 else it }

        fun refresh() {
            instance?.update()
        }

        fun clearNotification(context: Context, id: String) {
            Handler(Looper.getMainLooper()).post {
                instance?.release(notificationId(id))
                manager(context).cancel(notificationId(id))
                instance?.update()
            }
        }
    }

    /** A foreground notification cannot be cancelled, so it is taken down first. */
    private fun release(id: Int) {
        if (foreground != id) return
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        foreground = 0
    }
}
