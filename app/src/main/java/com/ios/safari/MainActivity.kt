package com.ios.safari

import android.content.pm.ActivityInfo
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.util.Rational
import androidx.lifecycle.Lifecycle
import com.ios.safari.ui.components.VideoScripts
import com.ios.safari.ui.components.VideoState
import android.app.DownloadManager
import android.app.SearchManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Bundle
import android.webkit.MimeTypeMap
import androidx.activity.OnBackPressedCallback
import com.ios.safari.util.FileTypes
import android.speech.RecognizerIntent
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import com.ios.safari.data.DownloadItem
import com.ios.safari.engine.SafariController
import com.ios.safari.ui.SafariBrowserApp
import com.ios.safari.widget.SafariWidgets
import java.io.File

private const val ACTION_PIP = "com.ios.safari.PIP"
private const val EXTRA_PIP = "button"
private const val PIP_PLAY = 0
private const val PIP_BACK = 1
private const val PIP_FORWARD = 2

class MainActivity : FragmentActivity() {

    private lateinit var controller: SafariController
    private val toastMessage = mutableStateOf<String?>(null)

    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var customVideoView: View? = null
    private var customVideoCallback: WebChromeClient.CustomViewCallback? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = fileChooserCallback
        fileChooserCallback = null
        if (callback == null) return@registerForActivityResult
        val data = result.data
        val uris = when {
            result.resultCode != RESULT_OK || data == null -> null
            data.clipData != null -> Array(data.clipData!!.itemCount) { i -> data.clipData!!.getItemAt(i).uri }
            data.data != null -> arrayOf(data.data!!)
            else -> null
        }
        callback.onReceiveValue(uris)
    }

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                controller.openUrlInActiveTab(spoken)
            }
        }
    }

    private var permissionCallback: ((Set<String>) -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val callback = permissionCallback
        permissionCallback = null
        callback?.invoke(grantedAmong(result.keys))
    }

    private fun grantedAmong(permissions: Collection<String>): Set<String> = permissions.filter {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }.toSet()

    private fun requestSystemPermissions(permissions: List<String>, onResult: (Set<String>) -> Unit) {
        val granted = grantedAmong(permissions)
        if (granted.size == permissions.size) {
            onResult(granted)
            return
        }
        // Only one system prompt can be up at a time
        permissionCallback?.invoke(emptySet())
        permissionCallback = onResult
        permissionLauncher.launch(permissions.toTypedArray())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        // Before any page loads, so none goes out ahead of the VPN
        com.ios.safari.engine.Vpn.restore(this)

        controller = SafariController(
            context = this,
            onPickFile = { callback, acceptTypes -> launchFilePicker(callback, acceptTypes) },
            onEnterFullscreen = { view, callback -> enterFullscreenVideo(view, callback) },
            onExitFullscreen = { onPageLeftFullscreen() },
            onRequestBiometric = { onResult -> promptBiometricUnlock(onResult) },
            onRequestPermissions = { permissions, onResult -> requestSystemPermissions(permissions, onResult) },
            onSystemShare = { title, url -> shareExternally(title, url) },
            onToast = { msg -> toastMessage.value = msg }
        )

        // The same intent is handed back when Android rebuilds the app, which opened the link again
        val replayed = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!replayed) handleIncomingIntent(intent)
        ContextCompat.registerReceiver(this, pipButtons, IntentFilter(ACTION_PIP), ContextCompat.RECEIVER_NOT_EXPORTED)
        // Pages that were held back while the VPN started load now
        var held = true
        com.ios.safari.engine.Vpn.whenReady { if (!held && !controller.activeTab.isStartPage) controller.reloadOrStop() }
        held = false

        setContent {
            SafariBrowserApp(
                controller = controller,
                toastMessage = toastMessage.value,
                onClearToast = { toastMessage.value = null },
                onVoiceSearch = { launchVoiceSearch() },
                onPictureInPicture = { floatPageVideo() },
                onAddToHomeScreen = { title, url, icon, asWebApp -> pinWebsiteShortcut(title, url, icon, asWebApp) },
                onOpenExternal = { url -> openExternalBrowser(url) },
                onOpenDownload = { item -> openDownloadedFile(item) },
                onShareDownload = { item -> shareDownloadedFile(item) },
                onShowDownloads = { showDownloadsFolder() },
                onStatusBarDarkIcons = { useLightBar ->
                    enableEdgeToEdge(
                        statusBarStyle = if (useLightBar) {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (useLightBar) {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        }
                    )
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            SafariWidgets.ACTION_OPEN -> {
                SafariWidgets.read(intent)?.let { (action, url) -> controller.openFromWidget(action, url) }
            }
            com.ios.safari.engine.DownloadService.ACTION_SHOW -> {
                controller.activeSheet = com.ios.safari.engine.SafariSheet.DOWNLOADS
            }
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                    controller.openNewTab(url, isPrivate = false, selectImmediately = true)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val q = intent.getStringExtra(SearchManager.QUERY)
                if (!q.isNullOrBlank()) {
                    controller.openUrlInActiveTab(q)
                }
            }
        }
    }

    private fun launchFilePicker(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>) {
        fileChooserCallback?.onReceiveValue(null)
        fileChooserCallback = callback
        val types = FileTypes.accepted(acceptTypes) { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
        val pickIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = types.singleOrNull() ?: "*/*"
            if (types.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        try {
            fileChooserLauncher.launch(Intent.createChooser(pickIntent, "Choose File"))
        } catch (_: Exception) {
            fileChooserCallback?.onReceiveValue(null)
            fileChooserCallback = null
        }
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Safari")
        }
        try {
            voiceSearchLauncher.launch(intent)
        } catch (_: Exception) {
            toastMessage.value = "Voice search needs a speech service, such as Speech Services by Google"
        }
    }

    private fun promptBiometricUnlock(onResult: (Boolean) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(true)
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }

                override fun onAuthenticationFailed() {
                    // User can retry
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verify it's you")
            .setSubtitle("Unlock to continue")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    private fun enterFullscreenVideo(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (customVideoView != null) {
            callback.onCustomViewHidden()
            return
        }
        customVideoView = view
        customVideoCallback = callback
        // Added now, so it comes ahead of the page's own Back handling
        onBackPressedDispatcher.addCallback(this, fullscreenBack)
        val decor = window.decorView as ViewGroup
        val tabId = controller.activeTab.id
        val controls = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                val settings = controller.settings
                com.ios.safari.ui.components.VideoPlayer(
                    video = view,
                    liquidGlassTint = settings.liquidGlassTint,
                    glassStyle = settings.glassStyle,
                    blur = settings.glassBlurEnabled,
                    controlsHidden = controlsHidden.value
                ) {
                    com.ios.safari.ui.components.VideoControls(
                        evaluate = { script, done -> controller.webViewManager.evaluate(tabId, script, done) },
                        onClose = { exitFullscreenVideo() },
                        onPictureInPicture = { floatVideo() },
                        onCast = { castScreen() },
                        onState = { onVideoState(it) }
                    )
                }
            }
        }
        videoControls = controls
        controlsHidden.value = isInPictureInPictureModeNow()
        decor.addView(controls)
        // Asked for from the page menu: float it as soon as it has been laid out
        if (floatWhenFullscreen) {
            floatWhenFullscreen = false
            controls.postDelayed({ if (videoControls === controls) floatVideo() }, 350)
        }
        androidx.core.view.WindowInsetsControllerCompat(window, decor).apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    private var videoControls: View? = null
    private val controlsHidden = androidx.compose.runtime.mutableStateOf(false)

    private val fullscreenBack = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = exitFullscreenVideo()
    }

    private var videoState: VideoState? = null
    private var floatWhenFullscreen = false

    /** Picture in Picture from the page menu: the video goes full screen first, then into the small window. */
    private fun floatPageVideo() {
        val tabId = controller.activeTab.id
        fullscreenByTap(tabId, onNoVideo = { toastMessage.value = "No video to play in Picture in Picture" }) {
            floatWhenFullscreen = true
            window.decorView.postDelayed({
                if (floatWhenFullscreen) {
                    floatWhenFullscreen = false
                    toastMessage.value = "Picture in Picture isn’t available for this video"
                }
            }, 2000)
        }
    }

    /** Puts the page's video full screen. A page only allows that in answer to a tap, so it is given one. */
    private fun fullscreenByTap(tabId: String, onNoVideo: () -> Unit = {}, beforeTap: () -> Unit = {}) {
        controller.webViewManager.evaluate(tabId, VideoScripts.FULLSCREEN_ON_TAP) { found ->
            if (found != "true") {
                onNoVideo()
                return@evaluate
            }
            // The cover has to be drawn before it can be tapped
            window.decorView.postDelayed({
                beforeTap()
                controller.webViewManager.tapCentre(tabId)
            }, 150)
        }
    }

    /** A video playing inside the page, which is not full screen, such as on YouTube. */
    private var inlineVideo: Pair<Int, Int>? = null
    private var fullscreenForSmallWindow = false

    // Android needs to know before you leave whether there is something to float, so the page is asked
    private val watchInlineVideo = object : Runnable {
        override fun run() {
            val tab = controller.activeTab
            if (customVideoView == null && controller.settings.autoPictureInPicture && !tab.isStartPage) {
                controller.webViewManager.evaluate(tab.id, VideoScripts.PLAYING) { setInlineVideo(VideoScripts.playingSize(it)) }
            } else {
                setInlineVideo(null)
            }
            window.decorView.postDelayed(this, 1000)
        }
    }

    private fun setInlineVideo(size: Pair<Int, Int>?) {
        if (size == inlineVideo) return
        inlineVideo = size
        updatePictureInPicture()
    }

    override fun onResume() {
        super.onResume()
        if (casting) {
            casting = false
            updatePictureInPicture()
            if (playAfterCasting && customVideoView != null) {
                val tabId = controller.activeTab.id
                window.decorView.postDelayed({
                    controller.webViewManager.evaluate(tabId, VideoScripts.command("v.play();")) {}
                }, 400)
            }
        }
        window.decorView.removeCallbacks(watchInlineVideo)
        window.decorView.post(watchInlineVideo)
    }

    override fun onPause() {
        // What was last seen is kept: it decides whether the video floats
        window.decorView.removeCallbacks(watchInlineVideo)
        super.onPause()
    }

    private var casting = false
    private var playAfterCasting = false

    /** Opens Android's own list of TVs and displays to send the screen to. */
    private fun castScreen() {
        // Going there must not count as leaving, or the video would float over the list
        casting = true
        // The video is stopped while its screen is away, and comes back a grey still unless started
        playAfterCasting = videoState?.paused == false
        updatePictureInPicture()
        val opened = listOf(android.provider.Settings.ACTION_CAST_SETTINGS, "android.settings.WIFI_DISPLAY_SETTINGS").any { action ->
            runCatching { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)) }.isSuccess
        }
        if (!opened) {
            casting = false
            updatePictureInPicture()
            toastMessage.value = "This phone has no screen casting"
        }
    }

    private fun floatVideo() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            controlsHidden.value = true
            val entered = runCatching { enterPictureInPictureMode(pictureInPictureParams()) }.getOrDefault(false)
            if (!entered) {
                controlsHidden.value = false
                toastMessage.value = "Picture in Picture isn’t available"
            }
        }
    }

    /** Whether leaving the browser should float the video. A locked private tab never does. */
    private fun floatsOnLeaving(): Boolean =
        !casting && (if (customVideoView != null) videoState?.paused == false else inlineVideo != null) &&
            controller.settings.autoPictureInPicture &&
            !(controller.isPrivateMode && controller.settings.requireBiometricForPrivate)

    @androidx.annotation.RequiresApi(26)
    private fun pictureInPictureParams(): PictureInPictureParams {
        val params = PictureInPictureParams.Builder()
        val video = videoState
        if (video == null) {
            inlineVideo?.let { (width, height) ->
                VideoScripts.pipRatio(width, height)?.let { params.setAspectRatio(Rational(it, 1000)) }
            }
        }
        if (video != null) {
            VideoScripts.pipRatio(video.width, video.height)?.let { params.setAspectRatio(Rational(it, 1000)) }
            val play = pipAction(
                PIP_PLAY, if (video.paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (video.paused) "Play" else "Pause"
            )
            // Skip back, play, skip forward, as in Safari's window, where the phone has room for three
            params.setActions(
                if (maxNumPictureInPictureActions >= 3) {
                    listOf(pipAction(PIP_BACK, R.drawable.ic_skip_back10, "Back 10 seconds"), play, pipAction(PIP_FORWARD, R.drawable.ic_skip_forward10, "Forward 10 seconds"))
                } else listOf(play)
            )
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            params.setAutoEnterEnabled(floatsOnLeaving())
            params.setSeamlessResizeEnabled(false)
        }
        return params.build()
    }

    @androidx.annotation.RequiresApi(26)
    private fun pipAction(which: Int, icon: Int, label: String): RemoteAction {
        val press = PendingIntent.getBroadcast(
            this, which, Intent(ACTION_PIP).setPackage(packageName).putExtra(EXTRA_PIP, which),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(Icon.createWithResource(this, icon), label, label, press)
    }

    private fun isInPictureInPictureModeNow() = android.os.Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode

    private fun updatePictureInPicture() {
        if (android.os.Build.VERSION.SDK_INT >= 26) runCatching { setPictureInPictureParams(pictureInPictureParams()) }
    }

    private fun onVideoState(state: VideoState?) {
        val before = videoState
        videoState = state
        // The screen turns to suit the video, as it does on an iPhone held that way
        if (state != null && state.width > 0 && state.height > 0 && customVideoView != null && !isInPictureInPictureModeNow() &&
            (before == null || before.width != state.width || before.height != state.height)
        ) {
            requestedOrientation = if (state.width >= state.height) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
        // The position changes all the time, and the window does not care about it
        if (before?.paused != state?.paused || before?.width != state?.width || before?.height != state?.height) {
            updatePictureInPicture()
        }
    }

    /** The buttons on the small window. */
    private val pipButtons = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = when (intent.getIntExtra(EXTRA_PIP, PIP_PLAY)) {
                PIP_BACK -> "v.currentTime-=10;"
                PIP_FORWARD -> "v.currentTime+=10;"
                else -> "if(v.paused)v.play();else v.pause();"
            }
            controller.webViewManager.evaluate(controller.activeTab.id, VideoScripts.command(action)) {}
        }
    }

    // Android 12 and later float the video by themselves, as set in the params
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (android.os.Build.VERSION.SDK_INT < 31 && floatsOnLeaving()) floatVideo()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        controlsHidden.value = isInPictureInPictureMode
        if (isInPictureInPictureMode && customVideoView == null) {
            // Floated from inside the page: make the video fill the small window
            fullscreenForSmallWindow = true
            fullscreenByTap(controller.activeTab.id)
        } else if (!isInPictureInPictureMode && fullscreenForSmallWindow) {
            // Opening the window again puts the video back in its page, as on iOS
            fullscreenForSmallWindow = false
            if (lifecycle.currentState != Lifecycle.State.CREATED) exitFullscreenVideo()
        }
        // Closing the small window leaves the app stopped, so the video should not play on unseen
        if (!isInPictureInPictureMode && lifecycle.currentState == Lifecycle.State.CREATED) {
            controller.webViewManager.evaluate(controller.activeTab.id, VideoScripts.command("v.pause();")) {}
        }
    }

    /**
     * A page may drop its own full screen as the window shrinks into Picture in Picture (YouTube does,
     * seeing the screen upright again), which leaves the whole page in the small window.
     */
    private fun onPageLeftFullscreen() {
        exitFullscreenVideo()
        val tabId = controller.activeTab.id
        // Given a moment: the page can leave just before Android says the window is small
        window.decorView.postDelayed({
            if (isInPictureInPictureModeNow() && customVideoView == null) {
                // The video element itself this time, which the page does not take back
                fullscreenByTap(tabId)
            }
        }, 400)
    }

    private fun exitFullscreenVideo() {
        val decor = window.decorView as ViewGroup
        if (customVideoView != null) {
            controller.webViewManager.evaluate(controller.activeTab.id, com.ios.safari.ui.components.VideoScripts.RESTORE) {}
            androidx.core.view.WindowInsetsControllerCompat(window, decor).show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        videoControls?.let { decor.removeView(it) }
        videoControls = null
        fullscreenBack.remove()
        customVideoView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        customVideoView = null
        customVideoCallback?.onCustomViewHidden()
        customVideoCallback = null
        videoState = null
        updatePictureInPicture()
    }

    private fun shareExternally(title: String, url: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, url)
        }
        startActivity(Intent.createChooser(intent, "Share via"))
    }

    private fun openExternalBrowser(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toastMessage.value = "No external app found"
        }
    }

    private fun pinWebsiteShortcut(title: String, url: String, icon: android.graphics.Bitmap, asWebApp: Boolean) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            toastMessage.value = "Home Screen shortcuts not supported"
            return
        }
        val target = if (asWebApp) WebAppActivity::class.java else MainActivity::class.java
        val targetIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url), this, target)
            .putExtra(WebAppActivity.EXTRA_NAME, title)
        val shortcut = ShortcutInfoCompat.Builder(this, "safari_${asWebApp}_${url.hashCode()}")
            .setShortLabel(title.ifBlank { "Website" }.take(20))
            .setIcon(IconCompat.createWithAdaptiveBitmap(icon))
            .setIntent(targetIntent)
            .build()
        // The launcher asks to confirm, so nothing has been added yet
        ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
    }

    private fun downloadUri(item: DownloadItem): Uri? {
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val file = File(item.localPath)
        return item.localPath.takeIf { it.startsWith("content:") }?.let(Uri::parse)
            ?: item.systemDownloadId.takeIf { it >= 0 }?.let(manager::getUriForDownloadedFile)
            ?: file.takeIf { it.exists() }?.let { FileProvider.getUriForFile(this, "${packageName}.fileprovider", it) }
    }

    private fun openDownloadedFile(item: DownloadItem) {
        try {
            val uri = downloadUri(item)
            if (uri != null) {
                val openIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(openIntent, "Open file"))
            } else {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
            }
        } catch (_: Exception) {
            toastMessage.value = "Unable to open file"
        }
    }

    private fun shareDownloadedFile(item: DownloadItem) {
        try {
            val uri = downloadUri(item) ?: run {
                toastMessage.value = "The file is no longer there"
                return
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = android.content.ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Share file"))
        } catch (_: Exception) {
            toastMessage.value = "Unable to share file"
        }
    }

    private fun showDownloadsFolder() {
        runCatching { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
            .onFailure { toastMessage.value = "No app can show downloads" }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            controller.onAppBackgrounded()
            // The Home Screen is about to show, so bring its widgets up to date
            SafariWidgets.refresh(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(pipButtons)
        controller.shutdown()
    }
}
