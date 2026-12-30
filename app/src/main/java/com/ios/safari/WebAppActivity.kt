package com.ios.safari

import android.webkit.RenderProcessGoneDetail
import android.view.ViewGroup
import android.Manifest
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.compose.ui.platform.ComposeView
import com.ios.safari.ui.components.IosAlertDialog
import com.ios.safari.ui.theme.ProvideSafariTheme
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SafariStore
import com.ios.safari.engine.ContentBlocker
import com.ios.safari.engine.DownloadNames
import com.ios.safari.util.FileTypes
import com.ios.safari.engine.LocalDownload
import com.ios.safari.engine.PlayingWebView
import com.ios.safari.engine.SitePermissions
import com.ios.safari.util.BrowserUtils
import java.io.ByteArrayInputStream

/** A site added to the Home Screen: its own window and task, with no browser bars. */
class WebAppActivity : ComponentActivity() {
    private lateinit var web: PlayingWebView
    private var files: ValueCallback<Array<Uri>>? = null
    private val pickFiles = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data.takeIf { result.resultCode == RESULT_OK }
        val clip = data?.clipData
        val picked = if (clip != null) (0 until clip.itemCount).map { clip.getItemAt(it).uri }
        else listOfNotNull(data?.data)
        files?.onReceiveValue(picked.toTypedArray())
        files = null
    }

    // A site's request for the camera, microphone or location waits here for Android's own prompt
    private var whenGranted: ((Set<String>) -> Unit)? = null
    private val askSystem = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val waiting = whenGranted
        whenGranted = null
        waiting?.invoke(granted(result.keys))
    }

    // Only the script injected for a blob: download knows its token, so a page can't write files itself
    private val blobNames = mutableMapOf<String, String>()

    // The full-screen player, Picture in Picture and casting, the same as in Safari
    private var settings = SafariSettings()
    private val video = VideoHost(
        activity = this,
        evaluate = { script, done -> web.evaluateJavascript(script) { done(it) } },
        tapPage = { tapCentre() },
        // There are no bars to cover here, and taking the page out of its window to lay it on top stopped playback
        page = { null },
        settings = { settings },
        pageIsOpen = { true },
        mayFloat = { true },
        toast = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
    )

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        com.ios.safari.ui.theme.DisplaySize.apply(this, newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val start = intent?.data?.takeIf { it.scheme == "http" || it.scheme == "https" }
        if (start == null) {
            finish()
            return
        }
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        ContentBlocker.load(applicationContext)
        // Sites with the shield turned off in Safari stay unshielded here too
        val saved = SafariStore(applicationContext).let { store -> store.load().also { store.close() } }
        settings = saved.settings
        val unshielded = saved.allowlistedAdBlockDomains.toSet()
        val shieldOff = { host: String ->
            unshielded.any { ContentBlocker.extractRootDomain(it) == ContentBlocker.extractRootDomain(host) }
        }
        applyWebTheme(resources.configuration)
        web = PlayingWebView(this)
        web.listen()
        web.openIntent = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Drawn as Safari's pages are: without its own layer a video stops decoding in the small window
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        video.create()
        val frame = FrameLayout(this).apply { addView(web) }
        setContentView(frame)
        ViewCompat.setOnApplyWindowInsetsListener(frame) { view, insets ->
            // Leaving a full-screen video brings every bar back, so the navigation bar is put away again
            if (insets.isVisible(WindowInsetsCompat.Type.navigationBars())) view.post { hideNavigationBar() }
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        web.settings.apply {
            javaScriptEnabled = settings.javaScriptEnabled
            textZoom = com.ios.safari.ui.theme.DisplaySize.textZoom(settings.defaultZoomPercent)
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
        }
        if (settings.contentBlockerEnabled && !shieldOff("youtube.com") &&
            androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                web, com.ios.safari.engine.ShieldScripts.YOUTUBE_JS, setOf("https://youtube.com", "https://*.youtube.com")
            )
        }
        if (settings.contentBlockerEnabled &&
            androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            val social = com.ios.safari.engine.ShieldScripts.socialOrigins(shieldOff)
            if (social.isNotEmpty()) {
                val script = assets.open("social_shield.js").bufferedReader().use { it.readText() }
                androidx.webkit.WebViewCompat.addDocumentStartJavaScript(web, script, social)
            }
        }
        if (settings.contentBlockerEnabled && !shieldOff("spotify.com") &&
            androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            val script = assets.open("spotify_shield.js").bufferedReader().use { it.readText() }
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(web, script, com.ios.safari.engine.ShieldScripts.SPOTIFY_ORIGINS)
        }
        // The same cookie and sign-in rules as a tab in Safari
        CookieManager.getInstance().setAcceptCookie(!settings.blockAllCookies)
        CookieManager.getInstance().setAcceptThirdPartyCookies(
            web, (!settings.preventCrossSiteTracking || settings.fixSignIn) && !settings.blockAllCookies
        )
        com.ios.safari.engine.BrowserIdentity.apply(this, web.settings, false)
        applyDarkening()
        paintBars(frame, null)
        web.webViewClient = object : WebViewClient() {
            private var page = start.host.orEmpty()

            // Without this a crashed or reclaimed renderer closes the whole app, Safari's tabs included
            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                (view?.parent as? ViewGroup)?.removeView(view)
                view?.destroy()
                val now = SystemClock.elapsedRealtime()
                if (now - lastRendererLoss < 30_000L) finish() else recreate()
                lastRendererLoss = now
                return true
            }

            private var failed: String? = null

            override fun onReceivedHttpAuthRequest(view: WebView?, handler: android.webkit.HttpAuthHandler, host: String, realm: String?) {
                signIn(host, handler)
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true) failed = request.url.toString()
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) = matchBars(frame)

            override fun onPageFinished(view: WebView?, url: String?) {
                if (url != null && url == failed) {
                    view?.evaluateJavascript(com.ios.safari.engine.SafariScripts.buildErrorPageJs(url), null)
                    failed = null
                }
                if (darken && url != null) {
                    view?.evaluateJavascript(com.ios.safari.engine.SafariScripts.DARKEN_IF_LEFT_LIGHT_JS) { matchBars(frame) }
                }
                matchBars(frame)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                page = url?.let { Uri.parse(it).host }.orEmpty()
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                if (request == null || request.isForMainFrame) return null
                val blocked = ContentBlocker.inspectRequest(
                    requestUrl = request.url.toString(),
                    pageHost = page,
                    blockAds = settings.contentBlockerEnabled,
                    preventCrossSite = settings.preventCrossSiteTracking,
                    blockCookieBanners = settings.blockCookieBanners,
                    allowlistedDomains = unshielded,
                    customBlockedDomains = saved.customBlockedDomains.toSet(),
                    accept = request.requestHeaders?.get("Accept").orEmpty()
                )
                return blocked?.let { WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0))) }
            }

            // Links to another site leave the web app and open in Safari, as on iOS
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return false
                val web = url.scheme == "http" || url.scheme == "https"
                if (web && (!request.isForMainFrame || !request.hasGesture() || sameSite(url.host, start.host))) return false
                if (url.scheme == "intent") {
                    openAppLink(url.toString())
                    return true
                }
                val target = Intent(Intent.ACTION_VIEW, url)
                if (web) target.setClass(this@WebAppActivity, MainActivity::class.java)
                else target.addCategory(Intent.CATEGORY_BROWSABLE)
                runCatching { startActivity(target) }
                return true
            }
        }
        // Pages that change their header as they go (single page apps, scrolling) are re-read
        web.setOnScrollChangeListener { _, _, y, _, oldY ->
            if (kotlin.math.abs(y - oldY) > 4) {
                frame.removeCallbacks(rematch)
                frame.postDelayed(rematch, 180)
            }
        }
        rematch = Runnable { matchBars(frame) }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) video.enter(view, callback)
            }

            override fun onHideCustomView() = video.onPageLeftFullscreen()

            override fun onReceivedTitle(view: WebView?, title: String?) {
                frame.postDelayed(rematch, 300)
            }

            override fun onShowFileChooser(view: WebView?, callback: ValueCallback<Array<Uri>>, params: FileChooserParams?): Boolean {
                files?.onReceiveValue(null)
                files = callback
                val types = FileTypes.accepted(params?.acceptTypes ?: emptyArray()) {
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(it)
                }
                val pick = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = types.singleOrNull() ?: "*/*"
                    if (types.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params?.mode == FileChooserParams.MODE_OPEN_MULTIPLE)
                }
                runCatching { pickFiles.launch(Intent.createChooser(pick, "Choose File")) }.onFailure {
                    files?.onReceiveValue(null)
                    files = null
                }
                return true
            }

            override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
                val host = Uri.parse(origin.orEmpty()).host ?: origin.orEmpty()
                confirm("\"$host\" would like to use your current location.", { callback?.invoke(origin, false, false) }) {
                    withPermissions(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) {
                        callback?.invoke(origin, it.isNotEmpty(), false)
                    }
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request ?: return
                // Licensed video and music; a web app has no private browsing to ask for
                val drm = SitePermissions.protectedMedia(request.resources)
                if (drm.isNotEmpty()) return request.grant(drm)
                val wanted = SitePermissions.supported(request.resources)
                if (wanted.isEmpty()) return request.deny()
                val host = request.origin?.host ?: request.origin.toString()
                confirm("\"$host\" would like to use your ${SitePermissions.describe(wanted)}.", { request.deny() }) {
                    withPermissions(wanted.values.toList()) { granted ->
                        val allowed = SitePermissions.grantable(wanted, granted)
                        if (allowed.isEmpty()) request.deny() else request.grant(allowed)
                    }
                }
            }
        }
        web.addJavascriptInterface(object {
            @JavascriptInterface
            fun saveBlob(token: String, dataUrl: String, pageName: String) {
                runOnUiThread {
                    val name = blobNames.remove(token) ?: return@runOnUiThread
                    val chosen = if (pageName.isBlank()) name else DownloadNames.sanitize(pageName)
                    save(chosen, LocalDownload.parseDataUrl(dataUrl))
                }
            }
        }, "SafariBridge")
        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, length ->
            val fileName = DownloadNames.resolve(url, contentDisposition.orEmpty(), mimeType.orEmpty())
            when {
                // These live in this page, so Safari could not fetch them
                url.startsWith("data:") -> save(fileName, LocalDownload.parseDataUrl(url))
                url.startsWith("blob:") -> {
                    val token = java.util.UUID.randomUUID().toString()
                    blobNames[token] = fileName
                    web.evaluateJavascript(LocalDownload.blobReaderJs(url, token), null)
                }
                else -> {
                    // Safari's own downloader takes it, so it is listed there and goes through the VPN.
                    // It is handed over inside the app: an intent from outside can't name a file to fetch
                    handOver = Download(url, fileName, mimeType.orEmpty(), userAgent, length, contentDisposition.orEmpty())
                    startActivity(Intent(this, MainActivity::class.java).setAction(ACTION_DOWNLOAD))
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else finish()
            }
        })
        if (name.isNotBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            setTaskDescription(ActivityManager.TaskDescription(name))
        }
        com.ios.safari.engine.Vpn.restore(this)
        // Waits for the VPN when it was left on
        com.ios.safari.engine.Vpn.whenReady {
            if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) web.loadUrl(start.toString())
        }
    }

    private fun granted(permissions: Collection<String>): Set<String> = permissions.filter {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }.toSet()

    private fun withPermissions(permissions: List<String>, then: (Set<String>) -> Unit) {
        val have = granted(permissions)
        if (have.size == permissions.size) return then(have)
        // Only one system prompt can be up at a time
        whenGranted?.invoke(emptySet())
        whenGranted = then
        askSystem.launch(permissions.toTypedArray())
    }

    // Safari's own alert, laid over the page
    private fun confirm(message: String, deny: () -> Unit, allow: () -> Unit) {
        val host = web.parent as? FrameLayout ?: return deny()
        val view = ComposeView(this)
        var answered = false
        lateinit var back: OnBackPressedCallback
        fun answer(then: () -> Unit) {
            if (answered) return
            answered = true
            back.remove()
            host.removeView(view)
            then()
        }
        // Each question has its own, so answering one of two does not leave the other's in place
        back = onBackPressedDispatcher.addCallback(this) { answer(deny) }
        view.setContent {
            ProvideSafariTheme(appearanceMode = settings.appearanceMode, isPrivate = false, liquidGlassTint = settings.liquidGlassTint) {
                IosAlertDialog(
                    title = message,
                    confirmText = "Allow",
                    dismissText = "Don\u2019t Allow",
                    onConfirm = { answer(allow) },
                    onDismiss = { answer(deny) }
                )
            }
        }
        host.addView(view)
    }

    private fun signIn(site: String, handler: android.webkit.HttpAuthHandler) {
        val host = web.parent as? FrameLayout ?: return handler.cancel()
        val view = ComposeView(this)
        var answered = false
        lateinit var back: OnBackPressedCallback
        fun answer(then: () -> Unit) {
            if (answered) return
            answered = true
            back.remove()
            host.removeView(view)
            then()
        }
        back = onBackPressedDispatcher.addCallback(this) { answer { handler.cancel() } }
        val page = android.net.Uri.parse(web.url.orEmpty())
        view.setContent {
            ProvideSafariTheme(appearanceMode = settings.appearanceMode, isPrivate = false, liquidGlassTint = settings.liquidGlassTint) {
                com.ios.safari.ui.components.SignInDialog(
                    message = com.ios.safari.ui.components.signInMessage(site, page.scheme == "https" && page.host == site),
                    onSignIn = { name, password -> answer { handler.proceed(name, password) } },
                    onCancel = { answer { handler.cancel() } }
                )
            }
        }
        host.addView(view)
    }

    private fun save(name: String, data: LocalDownload.Data?) {
        val saved = data != null && runCatching { LocalDownload.save(this, name, data) }.isSuccess
        Toast.makeText(this, if (saved) "Downloaded $name" else "Couldn\u2019t download $name", Toast.LENGTH_SHORT).show()
    }

    /** An intent: link names an app, with a web page to fall back on. */
    private fun openAppLink(link: String) {
        runCatching {
            val intent = Intent.parseUri(link, Intent.URI_INTENT_SCHEME)
            val fallback = intent.getStringExtra("browser_fallback_url")
            intent.addCategory(Intent.CATEGORY_BROWSABLE)
            intent.component = null
            intent.selector = null
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                if (fallback?.startsWith("http") == true) web.loadUrl(fallback)
            }
        }
    }

    // A web app has the screen to itself: only the status bar stays, a swipe brings the rest back
    private fun hideNavigationBar() {
        if (isInMultiWindowMode) return
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBar()
    }

    /** A tap in the middle of the page, for things a page only allows after one. */
    private fun tapCentre() {
        val start = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEachIndexed { i, action ->
            val event = MotionEvent.obtain(start, start + i * 40, action, web.width / 2f, web.height / 2f, 0)
            web.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    // Only once there is a page: without an address the window closes before one is made
    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) video.onResume()
    }

    override fun onPause() {
        if (::web.isInitialized) video.onPause()
        super.onPause()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::web.isInitialized) video.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        video.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    private var rematch = Runnable {}
    private var barColor: Int? = null

    /** Colours the status bar strip like the page under it. */
    private fun matchBars(frame: FrameLayout) {
        web.evaluateJavascript(BAR_COLOR_JS) { result ->
            paintBars(frame, parseCssColor(result.orEmpty().trim('"')))
        }
    }

    private fun paintBars(frame: FrameLayout, color: Int?) {
        val dark = isDark()
        val fill = color ?: barColor ?: if (dark) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        barColor = color ?: barColor
        frame.setBackgroundColor(fill)
        // Dark clock and icons on a light bar, white ones on a dark bar
        val light = androidx.core.graphics.ColorUtils.calculateLuminance(fill) > 0.45
        androidx.core.view.WindowCompat.getInsetsController(window, frame).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
    }

    private var darken = false

    /** Adaptive Dark, as in Safari: pages without a dark style of their own are darkened in Dark Mode. */
    private fun applyDarkening() {
        val night = isDark()
        val wanted = night && settings.adaptiveDarkMode
        darken = androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING) &&
            runCatching { androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(web.settings, wanted) }.isSuccess &&
            wanted
    }

    /** Safari's Appearance setting, or the phone's when that is Automatic. */
    private fun isDark(config: android.content.res.Configuration = resources.configuration) = when (settings.appearanceMode) {
        "dark" -> true
        "light" -> false
        else -> config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    private fun applyWebTheme(config: android.content.res.Configuration) {
        val dark = isDark(config)
        theme.applyStyle(if (dark) R.style.WebSchemeDark else R.style.WebSchemeLight, true)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        applyWebTheme(newConfig)
        super.onConfigurationChanged(newConfig)
        if (::web.isInitialized) applyDarkening()
        barColor = null
        rematch.run()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::web.isInitialized) web.saveState(outState)
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            video.destroy()
            web.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NAME = "web_app_name"
        const val ACTION_DOWNLOAD = "com.safari.browser.WEB_APP_DOWNLOAD"

        class Download(
            val url: String, val fileName: String, val mimeType: String,
            val userAgent: String?, val length: Long, val disposition: String
        )

        /** A web app's download, waiting for Safari to take it. */
        var handOver: Download? = null

        /** When the renderer last went, kept across the restart it causes. */
        private var lastRendererLoss = -60_000L

        // The colour at the top edge of the page: a solid header if there is one, else the
        // theme-color the site declares, else the page's background
        private val BAR_COLOR_JS = """
            (function() {
                function solid(c) { return c && c !== 'transparent' && !/^rgba\(.*,\s*0(\.\d+)?\)$/.test(c); }
                var e = document.elementFromPoint(window.innerWidth / 2, 2);
                while (e && e !== document.body && e !== document.documentElement) {
                    var c = getComputedStyle(e).backgroundColor;
                    if (solid(c) && e.getBoundingClientRect().width > window.innerWidth * 0.9) return c;
                    e = e.parentElement;
                }
                var metas = document.querySelectorAll('meta[name="theme-color"]');
                for (var i = 0; i < metas.length; i++) {
                    var m = metas[i].getAttribute('media');
                    if (!m || window.matchMedia(m).matches) return metas[i].content;
                }
                var roots = [document.body, document.documentElement];
                for (var j = 0; j < roots.length; j++) {
                    if (!roots[j]) continue;
                    var b = getComputedStyle(roots[j]).backgroundColor;
                    if (solid(b)) return b;
                }
                return '';
            })()
        """

        /** "rgb(1, 2, 3)", "rgba(..)", "#abc" or "#aabbcc"; null for anything else. */
        fun parseCssColor(css: String): Int? {
            val text = css.trim().lowercase()
            if (text.startsWith("#")) {
                val hex = text.drop(1).let { if (it.length == 3) it.map { c -> "$c$c" }.joinToString("") else it }
                if (hex.length != 6) return null
                return hex.toIntOrNull(16)?.let { it or (0xFF shl 24) }
            }
            if (!text.startsWith("rgb")) return null
            val parts = Regex("\\d+(\\.\\d+)?").findAll(text).map { it.value.toFloat().toInt() }.toList()
            if (parts.size < 3) return null
            return (0xFF shl 24) or (parts[0].coerceIn(0, 255) shl 16) or (parts[1].coerceIn(0, 255) shl 8) or parts[2].coerceIn(0, 255)
        }

        fun sameSite(a: String?, b: String?): Boolean =
            a != null && b != null && ContentBlocker.extractRootDomain(a) == ContentBlocker.extractRootDomain(b)
    }
}
