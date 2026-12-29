package com.ios.safari.engine

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** A TV that takes casts. */
data class TvDevice(val id: String, val name: String, val host: String, val port: Int)

/**
 * Finds the TVs on the network and sends one a video, from inside the app. The TV then plays it by
 * itself, so nothing is kept open: the connection lasts only as long as it takes to hand the video over.
 */
class TvCast(context: Context) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val devices = mutableStateListOf<TvDevice>()

    /** The TV being connected to. */
    var connecting by mutableStateOf<TvDevice?>(null)
        private set

    /** The TV that was last given a video. */
    var playing by mutableStateOf<TvDevice?>(null)
        private set

    var problem by mutableStateOf<String?>(null)

    private var search: NsdManager.DiscoveryListener? = null
    private val waiting = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private var job: Job? = null

    fun startSearch() {
        if (search != null) return
        problem = null
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(info: NsdServiceInfo) {
                scope.launch { waiting.add(info); resolveNext() }
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                scope.launch { devices.removeAll { it.id == info.serviceName && it != playing } }
            }

            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, error: Int) {
                scope.launch { search = null; problem = "Couldn’t look for TVs. Check Wi‑Fi is on." }
            }
            override fun onStopDiscoveryFailed(type: String, error: Int) {}
        }
        search = listener
        runCatching { nsd.discoverServices(SERVICE, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { search = null; problem = "Couldn’t look for TVs." }
    }

    fun stopSearch() {
        search?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        search = null
        waiting.clear()
    }

    // Android resolves one at a time
    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving) return
        val next = waiting.removeFirstOrNull() ?: return
        resolving = true
        val listener = object : NsdManager.ResolveListener {
            override fun onServiceResolved(info: NsdServiceInfo) {
                scope.launch {
                    val host = info.host?.hostAddress
                    if (host != null) {
                        val name = info.attributes["fn"]?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() } ?: info.serviceName
                        val device = TvDevice(info.serviceName, name, host, info.port)
                        val at = devices.indexOfFirst { it.id == device.id }
                        if (at >= 0) devices[at] = device else devices.add(device)
                    }
                    resolving = false
                    resolveNext()
                }
            }

            override fun onResolveFailed(info: NsdServiceInfo, error: Int) {
                scope.launch { resolving = false; resolveNext() }
            }
        }
        runCatching { nsd.resolveService(next, listener) }.onFailure { resolving = false; resolveNext() }
    }

    /** Hands [media] to the TV. [onPlaying] runs once the TV has it. */
    fun send(device: TvDevice, media: CastMedia, onPlaying: () -> Unit) {
        job?.cancel()
        problem = null
        connecting = device
        job = scope.launch {
            val sent = withContext(Dispatchers.IO) {
                runCatching {
                    CastSession(device).use { session ->
                        when (media) {
                            is CastMedia.Link -> session.playLink(media)
                            is CastMedia.YouTube -> session.playYouTube(media)
                        }
                    }
                }.isSuccess
            }
            connecting = null
            if (sent) {
                playing = device
                onPlaying()
            } else {
                problem = "Couldn’t play on ${device.name}."
            }
        }
    }

    fun stop() {
        val device = playing ?: return
        playing = null
        scope.launch {
            val stopped = withContext(Dispatchers.IO) { runCatching { CastSession(device).use { it.stopApp() } }.isSuccess }
            if (!stopped) problem = "Couldn’t stop ${device.name}."
        }
    }

    private companion object {
        const val SERVICE = "_googlecast._tcp"
    }
}

/** One short conversation with a TV. */
private class CastSession(device: TvDevice) : AutoCloseable {
    private val socket: Socket
    private val input: DataInputStream
    private val output: DataOutputStream
    private val deadline = System.currentTimeMillis() + 30_000
    private var request = 1

    init {
        // A TV signs its own certificate, so there is no authority to check it against. This trust is
        // for this one socket on the home network, and carries no passwords or cookies.
        val trust = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }
        val plain = Socket().apply {
            connect(InetSocketAddress(device.host, device.port), 6_000)
            soTimeout = 8_000
        }
        // close() is only reached once this has returned, so a failure here closes the connection itself
        try {
            socket = tls.socketFactory.createSocket(plain, device.host, device.port, true)
            input = DataInputStream(socket.inputStream.buffered())
            output = DataOutputStream(socket.outputStream.buffered())
            say(RECEIVER_ID, CONNECTION, JSONObject().put("type", "CONNECT"))
        } catch (e: Exception) {
            runCatching { plain.close() }
            throw e
        }
    }

    override fun close() {
        runCatching { socket.close() }
    }

    private fun say(to: String, namespace: String, json: JSONObject) =
        CastWire.write(output, CastMessage(SENDER_ID, to, namespace, json.toString()))

    private fun ask(to: String, namespace: String, json: JSONObject) = say(to, namespace, json.put("requestId", request++))

    /** Waits for the TV to say something [pick] wants, answering its pings on the way. */
    private fun <T> await(pick: (CastMessage, JSONObject) -> T?): T {
        while (System.currentTimeMillis() < deadline) {
            val message = CastWire.read(input)
            val json = runCatching { JSONObject(message.payload) }.getOrNull() ?: continue
            when (json.optString("type")) {
                "PING" -> say(message.source, HEARTBEAT, JSONObject().put("type", "PONG"))
                "LAUNCH_ERROR", "LOAD_FAILED", "LOAD_CANCELLED", "INVALID_REQUEST" -> throw IOException(json.optString("type"))
                else -> pick(message, json)?.let { return it }
            }
        }
        throw IOException("The TV did not answer")
    }

    private fun running(status: JSONObject, appId: String): JSONObject? {
        val apps = status.optJSONObject("status")?.optJSONArray("applications") ?: return null
        return (0 until apps.length()).map { apps.getJSONObject(it) }.firstOrNull { it.optString("appId") == appId }
    }

    /** Starts an app on the TV and opens a channel to it, giving back its address there. */
    private fun launch(appId: String): String {
        ask(RECEIVER_ID, RECEIVER, JSONObject().put("type", "LAUNCH").put("appId", appId))
        val transport = await { _, json ->
            if (json.optString("type") == "RECEIVER_STATUS") running(json, appId)?.optString("transportId")?.ifEmpty { null } else null
        }
        say(transport, CONNECTION, JSONObject().put("type", "CONNECT"))
        return transport
    }

    fun playLink(media: CastMedia.Link) {
        val player = launch(PLAYER_APP)
        val item = JSONObject().put("contentId", media.url).put("contentType", media.type).put("streamType", "BUFFERED")
        ask(player, MEDIA, JSONObject().put("type", "LOAD").put("media", item).put("autoplay", true).put("currentTime", media.startAt.toDouble()))
        await { _, json ->
            val states = json.optJSONArray("status")
            if (json.optString("type") == "MEDIA_STATUS" && states != null && states.length() > 0) {
                val state = states.getJSONObject(0)
                if (state.optString("idleReason") == "ERROR") throw IOException("The TV could not play it")
                if (state.optString("playerState") in listOf("PLAYING", "BUFFERING", "PAUSED")) true else null
            } else null
        }
    }

    /** YouTube takes no link: its app on the TV is told the video through YouTube's own remote control. */
    fun playYouTube(media: CastMedia.YouTube) {
        val app = launch(YOUTUBE_APP)
        ask(app, YOUTUBE, JSONObject().put("type", "getMdxSessionStatus"))
        val screen = await { message, json ->
            if (message.namespace == YOUTUBE && json.optString("type") == "mdxSessionStatus") {
                json.optJSONObject("data")?.optString("screenId")?.ifEmpty { null }
            } else null
        }
        YouTubeRemote.play(screen, media.id, media.startAt)
    }

    fun stopApp() {
        ask(RECEIVER_ID, RECEIVER, JSONObject().put("type", "GET_STATUS"))
        val session = await { _, json ->
            if (json.optString("type") != "RECEIVER_STATUS") null
            else (running(json, YOUTUBE_APP) ?: running(json, PLAYER_APP))?.optString("sessionId") ?: ""
        }
        if (session.isNotEmpty()) ask(RECEIVER_ID, RECEIVER, JSONObject().put("type", "STOP").put("sessionId", session))
    }

    private companion object {
        const val SENDER_ID = "sender-0"
        const val RECEIVER_ID = "receiver-0"
        const val CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
        const val HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
        const val RECEIVER = "urn:x-cast:com.google.cast.receiver"
        const val MEDIA = "urn:x-cast:com.google.cast.media"
        const val YOUTUBE = "urn:x-cast:com.google.youtube.mdx"
        const val PLAYER_APP = "CC1AD845"
        const val YOUTUBE_APP = "233637DE"
    }
}

/** YouTube's "watch on TV" service, which its own phone apps use. It is not a published API. */
private object YouTubeRemote {
    private const val LOUNGE = "https://www.youtube.com/api/lounge/"

    fun play(screenId: String, videoId: String, startAt: Float) {
        val token = JSONObject(post("${LOUNGE}pairing/get_lounge_token_batch", mapOf("screen_ids" to screenId)))
            .getJSONArray("screens").getJSONObject(0).getString("loungeToken")
        val opened = post(
            "${LOUNGE}bc/bind?RID=0&VER=8&CVER=1",
            mapOf(
                "device" to "REMOTE_CONTROL", "id" to "safari-for-android", "name" to "Safari",
                "mdx-version" to "3", "pairing_type" to "cast", "app" to "android-phone-13.14.55"
            ),
            token
        )
        val sid = Regex("\"c\",\"(.*?)\",\"").find(opened)?.groupValues?.get(1) ?: throw IOException("No session")
        val gsession = Regex("\"S\",\"(.*?)\"]").find(opened)?.groupValues?.get(1) ?: throw IOException("No session")
        post(
            "${LOUNGE}bc/bind?SID=$sid&gsessionid=$gsession&RID=1&VER=8&CVER=1",
            mapOf(
                // The command's own name takes two underscores, its details one
                "count" to "1", "req0__sc" to "setPlaylist", "req0_videoId" to videoId,
                "req0_currentTime" to startAt.toInt().toString(), "req0_currentIndex" to "-1",
                "req0_audioOnly" to "false", "req0_listId" to ""
            ),
            token
        )
    }

    private fun post(address: String, form: Map<String, String>, loungeToken: String? = null): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.setRequestProperty("Origin", "https://www.youtube.com")
            if (loungeToken != null) connection.setRequestProperty("X-YouTube-LoungeId-Token", loungeToken)
            val body = form.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode != 200) throw IOException("YouTube answered ${connection.responseCode}")
            connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
    }
}
