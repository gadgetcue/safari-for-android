package com.ios.safari

import com.ios.safari.data.Backup
import com.ios.safari.data.BackupData
import com.ios.safari.data.BackupFile
import com.ios.safari.data.BackupWebApp
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SavedPassword
import com.ios.safari.data.SearchEngine
import com.ios.safari.data.TabItem
import com.ios.safari.data.VaultContents
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTests {
    private val state = PersistedSafariState(
        settings = SafariSettings(searchEngine = SearchEngine.BRAVE, tabBarPosition = "top"),
        bookmarks = listOf(BookmarkItem(title = "A", url = "https://a.com"))
    )
    private val backup = Backup(
        BackupData(
            state = state,
            webApps = listOf(BackupWebApp("Mail", "https://mail.example", true)),
            passwords = VaultContents(listOf(SavedPassword(host = "a.com", username = "me", password = "s3cret"))),
            vpnConfig = "PrivateKey = abc"
        ),
        mapOf("wallpaper_12.jpg" to byteArrayOf(1, 2, 3))
    )

    @Test fun aBackupWithoutAPasswordLeavesOutSecrets() {
        val bytes = BackupFile.write(backup)
        assertFalse(BackupFile.isSealed(bytes))
        val read = BackupFile.read(bytes)
        assertEquals(state, read.data.state)
        assertEquals(backup.data.webApps, read.data.webApps)
        assertNull(read.data.passwords)
        assertNull(read.data.vpnConfig)
        assertArrayEquals(byteArrayOf(1, 2, 3), read.pictures["wallpaper_12.jpg"])
    }

    @Test fun aPasswordSealsEverything() {
        val bytes = BackupFile.write(backup, "open sesame")
        assertTrue(BackupFile.isSealed(bytes))
        assertFalse(bytes.decodeToString().contains("s3cret"))
        assertEquals(backup.data, BackupFile.read(bytes, "open sesame").data)
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(bytes, "guess") }
    }

    @Test fun otherFilesAreRefused() {
        assertThrows(BackupFile.NotABackup::class.java) { BackupFile.read("hello".toByteArray()) }
        assertThrows(BackupFile.NotABackup::class.java) { BackupFile.read(zip("notes.txt" to "x")) }
    }

    @Test fun aNewerFormatIsNotGuessedAt() {
        val newer = BackupFile.write(Backup(BackupData(format = 2, state = state)))
        assertThrows(BackupFile.TooNew::class.java) { BackupFile.read(newer) }
    }

    @Test fun onlyKnownPictureNamesAreRead() {
        val data = """{"state":{}}"""
        val read = BackupFile.read(zip("backup.json" to data, "../safari_state_v1.json" to "x", "passwords.bin" to "x"))
        assertTrue(read.pictures.isEmpty())
    }

    @Test fun restoringDropsPrivateTabsAndKeepsThisPhonesDownloads() {
        val here = PersistedSafariState(downloads = listOf(DownloadItem(fileName = "f", url = "u")))
        val saved = state.copy(tabs = listOf(TabItem(id = "p", isPrivate = true), TabItem(id = "n")), activeTabId = "p")
        val restored = BackupFile.restoredState(saved, here)
        assertEquals(listOf("n"), restored.tabs.map { it.id })
        assertEquals("n", restored.activeTabId)
        assertEquals(here.downloads, restored.downloads)
    }

    @Test fun passwordsAreAddedNotReplaced() {
        val here = VaultContents(listOf(SavedPassword(host = "b.com", username = "me", password = "keep")))
        val merged = BackupFile.mergedPasswords(here, backup.data.passwords!!)
        assertEquals(listOf("b.com", "a.com"), merged.passwords.map { it.host })
    }

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
