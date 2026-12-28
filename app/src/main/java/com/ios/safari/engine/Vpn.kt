package com.ios.safari.engine

import android.content.Context
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.ios.safari.data.SealedFile
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import java.io.File
import java.util.concurrent.Executors

enum class VpnStatus { OFF, CONNECTING, ON, NO_REPLY }

/**
 * The browser's own WireGuard tunnel. Android's VPN service carries it, limited to this app.
 * The UI reads the state; everything that can block runs on one background thread.
 */
object Vpn {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadScheduledExecutor()
    private var backend: GoBackend? = null

    var status by mutableStateOf(VpnStatus.OFF)
        private set
    var server by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    // Main thread only
    private var restoring = false
    private val waiting = mutableListOf<() -> Unit>()
    // Worker thread only. Bumped on every switch, so an old handshake check stops
    private var session = 0
    // A new file takes the old tunnel down before bringing the new one up
    @Volatile private var switching = false

    private val tunnel = object : Tunnel {
        override fun getName() = "safari"

        // Also called when another VPN app takes over
        override fun onStateChange(newState: Tunnel.State) {
            if (newState == Tunnel.State.DOWN && !switching) main.post {
                status = VpnStatus.OFF
            }
        }
    }

    private fun backend(context: Context) =
        backend ?: GoBackend(context.applicationContext).also { backend = it }

    private fun file(context: Context) = SealedFile(File(context.noBackupFilesDir, "vpn.bin"), "safari_vpn")

    private fun prefs(context: Context) = context.getSharedPreferences("vpn", Context.MODE_PRIVATE)

    /** The saved WireGuard file, for a backup. */
    fun savedConfig(context: Context): String? = file(context).read()

    /** Puts a backed up file back without connecting. */
    fun restoreConfig(context: Context, text: String): Boolean =
        VpnConfig.parse(text, context.packageName) != null && file(context).write(text)

    /** Reads which server the saved file points to, for Settings. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        worker.execute {
            val config = file(app).read()?.let { VpnConfig.parse(it, app.packageName) }
            main.post { server = config?.let(VpnConfig::server) }
        }
    }

    /** Saves a chosen file. Reconnects when the VPN is already on. */
    fun import(context: Context, text: String) {
        val app = context.applicationContext
        val config = VpnConfig.parse(text, app.packageName)
        if (config == null) {
            error = "That isn't a WireGuard file for all web traffic"
            return
        }
        error = null
        val reconnect = status != VpnStatus.OFF
        worker.execute {
            val saved = file(app).write(text)
            main.post {
                if (!saved) {
                    error = "The file couldn't be saved"
                } else {
                    server = VpnConfig.server(config)
                    if (reconnect) connect(app)
                }
            }
        }
    }

    fun remove(context: Context) {
        val app = context.applicationContext
        disconnect(app)
        server = null
        error = null
        worker.execute { file(app).delete() }
    }

    /** Android's permission to run a VPN must already have been granted. */
    fun connect(context: Context) {
        val app = context.applicationContext
        prefs(app).edit().putBoolean("on", true).apply()
        status = VpnStatus.CONNECTING
        error = null
        worker.execute {
            val mine = ++session
            switching = true
            val failure = runCatching {
                val config = checkNotNull(file(app).read()?.let { VpnConfig.parse(it, app.packageName) })
                backend(app).setState(tunnel, Tunnel.State.UP, config)
            }.exceptionOrNull()
            // A failed change must not leave the old tunnel running behind a switch that reads off
            if (failure != null) runCatching { backend?.setState(tunnel, Tunnel.State.DOWN, null) }
            switching = false
            main.post {
                if (failure != null) {
                    status = VpnStatus.OFF
                    error = "Couldn't start the VPN. Check your connection and the file"
                    android.widget.Toast.makeText(app, "The VPN is off: it couldn't start", android.widget.Toast.LENGTH_LONG).show()
                }
                finishRestore()
            }
            if (failure == null) awaitHandshake(app, mine, 0)
        }
    }

    // "Connected" is only shown once the server has really answered
    private fun awaitHandshake(context: Context, mine: Int, seconds: Int) {
        if (mine != session) return
        val answered = runCatching {
            val statistics = backend(context).getStatistics(tunnel)
            statistics.peers().any { (statistics.peer(it)?.latestHandshakeEpochMillis ?: 0L) > 0L }
        }.getOrDefault(false)
        main.post {
            if (status != VpnStatus.OFF) {
                status = when {
                    answered -> VpnStatus.ON
                    seconds >= 15 -> VpnStatus.NO_REPLY
                    else -> VpnStatus.CONNECTING
                }
            }
        }
        if (!answered) {
            val wait = if (seconds < 15) 1 else 5
            worker.schedule({ awaitHandshake(context, mine, seconds + wait) }, wait.toLong(), java.util.concurrent.TimeUnit.SECONDS)
        }
    }

    fun disconnect(context: Context) {
        val app = context.applicationContext
        prefs(app).edit().putBoolean("on", false).apply()
        status = VpnStatus.OFF
        finishRestore()
        worker.execute {
            session++
            runCatching { backend?.setState(tunnel, Tunnel.State.DOWN, null) }
        }
    }

    /**
     * Turns the VPN back on when the browser starts, if it was left on. Web pages are held back
     * until the tunnel is up, so none load outside it. Call from an activity.
     */
    fun restore(context: Context) {
        val app = context.applicationContext
        if (status != VpnStatus.OFF || restoring) return
        if (!prefs(app).getBoolean("on", false) || !file(app).exists) return
        if (VpnService.prepare(app) != null) {
            // Another VPN app has taken the permission since
            prefs(app).edit().putBoolean("on", false).apply()
            error = "The VPN is off because another VPN app took over"
            android.widget.Toast.makeText(app, error, android.widget.Toast.LENGTH_LONG).show()
            return
        }
        restoring = true
        holdPages(true)
        connect(app)
    }

    /** True while the VPN is meant to be on but is not up, so background work must not go online. */
    fun holdsBackgroundTraffic(context: Context): Boolean =
        prefs(context.applicationContext).getBoolean("on", false) && status != VpnStatus.ON

    /** Runs [action] once a restore that is under way has finished, or straight away. */
    fun whenReady(action: () -> Unit) {
        if (restoring) waiting += action else action()
    }

    private fun finishRestore() {
        if (!restoring) return
        restoring = false
        holdPages(false) {
            waiting.toList().also { waiting.clear() }.forEach { it() }
        }
    }

    // A proxy that answers nothing: requests fail instead of going out unprotected
    private fun holdPages(hold: Boolean, done: () -> Unit = {}) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            done()
            return
        }
        val executor = java.util.concurrent.Executor { main.post(it) }
        if (hold) {
            val nowhere = ProxyConfig.Builder().addProxyRule("127.0.0.1:9").build()
            ProxyController.getInstance().setProxyOverride(nowhere, executor) { done() }
        } else {
            ProxyController.getInstance().clearProxyOverride(executor) { done() }
        }
    }
}
