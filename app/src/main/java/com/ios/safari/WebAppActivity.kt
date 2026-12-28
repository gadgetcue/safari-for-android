package com.ios.safari

import android.webkit.RenderProcessGoneDetail
import android.view.ViewGroup
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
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
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SafariStore
import com.ios.safari.engine.ContentBlocker
import java.io.ByteArrayInputStream

/** A site added to the Home Screen: its own window and task, with no browser bars. */
class WebAppActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var files: ValueCallback<Array<Uri>>? = null
    private val pickFiles = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { picked ->
        files?.onReceiveValue(picked.toTypedArray())
        files = null
    }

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
        web = WebView(this)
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
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
        }
        if (!shieldOff("youtube.com") &&
            androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                web, com.ios.safari.engine.ShieldScripts.YOUTUBE_JS, setOf("https://youtube.com", "https://*.youtube.com")
            )
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, settings.fixSignIn && !settings.blockAllCookies)
        if (settings.fixSignIn) {
            web.settings.userAgentString = web.settings.userAgentString.replace("; wv", "").replace(Regex(" Version/\\d+\\.\\d+"), "")
        }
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

            override fun onPageCommitVisible(view: WebView?, url: String?) = matchBars(frame)

            override fun onPageFinished(view: WebView?, url: String?) {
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
                    blockAds = true,
                    preventCrossSite = true,
                    blockCookieBanners = false,
                    allowlistedDomains = unshielded,
                    customBlockedDomains = emptyList<String>().toSet(),
                    accept = request.requestHeaders?.get("Accept").orEmpty()
                )
                return blocked?.let { WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0))) }
            }

            // Links to another site leave the web app and open in Safari, as on iOS
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return false
                val web = url.scheme == "http" || url.scheme == "https"
                if (web && (!request.isForMainFrame || !request.hasGesture() || sameSite(url.host, start.host))) return false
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
                pickFiles.launch("*/*")
                return true
            }
        }
        web.setDownloadListener { url, _, _, _, _ ->
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url), this, MainActivity::class.java))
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
        val dark = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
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
        val night = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        darken = night && settings.adaptiveDarkMode &&
            androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING) &&
            runCatching { androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(web.settings, true) }.isSuccess
    }

    private fun applyWebTheme(config: android.content.res.Configuration) {
        val dark = config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        theme.applyStyle(if (dark) R.style.WebSchemeDark else R.style.WebSchemeLight, true)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        applyWebTheme(newConfig)
        super.onConfigurationChanged(newConfig)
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
