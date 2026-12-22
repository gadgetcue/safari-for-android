package com.ios.safari

import android.Manifest
import android.webkit.PermissionRequest
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.SafariStore
import com.ios.safari.data.TabItem
import com.ios.safari.engine.DownloadSnapshot
import com.ios.safari.engine.DownloadTracker
import com.ios.safari.engine.SitePermissions
import com.ios.safari.util.BrowserUtils
import com.ios.safari.util.SpeechChunker
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserStateTests {

    private fun download(id: Long, status: String = "downloading") =
        DownloadItem(id = "d$id", fileName = "f$id", url = "https://e.com/$id", systemDownloadId = id, status = status)

    @Test
    fun downloads_followSystemProgressAndCompletion() {
        val items = listOf(download(1), download(2))
        val merged = DownloadTracker.merge(
            items, setOf(1L, 2L),
            mapOf(
                1L to DownloadSnapshot("completed", 100, 100, "/sdcard/Download/f1-1"),
                2L to DownloadSnapshot("downloading", 40, -1)
            )
        )
        assertEquals("completed", merged[0].status)
        assertEquals("/sdcard/Download/f1-1", merged[0].localPath)
        assertEquals(100L, merged[0].sizeBytes)
        assertEquals("downloading", merged[1].status)
        assertEquals(40L, merged[1].downloadedBytes)
    }

    @Test
    fun downloads_droppedBySystemFailButOthersAreUntouched() {
        val items = listOf(download(1), download(2, "completed"), download(3))
        val merged = DownloadTracker.merge(items, setOf(1L), emptyMap())
        assertEquals(listOf("failed", "completed", "downloading"), merged.map { it.status })
    }

    @Test
    fun downloads_describeEachState() {
        assertEquals("1 KB of 2 KB", BrowserUtils.describeDownload(download(1).copy(downloadedBytes = 1024, sizeBytes = 2048)))
        assertEquals("0 B downloaded", BrowserUtils.describeDownload(download(1)))
        assertEquals("Failed • Tap to try again", BrowserUtils.describeDownload(download(1, "failed")))
    }

    @Test
    fun privateTabs_areNeverPersisted() {
        val normal = TabItem(id = "n", url = "https://a.com")
        val secret = TabItem(id = "p", url = "https://secret.com", isPrivate = true, groupId = TabItem.PRIVATE_GROUP_ID)
        val saved = SafariStore.withoutPrivateTabs(
            PersistedSafariState(tabs = listOf(normal, secret), activeTabId = "p", isPrivateMode = true)
        )
        assertEquals(listOf(normal), saved.tabs)
        assertEquals("n", saved.activeTabId)
        assertFalse(saved.isPrivateMode)
    }

    @Test
    fun sitePermissions_grantOnlyWhatTheUserAndSystemAllowed() {
        val wanted = SitePermissions.supported(
            arrayOf(
                PermissionRequest.RESOURCE_VIDEO_CAPTURE,
                PermissionRequest.RESOURCE_AUDIO_CAPTURE,
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
            )
        )
        assertEquals(2, wanted.size)
        assertEquals("camera and microphone", SitePermissions.describe(wanted))
        assertArrayEquals(
            arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE),
            SitePermissions.grantable(wanted, setOf(Manifest.permission.RECORD_AUDIO))
        )
    }

    @Test
    fun speech_coversWholeArticleInOrder() {
        val text = (1..400).joinToString(" ") { "Sentence number $it ends here." }
        val chunks = SpeechChunker.split(text)
        assertTrue(chunks.all { it.length <= 600 && it.endsWith(".") })
        assertEquals(text, chunks.joinToString(" "))
    }

    @Test
    fun speech_splitsTextWithoutSpacesOrSentences() {
        assertEquals(listOf(600, 600, 300), SpeechChunker.split("x".repeat(1500)).map { it.length })
        assertTrue(SpeechChunker.split("   ").isEmpty())
    }
}
