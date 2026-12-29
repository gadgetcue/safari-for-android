package com.ios.safari.engine

import android.content.Context

/** The Google Play build has no VPN: Play only lets VPN apps from organisation accounts use one. */
object Vpn {
    fun restore(context: Context) = Unit
    fun whenReady(action: () -> Unit) = action()
    fun holdsBackgroundTraffic(context: Context): Boolean = false
    fun savedConfig(context: Context): String? = null
    fun restoreConfig(context: Context, text: String): Boolean = false
}
