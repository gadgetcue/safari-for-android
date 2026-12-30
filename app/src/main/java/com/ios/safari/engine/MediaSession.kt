package com.ios.safari.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.URL

/** What the download sheet is showing for one page. */
class MediaSession(private val context: Context) {
    enum class Step { NEEDS_TOOLS, GETTING_TOOLS, LOOKING, CHOOSING, PROBLEM }

    var url = ""
        private set
    var isPrivate = false
        private set
    private var ordinary = false
    var step by mutableStateOf(Step.LOOKING)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var info by mutableStateOf<MediaInfo?>(null)
        private set
    var picture by mutableStateOf<Bitmap?>(null)
        private set
    var problem by mutableStateOf("")
        private set

    private val main = Handler(Looper.getMainLooper())
    private var run: MediaEngine.Run? = null

    /** Counts the pages asked about, so a late answer for an earlier one is dropped. */
    private var asked = 0
    private var installing = false

    fun open(url: String, isPrivate: Boolean, otherProfile: Boolean = false) {
        run?.kill()
        this.url = url
        this.isPrivate = isPrivate
        ordinary = !isPrivate && !otherProfile
        asked++
        info = null
        picture = null
        when {
            !MediaEngine.supported -> fail("Downloading from web pages needs a 64-bit phone.")
            installing -> step = Step.GETTING_TOOLS
            !EnginePack.installed(context) -> step = Step.NEEDS_TOOLS
            else -> look()
        }
    }

    /** Fetches the tools. It carries on if the sheet is closed. */
    fun getTools() {
        if (installing) return
        installing = true
        step = Step.GETTING_TOOLS
        progress = 0f
        Thread {
            var shown = 0f
            val result = runCatching {
                EnginePack.install(context) { done, total ->
                    val now = (done.toFloat() / total).coerceIn(0f, 1f)
                    if (now - shown >= 0.01f) {
                        shown = now
                        main.post { progress = now }
                    }
                }
            }
            main.post {
                installing = false
                if (result.isSuccess) look() else fail("Couldn't get the tools. Check your connection and try again.")
            }
        }.start()
    }

    fun retry() = open(url, isPrivate, otherProfile = !isPrivate && !ordinary)

    private fun look() {
        step = Step.LOOKING
        val request = asked
        val address = url
        Thread {
            val result = runCatching {
                val started = MediaEngine.start(context, address, listOf("--dump-single-json"), ordinary)
                main.post { if (request == asked) run = started else started.kill() }
                MediaFormats.parse(started.await())
            }
            main.post {
                if (request != asked) return@post
                val found = result.getOrNull()
                when {
                    found == null -> fail(reason(result.exceptionOrNull()?.message.orEmpty()))
                    found.protected -> fail("This video is copy protected, so it can't be downloaded.")
                    found.video.isEmpty() && found.audio.isEmpty() -> fail("There's nothing to download on this page.")
                    else -> {
                        info = found
                        step = Step.CHOOSING
                        loadPicture(found.thumbnail, request)
                    }
                }
            }
        }.start()
    }

    private fun loadPicture(address: String, request: Int) {
        if (!address.startsWith("https://")) return
        Thread {
            val bitmap = runCatching {
                URL(address).openStream().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
            }.getOrNull()
            main.post { if (request == asked) picture = bitmap }
        }.start()
    }

    private fun fail(message: String) {
        problem = message
        step = Step.PROBLEM
    }

    private fun reason(output: String): String {
        val error = MediaPages.errorLine(output)
        return when {
            "Unsupported URL" in error -> "There's nothing to download on this page."
            "DRM" in error -> "This video is copy protected, so it can't be downloaded."
            "not a bot" in error -> "YouTube wants to check you're not a bot. Play the video here for a moment, then try again."
            "Sign in" in error || "login" in error.lowercase() -> "This video needs you to sign in, which downloads can't do."
            else -> "Couldn't read this page. Try again."
        }
    }
}
