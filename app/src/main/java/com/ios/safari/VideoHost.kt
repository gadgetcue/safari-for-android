package com.ios.safari

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import com.ios.safari.data.SafariSettings
import com.ios.safari.ui.components.VideoControls
import com.ios.safari.ui.components.VideoPlayer
import com.ios.safari.ui.components.VideoScripts
import com.ios.safari.ui.components.CastPanel
import com.ios.safari.engine.CastMedia
import com.ios.safari.engine.PlayingFrame
import com.ios.safari.engine.TvCast
import com.ios.safari.engine.TvDevice
import com.ios.safari.ui.components.VideoState

private const val ACTION_PIP = "com.ios.safari.PIP"
private const val EXTRA_PIP = "button"
private const val PIP_PLAY = 0
private const val PIP_BACK = 1
private const val PIP_FORWARD = 2

/**
 * Everything a window does with a page's video: the full-screen player, Picture in Picture and
 * casting. Safari and the web apps on the Home Screen each have one. [evaluate] and [tapPage] act on
 * the page showing, and the activity passes its lifecycle calls on.
 */
class VideoHost(
    private val activity: ComponentActivity,
    private val evaluate: (String, (String?) -> Unit) -> Unit,
    private val tapPage: () -> Unit,
    private val page: () -> View?,
    private val settings: () -> SafariSettings,
    private val pageIsOpen: () -> Boolean,
    private val mayFloat: () -> Boolean,
    private val toast: (String) -> Unit,
    private val pageUrl: () -> String
) {
    private var videoView: View? = null
    private var viewCallback: WebChromeClient.CustomViewCallback? = null
    private val decor get() = activity.window.decorView as ViewGroup
    private val pip get() = Build.VERSION.SDK_INT >= 24 && activity.isInPictureInPictureMode

    fun create() = ContextCompat.registerReceiver(activity, pipButtons, IntentFilter(ACTION_PIP), ContextCompat.RECEIVER_NOT_EXPORTED).let {}

    fun destroy() = activity.unregisterReceiver(pipButtons)

    fun enter(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (videoView != null) {
            callback.onCustomViewHidden()
            return
        }
        // Held in a frame of ours, so its sound carries on when the screen goes off
        val held = PlayingFrame(activity).apply { addView(view) }
        videoView = held
        viewCallback = callback
        // Added now, so it comes ahead of the page's own Back handling
        activity.onBackPressedDispatcher.addCallback(activity, fullscreenBack)
        val controls = ComposeView(activity).apply {
            setContent {
                val look = settings()
                VideoPlayer(
                    video = held,
                    liquidGlassTint = look.liquidGlassTint,
                    glassStyle = look.glassStyle,
                    blur = look.glassBlurEnabled,
                    controlsHidden = controlsHidden.value
                ) {
                    VideoControls(
                        evaluate = evaluate,
                        onClose = { exit() },
                        onPictureInPicture = { float() },
                        castList = { place -> CastPanel(tvCast, place, onPick = { sendToTv(it) }, onMirror = { cast() }) },
                        onState = { onVideoState(it) },
                        zoomed = zoomed.value,
                        onZoom = { setZoomed(it) }
                    )
                }
            }
        }
        videoControls = controls
        controlsHidden.value = pip
        decor.addView(controls)
        // A site may put its own box full screen, controls and all: only its video is left showing
        decor.removeCallbacks(keepFilled)
        decor.post(keepFilled)
        // Asked for from the page menu: float it as soon as it has been laid out
        if (floatWhenFullscreen) {
            floatWhenFullscreen = false
            controls.postDelayed({ if (videoControls === controls) float() }, 350)
        }
        WindowInsetsControllerCompat(activity.window, decor).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private var videoControls: View? = null
    // Remembered, so the next video opens the way the last one was left
    private val choices by lazy { activity.getSharedPreferences("video_player", Context.MODE_PRIVATE) }
    private val zoomed by lazy { mutableStateOf(choices.getBoolean("fill", false)) }

    private fun setZoomed(fill: Boolean) {
        zoomed.value = fill
        choices.edit().putBoolean("fill", fill).apply()
        evaluate(VideoScripts.float(false, fill, stay = pip)) {}
    }
    private val controlsHidden = mutableStateOf(false)

    private val fullscreenBack = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = exit()
    }

    private var videoState: VideoState? = null
    private var floatWhenFullscreen = false

    /** Picture in Picture from the page menu: the video goes full screen first, then into the small window. */
    fun floatPageVideo() {
        fullscreenByTap(onNoVideo = { toast("No video to play in Picture in Picture") }) {
            floatWhenFullscreen = true
            decor.postDelayed({
                if (floatWhenFullscreen) {
                    floatWhenFullscreen = false
                    toast("Picture in Picture isn’t available for this video")
                }
            }, 2000)
        }
    }

    /** Puts the page's video full screen. A page only allows that in answer to a tap, so it is given one. */
    private fun fullscreenByTap(onNoVideo: () -> Unit = {}, beforeTap: () -> Unit = {}) {
        evaluate(VideoScripts.FULLSCREEN_ON_TAP) { found ->
            if (found != "true") {
                onNoVideo()
                return@evaluate
            }
            // The cover has to be drawn before it can be tapped
            decor.postDelayed({
                beforeTap()
                tapPage()
            }, 150)
        }
    }

    /** A video playing inside the page, which is not full screen, such as on YouTube. */
    private var inlineVideo: Pair<Int, Int>? = null

    // Android needs to know before you leave whether there is something to float, so the page is asked
    private val watchInlineVideo = object : Runnable {
        override fun run() {
            if (videoView == null && settings().autoPictureInPicture && pageIsOpen()) {
                evaluate(VideoScripts.PLAYING) { setInlineVideo(VideoScripts.playingSize(it)) }
            } else {
                setInlineVideo(null)
            }
            decor.postDelayed(this, 1000)
        }
    }

    private fun setInlineVideo(size: Pair<Int, Int>?) {
        if (size == inlineVideo) return
        inlineVideo = size
        updateParams()
    }

    fun onResume() {
        if (casting) {
            casting = false
            updateParams()
            if (playAfterCasting && videoView != null) {
                decor.postDelayed({ evaluate(VideoScripts.command("v.play();")) {} }, 400)
            }
        }
        decor.removeCallbacks(watchInlineVideo)
        decor.post(watchInlineVideo)
    }

    // What was last seen is kept: it decides whether the video floats
    fun onPause() {
        decor.removeCallbacks(watchInlineVideo)
    }

    private var casting = false
    private val tvCast by lazy { TvCast(activity.applicationContext) }

    /** Gives the TV the video to play by itself, from where it is now, and pauses it here once it has it. */
    private fun sendToTv(device: TvDevice) {
        val startAt = videoState?.time ?: 0f
        evaluate(VideoScripts.SOURCE) { result ->
            val media = runCatching {
                val json = org.json.JSONObject(org.json.JSONTokener(result).nextValue() as String)
                CastMedia.of(json.getString("page"), json.getString("src"), startAt)
            }.getOrNull()
            if (media == null || (BuildConfig.PLAY && media is CastMedia.YouTube)) {
                tvCast.problem = "This video can’t be sent by itself. Use Screen Mirroring."
            } else {
                tvCast.send(device, media) { evaluate(VideoScripts.command("v.pause();")) {} }
            }
        }
    }
    private var playAfterCasting = false

    /** Opens Android's own list of TVs and displays to send the screen to. */
    private fun cast() {
        // Going there must not count as leaving, or the video would float over the list
        casting = true
        // The video is stopped while its screen is away, and comes back a grey still unless started
        playAfterCasting = videoState?.paused == false
        updateParams()
        val opened = listOf(android.provider.Settings.ACTION_CAST_SETTINGS, "android.settings.WIFI_DISPLAY_SETTINGS").any { action ->
            runCatching { activity.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)) }.isSuccess
        }
        if (!opened) {
            casting = false
            updateParams()
            toast("This phone has no screen casting")
        }
    }

    private fun float() {
        if (BuildConfig.PLAY && onYouTube()) {
            toast("Picture in Picture isn’t available on YouTube")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            controlsHidden.value = true
            val entered = runCatching { activity.enterPictureInPictureMode(params()) }.getOrDefault(false)
            if (!entered) {
                controlsHidden.value = false
                toast("Picture in Picture isn’t available")
            }
        }
    }

    /** YouTube keeps playing outside its window for Premium only, so the Play build never floats it. */
    private fun onYouTube(): Boolean = CastMedia.youTubeId(pageUrl()) != null ||
        runCatching { java.net.URI(pageUrl()).host.orEmpty() }.getOrDefault("").let { it == "youtube.com" || it.endsWith(".youtube.com") }

    /** Whether leaving the app should float the video. */
    private fun floatsOnLeaving(): Boolean =
        !casting && (if (videoView != null) videoState?.paused == false else inlineVideo != null) &&
            settings().autoPictureInPicture && mayFloat() && !(BuildConfig.PLAY && onYouTube())

    @androidx.annotation.RequiresApi(26)
    private fun params(): PictureInPictureParams {
        val params = PictureInPictureParams.Builder()
        val video = videoState
        if (video == null) {
            inlineVideo?.let { (width, height) ->
                VideoScripts.pipRatio(width, height)?.let { params.setAspectRatio(Rational(it, 1000)) }
            }
        }
        if (video != null) {
            VideoScripts.pipRatio(video.width, video.height)?.let { params.setAspectRatio(Rational(it, 1000)) }
            val play = action(
                PIP_PLAY, if (video.paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (video.paused) "Play" else "Pause"
            )
            // Skip back, play, skip forward, as in Safari's window, where the phone has room for three
            params.setActions(
                if (activity.maxNumPictureInPictureActions >= 3) {
                    listOf(action(PIP_BACK, R.drawable.ic_skip_back10, "Back 10 seconds"), play, action(PIP_FORWARD, R.drawable.ic_skip_forward10, "Forward 10 seconds"))
                } else listOf(play)
            )
        }
        if (Build.VERSION.SDK_INT >= 31) {
            params.setAutoEnterEnabled(floatsOnLeaving())
            params.setSeamlessResizeEnabled(false)
        }
        return params.build()
    }

    @androidx.annotation.RequiresApi(26)
    private fun action(which: Int, icon: Int, label: String): RemoteAction {
        val press = PendingIntent.getBroadcast(
            activity, which, Intent(ACTION_PIP).setPackage(activity.packageName).putExtra(EXTRA_PIP, which),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(Icon.createWithResource(activity, icon), label, label, press)
    }

    private fun updateParams() {
        if (Build.VERSION.SDK_INT >= 26) runCatching { activity.setPictureInPictureParams(params()) }
    }

    private fun onVideoState(state: VideoState?) {
        val before = videoState
        videoState = state
        // The screen turns to suit the video, as it does on an iPhone held that way
        if (state != null && state.width > 0 && state.height > 0 && videoView != null && !pip &&
            (before == null || before.width != state.width || before.height != state.height)
        ) {
            activity.requestedOrientation = if (state.width >= state.height) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
        // The position changes all the time, and the window does not care about it
        if (before?.paused != state?.paused || before?.width != state?.width || before?.height != state?.height) {
            updateParams()
        }
    }

    /** The buttons on the small window. */
    private val pipButtons = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Safari and every open web app hear these: only the one in the small window answers
            if (!pip) return
            val action = when (intent.getIntExtra(EXTRA_PIP, PIP_PLAY)) {
                PIP_BACK -> "v.currentTime-=10;"
                PIP_FORWARD -> "v.currentTime+=10;"
                else -> "if(v.paused)v.play();else v.pause();"
            }
            evaluate(VideoScripts.command(action)) {}
        }
    }

    // Android 12 and later float the video by themselves, as set in the params
    fun onUserLeaveHint() {
        if (Build.VERSION.SDK_INT < 31 && floatsOnLeaving()) float()
    }

    /** Where the page was taken from while it fills the small window. */
    private var pageHome: Triple<View, ViewGroup, ViewGroup.LayoutParams>? = null
    private var filled = false

    /**
     * Puts only the video in the small window: the page is made to show nothing else, and is laid over
     * the app's bars. A video in another site's frame cannot be reached that way, so it is asked to go
     * full screen instead.
     */
    private fun fill(play: Boolean) {
        evaluate(VideoScripts.float(play, stay = true)) { found ->
            if (!pip || videoView != null) {
                evaluate(VideoScripts.UNFLOAT) {}
            } else if (found == "true") {
                filled = true
                liftPage()
                decor.removeCallbacks(keepFilled)
                decor.post(keepFilled)
                // Some players stop as the window shrinks, a moment after they were last told to play
                if (play) listOf(700L, 1800L).forEach { wait ->
                    decor.postDelayed({ if (filled && pip) evaluate(VideoScripts.command("if(v.paused)v.play();")) {} }, wait)
                }
            } else {
                fullscreenByTap()
            }
        }
    }

    // Also keeps the window's buttons right, and follows the page if it swaps in another video
    private val keepFilled = object : Runnable {
        override fun run() {
            if (!filled && videoView == null) return
            // The small window always shows the whole picture
            evaluate(VideoScripts.float(false, zoomed.value && !pip, stay = pip)) {}
            // The full-screen player reads the video for itself
            if (videoView == null) evaluate(VideoScripts.STATE) { if (filled) onVideoState(VideoScripts.parse(it)) }
            decor.postDelayed(this, 500)
        }
    }

    private fun liftPage() {
        val view = page() ?: return
        val home = view.parent as? ViewGroup ?: return
        if (home === decor) return
        pageHome = Triple(view, home, view.layoutParams)
        home.removeView(view)
        decor.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun unfill() {
        if (!filled) return
        filled = false
        if (videoView == null) decor.removeCallbacks(keepFilled)
        pageHome?.let { (view, home, params) ->
            decor.removeView(view)
            (view.parent as? ViewGroup)?.removeView(view)
            home.addView(view, params)
        }
        pageHome = null
        evaluate(VideoScripts.RESTORE) {}
        evaluate(VideoScripts.UNFLOAT) {}
        videoState = null
        updateParams()
    }

    fun onPictureInPictureModeChanged(floating: Boolean) {
        controlsHidden.value = floating
        val stopped = activity.lifecycle.currentState == Lifecycle.State.CREATED
        // Closing the small window leaves the app stopped, so the video should not play on unseen
        if (!floating && stopped) evaluate(VideoScripts.command("v.pause();")) {}
        if (floating) {
            // Floated from inside the page
            if (videoView == null) fill(play = inlineVideo != null)
        } else {
            // Opening the window again puts the video back in its page, as on iOS
            unfill()
        }
    }

    /**
     * A page may drop its own full screen as the window shrinks into Picture in Picture (YouTube does,
     * seeing the screen upright again), which leaves the whole page in the small window.
     */
    fun onPageLeftFullscreen() {
        val playing = videoState?.paused == false
        exit()
        // Given a moment: the page can leave just before Android says the window is small
        decor.postDelayed({
            if (pip && videoView == null) fill(play = playing)
        }, 400)
    }

    private fun exit() {
        if (videoView != null) {
            decor.removeCallbacks(keepFilled)
            evaluate(VideoScripts.RESTORE) {}
            evaluate(VideoScripts.UNFLOAT) {}
            WindowInsetsControllerCompat(activity.window, decor).show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        videoControls?.let { decor.removeView(it) }
        videoControls = null
        fullscreenBack.remove()
        videoView?.let { held ->
            (held.parent as? ViewGroup)?.removeView(held)
            // The site's view goes back to the engine the way it came, on its own
            (held as? ViewGroup)?.removeAllViews()
        }
        videoView = null
        viewCallback?.onCustomViewHidden()
        viewCallback = null
        videoState = null
        updateParams()
    }
}
