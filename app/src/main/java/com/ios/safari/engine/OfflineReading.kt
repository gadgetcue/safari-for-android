package com.ios.safari.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.security.MessageDigest

/** Reading List pages kept on the phone: each is opened out of sight once and saved as a web archive. */
@SuppressLint("SetJavaScriptEnabled")
class OfflineReading(
    private val context: Context,
    private val blocked: (WebResourceRequest, String) -> Boolean = { _, _ -> false }
) {
    private val main = Handler(Looper.getMainLooper())
    private val folder get() = File(context.filesDir, "reading")
    private val queue = ArrayDeque<String>()
    private var working: WebView? = null

    fun file(url: String): File {
        val name = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
        return File(folder, "$name.mht")
    }

    fun has(url: String) = file(url).length() > 0

    /** Saves whatever of [urls] is not saved yet and drops the copies of pages no longer listed. */
    fun sync(urls: List<String>, save: Boolean) {
        val keep = urls.map { file(it).name }.toSet()
        folder.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        queue.clear()
        if (!save) return
        urls.filter { it.startsWith("http") && !has(it) }.forEach { queue.add(it) }
        next()
    }

    private fun next() {
        if (working != null) return
        val url = queue.removeFirstOrNull() ?: return
        val web = runCatching { WebView(context) }.getOrNull() ?: return
        working = web
        var done = false
        var failed = false
        fun finish(save: Boolean) {
            if (done) return
            done = true
            fun close() {
                web.destroy()
                working = null
                next()
            }
            if (!save) return close()
            folder.mkdirs()
            val target = file(url)
            val part = File(folder, target.name + ".part")
            web.saveWebArchive(part.path, false) { saved ->
                if (saved != null) part.renameTo(target) else part.delete()
                close()
            }
        }
        // A store of its own: saving a page leaves nothing behind in the person's browsing
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) WebViewCompat.setProfile(web, "safari_offline")
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.userAgentString = SafariWebViewManager.MOBILE_USER_AGENT
        // Laid out at a phone's size, so pictures that load on sight do
        val metrics = context.resources.displayMetrics
        web.measure(
            View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
        )
        web.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                if (request != null && blocked(request, url)) {
                    WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                } else null

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) failed = true
            }

            override fun onPageFinished(view: WebView?, address: String?) {
                main.postDelayed({ finish(!failed) }, 1500)
            }
        }
        web.loadUrl(url)
        main.postDelayed({ finish(false) }, 45_000)
    }
}
