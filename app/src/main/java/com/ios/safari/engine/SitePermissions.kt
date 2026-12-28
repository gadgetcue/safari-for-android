package com.ios.safari.engine

import android.Manifest
import android.webkit.PermissionRequest

/** Maps what a website asks for to the Android permission the app needs before it can say yes. */
object SitePermissions {

    /**
     * A page asking to play licensed (DRM) video or music. Android needs no permission for it, and
     * Safari and Chrome allow it without asking.
     */
    fun protectedMedia(resources: Array<String>): Array<String> =
        resources.filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }.toTypedArray()

    /**
     * Services that stream protected media. Told it is an iPhone, such a site asks for Apple's
     * FairPlay, which Android doesn't have, so these are told the browser's real name.
     */
    private val streamingSites = listOf(
        "spotify.com", "netflix.com", "primevideo.com", "hotstar.com", "jiocinema.com", "sonyliv.com",
        "zee5.com", "disneyplus.com", "hulu.com", "max.com", "paramountplus.com", "peacocktv.com",
        "crunchyroll.com", "tidal.com", "deezer.com"
    )

    fun isStreamingSite(host: String): Boolean = streamingSites.any { host == it || host.endsWith(".$it") }

    /** The supported part of a page's request, as web resource to Android permission. */
    fun supported(resources: Array<String>): Map<String, String> = buildMap {
        resources.forEach {
            when (it) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> put(it, Manifest.permission.CAMERA)
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> put(it, Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun describe(wanted: Map<String, String>): String {
        val camera = Manifest.permission.CAMERA in wanted.values
        val microphone = Manifest.permission.RECORD_AUDIO in wanted.values
        return when {
            camera && microphone -> "camera and microphone"
            camera -> "camera"
            else -> "microphone"
        }
    }

    fun grantable(wanted: Map<String, String>, granted: Set<String>): Array<String> =
        wanted.filterValues { it in granted }.keys.toTypedArray()
}
