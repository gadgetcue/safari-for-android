package com.ios.safari.engine

import android.content.Context
import android.webkit.WebSettings
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * What Safari tells websites it is: Chrome, which is the engine really drawing the page.
 *
 * It used to say iPhone Safari. Bot filters compare the name with how the engine behaves, so that
 * brought CAPTCHAs and refusals, and sites sent code and video only an iPhone can run. The name is
 * also the same on every site: a check passed under one name is not honoured under another.
 */
object BrowserIdentity {
    private const val WEBVIEW_BRAND = "Android WebView"
    private const val FALLBACK =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36"

    /** [engine] is the WebView's own name; the parts that mark it as a page inside an app come out. */
    fun chromeName(engine: String, desktop: Boolean): String {
        if (!desktop) return engine.replace("; wv", "").replace(Regex(" Version/\\d+\\.\\d+"), "")
        val major = Regex("Chrome/(\\d+)").find(engine)?.groupValues?.get(1)
            ?: Regex("Chrome/(\\d+)").find(FALLBACK)!!.groupValues[1]
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
    }

    fun userAgent(context: Context, desktop: Boolean = false): String =
        chromeName(runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull() ?: FALLBACK, desktop)

    /** Gives a WebView the name, the details sent beside it, and no mention of this app. */
    // The one way to send no app name; androidx marks it restricted although WebView supports it
    @android.annotation.SuppressLint("RestrictedApi")
    fun apply(context: Context, settings: WebSettings, desktop: Boolean) {
        settings.userAgentString = userAgent(context, desktop)
        // Never name this app to websites; bot filters refuse pages that arrive from inside an app
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        runCatching {
            // Back to the engine's own first, so nothing of the desktop description is left behind
            WebSettingsCompat.setUserAgentMetadata(settings, UserAgentMetadata.Builder().build())
            val own = WebSettingsCompat.getUserAgentMetadata(settings)
            val told = UserAgentMetadata.Builder(own).setBrandVersionList(
                own.brandVersionList.map { if (it.brand == WEBVIEW_BRAND) asChrome(it) else it }
            )
            if (desktop) {
                told.setMobile(false).setPlatform("Linux").setPlatformVersion("").setModel("")
                    .setArchitecture("x86").setBitness(64)
            }
            WebSettingsCompat.setUserAgentMetadata(settings, told.build())
        }
    }

    private fun asChrome(own: UserAgentMetadata.BrandVersion): UserAgentMetadata.BrandVersion =
        UserAgentMetadata.BrandVersion.Builder().setBrand("Google Chrome")
            .setMajorVersion(own.majorVersion).setFullVersion(own.fullVersion).build()
}
