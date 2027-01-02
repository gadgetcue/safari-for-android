package com.ios.safari.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.net.URLDecoder

/**
 * Sign-in pages that other apps open are passed on to Chrome.
 *
 * Google refuses to sign anyone in inside a WebView, which is what Safari draws with. The whole
 * sign-in has to happen in one browser, so it is handed over as it arrives, before any page loads.
 * Chrome then takes the person back to the app.
 */
object SignInHandOff {
    private const val CHROME = "com.android.chrome"
    private const val TAB_SESSION = "android.support.customtabs.extra.SESSION"

    /** Whether [url] is the start of a sign-in, as opposed to an ordinary link. */
    fun isSignIn(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val address = url.removePrefix("https://").substringBefore('#')
        val host = address.substringBefore('/').substringBefore('?').lowercase()
        val path = "/" + address.substringBefore('?').substringAfter('/', "")
        val names = address.substringAfter('?', "").split('&')
            .map { runCatching { URLDecoder.decode(it.substringBefore('='), "UTF-8") }.getOrDefault("") }
            .toSet()
        if (host == "accounts.google.com" && (path.startsWith("/o/oauth2/") || path.startsWith("/signin/oauth"))) return true
        // Firebase's sign-in page, used by many apps
        if (path == "/__/auth/handler") return true
        // The OAuth request other sign-in services start with, on the way to Google
        return "client_id" in names && "redirect_uri" in names && "response_type" in names
    }

    /** True when Chrome took the page. Without Chrome it opens in Safari as before. */
    fun toChrome(context: Context, from: Intent, url: String): Boolean {
        if (!isSignIn(url)) return false
        // The extras go too, so a sign-in window the app asked for still looks like one
        val onward = Intent(Intent.ACTION_VIEW, from.data)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(CHROME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        from.extras?.let(onward::putExtras)
        // Opens as a sheet with a close button, not as one more Chrome tab
        if (!onward.hasExtra(TAB_SESSION)) onward.putExtras(Bundle().apply { putBinder(TAB_SESSION, null) })
        return runCatching { context.startActivity(onward) }.isSuccess
    }
}
