package com.ios.safari

import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
        applyWebTheme(resources.configuration)
        web = WebView(this)
        val frame = FrameLayout(this).apply { addView(web) }
        setContentView(frame)
        ViewCompat.setOnApplyWindowInsetsListener(frame) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = true
        }
        if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) {
            androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                web, com.ios.safari.engine.ShieldScripts.YOUTUBE_JS, setOf("https://youtube.com", "https://*.youtube.com")
            )
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false)
        web.webViewClient = object : WebViewClient() {
            private var page = start.host.orEmpty()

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
                    allowlistedDomains = emptyList<String>().toSet(),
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
        web.webChromeClient = object : WebChromeClient() {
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
        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) web.loadUrl(start.toString())
    }

    private fun applyWebTheme(config: android.content.res.Configuration) {
        val dark = config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        theme.applyStyle(if (dark) R.style.WebSchemeDark else R.style.WebSchemeLight, true)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        applyWebTheme(newConfig)
        super.onConfigurationChanged(newConfig)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::web.isInitialized) web.saveState(outState)
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NAME = "web_app_name"

        fun sameSite(a: String?, b: String?): Boolean =
            a != null && b != null && ContentBlocker.extractRootDomain(a) == ContentBlocker.extractRootDomain(b)
    }
}
