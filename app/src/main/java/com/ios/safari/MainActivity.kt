package com.ios.safari

import android.content.Context
import android.content.IntentFilter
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import com.ios.safari.data.DownloadItem
import com.ios.safari.engine.SafariController
import com.ios.safari.engine.SafariSheet
import com.ios.safari.ui.SafariBrowserApp
import com.ios.safari.ui.theme.DisplaySize
import com.ios.safari.widget.SafariWidgets
import java.io.File


class MainActivity : FragmentActivity() {

    private companion object {
        const val REOPEN_SETTINGS = "reopenSettings"
    }

    private lateinit var controller: SafariController
    private val toastMessage = mutableStateOf<String?>(null)

    private lateinit var input: com.ios.safari.input.BrowserInput

    private var reopenSettings = false

    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private val video = VideoHost(
        activity = this,
        evaluate = { script, done -> controller.webViewManager.evaluate(controller.activeTab.id, script, done) },
        tapPage = { controller.webViewManager.tapCentre(controller.activeTab.id) },
        page = { controller.webViewManager.getExistingWebView(controller.activeTab.id) },
        settings = { controller.settings },
        pageIsOpen = { !controller.activeTab.isStartPage },
        // A locked private tab never floats
        mayFloat = { !(controller.isPrivateMode && controller.settings.requireBiometricForPrivate) },
        toast = { toastMessage.value = it }
    )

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

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        DisplaySize.apply(this, newBase)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean =
        input.onKey(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: android.view.MotionEvent): Boolean =
        input.onGenericMotion(event) || super.dispatchGenericMotionEvent(event)

    /** The list Android shows for ⌘ and / on a keyboard. */
    override fun onProvideKeyboardShortcuts(
        data: MutableList<android.view.KeyboardShortcutGroup>, menu: android.view.Menu?, deviceId: Int
    ) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data.add(com.ios.safari.input.ShortcutList.group())
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        if (input.onTouch(event)) return true
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            com.ios.safari.ui.components.LastTouch.at = androidx.compose.ui.geometry.Offset(event.rawX, event.rawY)
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        // Text fields ask LocalTextToolbar for their menu, which the address field answers itself
        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
        run { androidx.compose.foundation.ComposeFoundationFlags.isNewContextMenuEnabled = false }

        // Before any page loads, so none goes out ahead of the VPN
        com.ios.safari.engine.Vpn.restore(this)

        controller = SafariController(
            context = this,
            onPickFile = { callback, acceptTypes -> launchFilePicker(callback, acceptTypes) },
            onEnterFullscreen = { view, callback -> video.enter(view, callback) },
            onExitFullscreen = { video.onPageLeftFullscreen() },
            onRequestBiometric = { onResult -> promptBiometricUnlock(onResult) },
            onRequestPermissions = { permissions, onResult -> requestSystemPermissions(permissions, onResult) },
            onSystemShare = { title, url -> shareExternally(title, url) },
            onToast = { msg -> toastMessage.value = msg }
        )

        input = com.ios.safari.input.BrowserInput(this, controller, video)

        if (savedInstanceState?.getBoolean(REOPEN_SETTINGS) == true) controller.activeSheet = SafariSheet.SETTINGS

        // The same intent is handed back when Android rebuilds the app, which opened the link again
        val replayed = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!replayed) handleIncomingIntent(intent)
        video.create()
        // Pages that were held back while the VPN started load now
        var held = true
        com.ios.safari.engine.Vpn.whenReady { if (!held && !controller.activeTab.isStartPage) controller.reloadOrStop() }
        held = false

        setContent {
            // Display Size only takes hold in a new activity
            val size = DisplaySize.clean(controller.settings.displaySize)
            LaunchedEffect(size) {
                DisplaySize.save(this@MainActivity, size)
                if (size != DisplaySize.applied) {
                    reopenSettings = controller.activeSheet == SafariSheet.SETTINGS
                    controller.carryOver()
                    recreate()
                }
            }
            SafariBrowserApp(
                controller = controller,
                toastMessage = toastMessage.value,
                onClearToast = { toastMessage.value = null },
                onVoiceSearch = { launchVoiceSearch() },
                onPictureInPicture = { video.floatPageVideo() },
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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(REOPEN_SETTINGS, reopenSettings)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            WebAppActivity.ACTION_DOWNLOAD -> WebAppActivity.handOver?.let {
                WebAppActivity.handOver = null
                controller.dismissOverlays()
                controller.webViewManager.enqueueDownload(
                    it.url, it.fileName, it.mimeType.ifBlank { "application/octet-stream" }, it.userAgent,
                    it.length, false, it.disposition
                )
                controller.activeSheet = com.ios.safari.engine.SafariSheet.DOWNLOADS
            }
            SafariWidgets.ACTION_OPEN -> {
                SafariWidgets.read(intent)?.let { (action, url) -> controller.openFromWidget(action, url) }
            }
            com.ios.safari.engine.DownloadService.ACTION_SHOW -> {
                controller.dismissOverlays()
                controller.activeSheet = com.ios.safari.engine.SafariSheet.DOWNLOADS
            }
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                    controller.dismissOverlays()
                    controller.openNewTab(url, isPrivate = false, selectImmediately = true)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val q = intent.getStringExtra(SearchManager.QUERY)
                if (!q.isNullOrBlank()) {
                    controller.searchFromOutside(q)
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

    override fun onResume() {
        super.onResume()
        video.onResume()
        controller.onAppForeground()
    }

    override fun onPause() {
        video.onPause()
        super.onPause()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        video.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        video.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            controller.onAppBackgrounded()
            com.ios.safari.ui.sheets.applyChosenAppIcon(this)
            // The Home Screen is about to show, so bring its widgets up to date
            SafariWidgets.refresh(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        video.destroy()
        controller.shutdown()
    }
}
