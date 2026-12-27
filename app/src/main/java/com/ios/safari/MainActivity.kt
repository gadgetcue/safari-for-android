package com.ios.safari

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
            onExitFullscreen = { exitFullscreenVideo() },
            onRequestBiometric = { onResult -> promptBiometricUnlock(onResult) },
            onRequestPermissions = { permissions, onResult -> requestSystemPermissions(permissions, onResult) },
            onSystemShare = { title, url -> shareExternally(title, url) },
            onToast = { msg -> toastMessage.value = msg }
        )

        // The same intent is handed back when Android rebuilds the app, which opened the link again
        val replayed = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!replayed) handleIncomingIntent(intent)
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
        decor.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val tabId = controller.activeTab.id
        val controls = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                com.ios.safari.ui.components.VideoControls(
                    evaluate = { script, done -> controller.webViewManager.evaluate(tabId, script, done) },
                    onClose = { exitFullscreenVideo() },
                    onPictureInPicture = { floatVideo() },
                    onRotate = {
                        requestedOrientation = if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        } else {
                            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    }
                )
            }
        }
        videoControls = controls
        decor.addView(controls)
        androidx.core.view.WindowInsetsControllerCompat(window, decor).apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    private var videoControls: View? = null

    private val fullscreenBack = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = exitFullscreenVideo()
    }

    private fun floatVideo() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            videoControls?.visibility = View.GONE
            val entered = runCatching {
                enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().build())
            }.getOrDefault(false)
            if (!entered) {
                videoControls?.visibility = View.VISIBLE
                toastMessage.value = "Picture in Picture isn’t available"
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        videoControls?.visibility = if (isInPictureInPictureMode) View.GONE else View.VISIBLE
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
        customVideoView?.let { decor.removeView(it) }
        customVideoView = null
        customVideoCallback?.onCustomViewHidden()
        customVideoCallback = null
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
        controller.shutdown()
    }
}
