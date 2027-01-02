package com.ios.safari.engine

import android.net.Uri
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsService
import androidx.browser.customtabs.CustomTabsSessionToken

/**
 * Says that Safari can show a page another app asks for in its "in-app browser".
 *
 * Many apps open their sign-in this way and do nothing when no browser offers it. The page itself
 * arrives as an ordinary link and opens in a tab. Nothing is loaded ahead of time, and the app is
 * told nothing about what happens on the page.
 */
class SignInTabsService : CustomTabsService() {
    override fun warmup(flags: Long): Boolean = true
    override fun newSession(sessionToken: CustomTabsSessionToken): Boolean = true
    override fun mayLaunchUrl(
        sessionToken: CustomTabsSessionToken, url: Uri?, extras: Bundle?, otherLikelyBundles: List<Bundle>?
    ): Boolean = false
    override fun extraCommand(commandName: String, args: Bundle?): Bundle? = null
    override fun updateVisuals(sessionToken: CustomTabsSessionToken, bundle: Bundle?): Boolean = false
    override fun requestPostMessageChannel(sessionToken: CustomTabsSessionToken, postMessageOrigin: Uri): Boolean = false
    override fun postMessage(sessionToken: CustomTabsSessionToken, message: String, extras: Bundle?): Int =
        RESULT_FAILURE_DISALLOWED
    override fun validateRelationship(
        sessionToken: CustomTabsSessionToken, relation: Int, origin: Uri, extras: Bundle?
    ): Boolean = false
    override fun receiveFile(sessionToken: CustomTabsSessionToken, uri: Uri, purpose: Int, extras: Bundle?): Boolean = false
}
