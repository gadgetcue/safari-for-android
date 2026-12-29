package com.ios.safari.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ios.safari.R

/**
 * Keeps Safari running while a page is heard, and gives it the controls Android shows on the lock
 * screen and in the notification shade, which headset buttons work too.
 */
class PlaybackService : Service() {

    private lateinit var session: MediaSession
    private val handler = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private var shown: List<Any>? = null
    private var idle = false

    override fun onBind(intent: Intent?): IBinder? = null

    // Headphones pulled out: what was private should not carry on out loud
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = BackgroundPlay.command("pause")
    }

    private val giveUp = Runnable {
        BackgroundPlay.forget()
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Now Playing", NotificationManager.IMPORTANCE_LOW)
        )
        session = MediaSession(this, "Safari")
        session.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = BackgroundPlay.command("play")
            override fun onPause() = BackgroundPlay.command("pause")
            override fun onStop() = BackgroundPlay.command("pause")
            override fun onSeekTo(pos: Long) = BackgroundPlay.command("seek", pos / 1000.0)
            override fun onFastForward() = BackgroundPlay.command("skip", SKIP)
            override fun onRewind() = BackgroundPlay.command("skip", -SKIP)
            override fun onCustomAction(action: String, extras: android.os.Bundle?) =
                BackgroundPlay.command("skip", if (action == ACTION_BACK) -SKIP else SKIP)
        }, handler)
        session.isActive = true
        ContextCompat.registerReceiver(
            this, unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        BackgroundPlay.started(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> BackgroundPlay.command("play")
            ACTION_PAUSE -> BackgroundPlay.command("pause")
            ACTION_BACK -> BackgroundPlay.command("skip", -SKIP)
            ACTION_FORWARD -> BackgroundPlay.command("skip", SKIP)
            ACTION_DISMISS -> BackgroundPlay.forget()
        }
        // A start can reach a service that was already on its way out
        BackgroundPlay.started(this)
        // Android wants the notification up straight away, whatever the request was
        shown = null
        render()
        return START_NOT_STICKY
    }

    /** Shows what is playing now, or goes away when there is nothing. */
    fun render() {
        val now = BackgroundPlay.current()
        if (now == null) {
            // Started for something already gone: it still has to come to the front once
            if (shown == null) enterForeground(builder().setContentTitle("Safari").build())
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            BackgroundPlay.started(null)
            stopSelf()
            return
        }
        val track = now.track
        val duration = (track.duration * 1000).toLong()
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_REWIND or PlaybackState.ACTION_FAST_FORWARD or
                        (if (duration > 0) PlaybackState.ACTION_SEEK_TO else 0L)
                )
                .addCustomAction(ACTION_BACK, "Back 10 seconds", R.drawable.ic_skip_back10)
                .addCustomAction(ACTION_FORWARD, "Forward 10 seconds", R.drawable.ic_skip_forward10)
                .setState(
                    if (track.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    (track.position * 1000).toLong(), if (track.playing) track.rate else 0f, SystemClock.elapsedRealtime()
                )
                .build()
        )
        holdAwake(track.playing)
        if (track.playing) {
            handler.removeCallbacks(giveUp)
            idle = false
        } else if (!idle) {
            idle = true
            handler.postDelayed(giveUp, IDLE_MS)
        }
        // The position moves all the time: the notification is only rebuilt when what it says changes
        val says = listOf(track.playing, now.title, now.artist, duration)
        if (says == shown) return
        shown = says
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, now.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, now.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, if (duration > 0) duration else -1)
                .build()
        )
        val play = if (track.playing) action(android.R.drawable.ic_media_pause, "Pause", ACTION_PAUSE)
        else action(android.R.drawable.ic_media_play, "Play", ACTION_PLAY)
        val builder = builder()
            .setContentTitle(now.title)
            .setContentText(now.artist)
            .setOngoing(track.playing)
            .addAction(action(R.drawable.ic_skip_back10, "Back 10 seconds", ACTION_BACK))
            .addAction(play)
            .addAction(action(R.drawable.ic_skip_forward10, "Forward 10 seconds", ACTION_FORWARD))
            .setDeleteIntent(press(ACTION_DISMISS))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
        now.open?.let {
            session.setSessionActivity(PendingIntent.getActivity(this, it.data.hashCode(), it, FLAGS))
            builder.setContentIntent(PendingIntent.getActivity(this, it.data.hashCode(), it, FLAGS))
        }
        enterForeground(builder.build())
    }

    private fun builder() = Notification.Builder(this, CHANNEL)
        .setSmallIcon(android.R.drawable.ic_media_play)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setOnlyAlertOnce(true)

    private fun enterForeground(notification: Notification) {
        runCatching {
            ServiceCompat.startForeground(
                this, NOTIFICATION, notification,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            )
        }.onFailure {
            // Refused from the background: the controls are still worth showing
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification)
        }
    }

    private fun press(name: String) = PendingIntent.getService(this, 0, Intent(this, PlaybackService::class.java).setAction(name), FLAGS)

    private fun action(icon: Int, label: String, name: String) =
        Notification.Action.Builder(Icon.createWithResource(this, icon), label, press(name)).build()

    private fun holdAwake(hold: Boolean) {
        if (hold) {
            // Renewed with each report, so a player that vanished can't keep the phone awake
            (wake ?: getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "safari:playback")
                .also { it.setReferenceCounted(false); wake = it })
                .acquire(WAKE_MS)
        } else {
            wake?.takeIf { it.isHeld }?.release()
        }
    }

    // Safari swiped away takes its players with it
    override fun onTaskRemoved(rootIntent: Intent?) = render()

    override fun onDestroy() {
        handler.removeCallbacks(giveUp)
        holdAwake(false)
        unregisterReceiver(unplugged)
        session.release()
        if (BackgroundPlay.service === this) BackgroundPlay.started(null)
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "playback"
        const val NOTIFICATION = 7002
        const val SKIP = 10.0
        const val IDLE_MS = 10L * 60 * 1000
        const val WAKE_MS = 60_000L
        const val ACTION_PLAY = "com.safari.browser.PLAY"
        const val ACTION_PAUSE = "com.safari.browser.PAUSE"
        const val ACTION_BACK = "com.safari.browser.BACK"
        const val ACTION_FORWARD = "com.safari.browser.FORWARD"
        const val ACTION_DISMISS = "com.safari.browser.DISMISS"
        const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
