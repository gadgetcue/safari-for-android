package com.ios.safari.engine

import com.ios.safari.BuildConfig

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ios.safari.MainActivity
import org.json.JSONObject
import java.util.Collections
import java.util.WeakHashMap

/**
 * A page whose sound carries on when its window is left or the screen goes off. A page told it is
 * hidden stops its own video (YouTube does, and so does the engine), so while something is audible
 * it is not told.
 */
open class PlayingWebView(context: Context) : WebView(context) {
    /** A private tab's title is not shown on the lock screen. */
    var isPrivate = false

    /** Opens the window this page is in, for a tap on the media notification. */
    var openIntent: Intent? = null

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(if (BackgroundPlay.isPlaying(this)) View.VISIBLE else visibility)
    }

    /** Takes back a "hidden" already given, for a page started again from the lock screen. */
    fun reveal() {
        if (isAttachedToWindow && windowVisibility != View.VISIBLE) super.onWindowVisibilityChanged(View.VISIBLE)
    }

    /** Gives the page the true answer again, once nothing has played for a long while. */
    fun conceal() {
        if (isAttachedToWindow) super.onWindowVisibilityChanged(windowVisibility)
    }

    /**
     * Starts following the page's players. Called by whoever makes the view, after anything that
     * must come before its first use, such as giving a private tab its own profile.
     */
    fun listen() = BackgroundPlay.watch(this)

    override fun destroy() {
        BackgroundPlay.release(this)
        super.destroy()
    }
}

/** The same for a site's own full-screen view, which the engine draws the page in instead. */
@SuppressLint("ViewConstructor")
class PlayingFrame(context: Context) : FrameLayout(context) {
    override fun dispatchWindowVisibilityChanged(visibility: Int) {
        super.dispatchWindowVisibilityChanged(if (BackgroundPlay.isPlaying()) View.VISIBLE else visibility)
    }

    fun reveal() {
        if (isAttachedToWindow && windowVisibility != View.VISIBLE) super.dispatchWindowVisibilityChanged(View.VISIBLE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        BackgroundPlay.frames.add(this)
    }

    override fun onDetachedFromWindow() {
        BackgroundPlay.frames.remove(this)
        super.onDetachedFromWindow()
    }
}

/** Follows every page's players, and runs [PlaybackService] for them. Main thread only. */
object BackgroundPlay {
    private data class Key(val web: PlayingWebView, val id: String)

    private val tracks = NowPlaying<Key>()
    private val replies = HashMap<Key, JavaScriptReplyProxy>()
    internal val frames: MutableSet<PlayingFrame> = Collections.newSetFromMap(WeakHashMap())
    private val handler = Handler(Looper.getMainLooper())

    internal var service: PlaybackService? = null
    private var starting = false

    /** What the lock screen shows, or null when nothing has been heard. */
    class Shown(val track: Track, val title: String, val artist: String, val open: Intent?)

    fun current(): Shown? {
        val (key, track) = tracks.current() ?: return null
        val web = key.web
        val site = runCatching { android.net.Uri.parse(web.url).host.orEmpty().removePrefix("www.").removePrefix("m.") }.getOrDefault("")
        return Shown(
            track,
            title = if (web.isPrivate) "Private Browsing" else track.title.ifBlank { web.title.orEmpty() }.ifBlank { site },
            artist = if (web.isPrivate) "" else track.artist.ifBlank { site },
            open = web.openIntent ?: Intent(web.context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun isPlaying(web: PlayingWebView? = null) = tracks.playing { web == null || it.web === web }

    fun watch(web: PlayingWebView) {
        // Google Play does not allow YouTube and the like to play on in the background
        if (BuildConfig.PLAY) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) return
        WebViewCompat.addWebMessageListener(web, "safariPlay", setOf("*")) { _, message, _, _, reply ->
            message.data?.let { heard(web, it, reply) }
        }
        WebViewCompat.addDocumentStartJavaScript(web, SCRIPT, setOf("*"))
    }

    private fun heard(web: PlayingWebView, data: String, reply: JavaScriptReplyProxy) {
        val report = runCatching { JSONObject(data) }.getOrNull() ?: return
        val key = Key(web, report.optString("id"))
        if (report.optBoolean("gone")) {
            tracks.remove(key)
            replies.remove(key)
        } else {
            replies[key] = reply
            tracks.update(
                key,
                Track(
                    playing = report.optBoolean("playing"),
                    title = report.optString("title"),
                    artist = report.optString("artist"),
                    position = report.optDouble("t", 0.0),
                    duration = report.optDouble("d", 0.0),
                    rate = report.optDouble("r", 1.0).toFloat()
                ),
                SystemClock.elapsedRealtime()
            )
            if (report.optBoolean("playing")) web.reveal()
        }
        changed()
    }

    fun release(web: PlayingWebView) {
        tracks.removeIf { it.web === web }
        replies.keys.removeAll { it.web === web }
        changed()
    }

    /** Play, pause, seek or skip, sent to the player the lock screen speaks for. */
    fun command(name: String, value: Double = 0.0) {
        val (key, _) = tracks.current() ?: return
        if (name == "play") {
            key.web.reveal()
            frames.forEach { it.reveal() }
        }
        val message = JSONObject().put("cmd", name).put("id", key.id).put("v", value)
        runCatching { replies[key]?.postMessage(message.toString()) }
    }

    /** The notification was swiped away, or has sat paused too long. */
    fun forget() {
        tracks.forgetPaused()
        replies.keys.map { it.web }.distinct().filterNot { isPlaying(it) }.forEach { it.conceal() }
        changed()
    }

    private val prune = object : Runnable {
        override fun run() {
            tracks.prune(SystemClock.elapsedRealtime())
            changed()
        }
    }

    private fun changed() {
        handler.removeCallbacks(prune)
        if (tracks.playing()) handler.postDelayed(prune, 5_000)
        val running = service
        if (running != null) {
            running.render()
        } else if (tracks.playing() && !starting) {
            // Android lets this start while the app is in front, which is when playing begins
            val context = tracks.current()?.first?.web?.context?.applicationContext ?: return
            starting = runCatching {
                ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
            }.isSuccess
        }
    }

    internal fun started(running: PlaybackService?) {
        service = running
        starting = false
    }

    /**
     * Runs in every frame of every page. Reports each player that has been heard (longer than a
     * few seconds, not muted), again every two seconds while it plays, and takes the lock screen's
     * buttons back the same way.
     */
    internal const val SCRIPT = """(function(){
if(window.__safariPlayWatch||!window.safariPlay)return;window.__safariPlayWatch=true;
var port=window.safariPlay,list=[];
function audible(e){return !e.paused&&!e.ended&&!e.muted&&e.volume>0&&!(e.duration<=5);}
function send(e,gone){
var on=audible(e);if(on&&!gone)e.__safariHeard=true;if(!e.__safariHeard)return;
var silent=!e.paused&&!e.ended&&(e.muted||e.volume===0);
var m=(navigator.mediaSession&&navigator.mediaSession.metadata)||{};
port.postMessage(JSON.stringify({id:e.__safariId,playing:on&&!gone,gone:!!gone||silent,
title:m.title||(window===window.top?document.title:''),artist:m.artist||'',
t:e.currentTime||0,d:isFinite(e.duration)?e.duration:0,r:e.playbackRate}));}
function watch(e){if(e.__safariId)return;e.__safariId=Math.random().toString(36).slice(2);list.push(e);
['playing','pause','ended','volumechange','emptied','seeked','ratechange'].forEach(function(n){e.addEventListener(n,function(){send(e);});});}
var play=HTMLMediaElement.prototype.play;
HTMLMediaElement.prototype.play=function(){watch(this);return play.apply(this,arguments);};
document.addEventListener('playing',function(ev){var e=ev.target;if(e instanceof HTMLMediaElement&&!e.__safariId){watch(e);send(e);}},true);
setInterval(function(){list.forEach(function(e){if(audible(e))send(e);});},2000);
window.addEventListener('pagehide',function(){list.forEach(function(e){send(e,true);});});
port.onmessage=function(ev){var m=JSON.parse(ev.data);
list.forEach(function(e){if(e.__safariId!==m.id)return;
if(m.cmd==='play'){var q=e.play();if(q&&q.catch)q.catch(function(){});}
else if(m.cmd==='pause')e.pause();
else if(m.cmd==='seek')e.currentTime=m.v;
else if(m.cmd==='skip')e.currentTime=Math.max(0,e.currentTime+m.v);});};
})()"""
}
