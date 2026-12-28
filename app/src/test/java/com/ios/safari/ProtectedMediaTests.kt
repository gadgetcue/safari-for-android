package com.ios.safari

import android.webkit.PermissionRequest
import com.ios.safari.engine.SitePermissions
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectedMediaTests {
    @Test fun onlyTheProtectedMediaPartOfARequestIsTaken() {
        val drm = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
        assertArrayEquals(arrayOf(drm), SitePermissions.protectedMedia(arrayOf(PermissionRequest.RESOURCE_MIDI_SYSEX, drm)))
        assertEquals(0, SitePermissions.protectedMedia(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE)).size)
    }

    @Test fun streamingSitesAreKnownByTheirOwnAddressOnly() {
        assertEquals(true, SitePermissions.isStreamingSite("open.spotify.com"))
        assertEquals(true, SitePermissions.isStreamingSite("netflix.com"))
        assertEquals(false, SitePermissions.isStreamingSite("notspotify.com"))
        assertEquals(false, SitePermissions.isStreamingSite("example.com"))
    }
}
