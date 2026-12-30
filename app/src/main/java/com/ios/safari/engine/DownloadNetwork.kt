package com.ios.safari.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

/** What the person allows downloads to use, and the two networks when both are used at once. */
object DownloadNetwork {
    @Volatile var wifiOnly = false
    @Volatile var combine = false

    @Volatile private var mobile: Network? = null
    private var mobileRequest: ConnectivityManager.NetworkCallback? = null
    private var watching = false

    private fun manager(context: Context) = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** A wired connection counts as Wi-Fi: it costs nothing by the byte. */
    fun onWifi(context: Context): Boolean {
        val cm = manager(context)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun waits(context: Context): Boolean = wifiOnly && !onWifi(context)

    /** Both at once: asked for, not held back to Wi-Fi, and no VPN that the second network would go around. */
    fun combining(): Boolean = combine && !wifiOnly && Vpn.status == VpnStatus.OFF

    /** Calls [changed] whenever the network in use changes, for as long as the app's process lives. */
    fun watch(context: Context, changed: () -> Unit) {
        if (watching) return
        watching = runCatching {
            manager(context).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = changed()
                override fun onLost(network: Network) = changed()
            })
        }.isSuccess
    }

    /** Keeps mobile data up beside Wi-Fi while [on]. */
    @Synchronized
    fun holdMobile(context: Context, on: Boolean) {
        val cm = manager(context)
        if (on && mobileRequest == null) {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { mobile = network }
                override fun onLost(network: Network) { if (mobile == network) mobile = null }
            }
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            if (runCatching { cm.requestNetwork(request, callback) }.isSuccess) mobileRequest = callback
        } else if (!on) {
            mobileRequest?.let { runCatching { cm.unregisterNetworkCallback(it) } }
            mobileRequest = null
            mobile = null
        }
    }

    /**
     * Every other worker goes over mobile data while Wi-Fi is the phone's own network. One that
     * fails there goes back to the usual way.
     */
    fun link(context: Context, worker: Int, failures: Int): RangeDownload.Link {
        val network = mobile
        return if (network != null && worker % 2 == 1 && failures == 0 && combining() && onWifi(context)) {
            RangeDownload.Link(true) { network.openConnection(it) }
        } else RangeDownload.Link.DEFAULT
    }
}
