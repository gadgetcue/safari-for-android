package com.ios.safari.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** A site the person added to the Home Screen. The picture is fetched again when it is re-added. */
@Serializable
data class BackupWebApp(val title: String, val url: String, val asWebApp: Boolean)

@Serializable
data class BackupData(
    val format: Int = BackupFile.FORMAT,
    val appVersion: String = "",
    val createdAt: Long = 0L,
    val state: PersistedSafariState,
    val webApps: List<BackupWebApp> = emptyList(),
    val appIcon: String = "",
    val widgetFrosted: Boolean = true,
    val widgetSpots: Map<String, String> = emptyMap(),
    // These two are only written to a backup that has a password
    val passwords: VaultContents? = null,
    val vpnConfig: String? = null
)

/** A backup and the pictures that go with it (wallpapers), by file name. */
class Backup(val data: BackupData, val pictures: Map<String, ByteArray> = emptyMap())

/**
 * The backup file: a zip of backup.json and the pictures. With a password the whole zip is
 * sealed with AES-GCM under a key stretched from it, so it can be moved to another phone.
 */
object BackupFile {
    const val FORMAT = 1
    const val EXTENSION = "safaribackup"
    const val WIDGET_PICTURE = "widget_wallpaper.jpg"
    const val MAX_BYTES = 64 * 1024 * 1024

    private const val DATA = "backup.json"
    private val SEALED = "SAFBAK1\n".toByteArray()
    private const val SALT = 16
    private const val IV = 12
    private const val ROUNDS = 210_000
    private val picture = Regex("""wallpaper_\d+\.jpg|widget_wallpaper\.jpg""")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        // A choice this version does not know falls back to the default instead of failing
        coerceInputValues = true
    }

    class WrongPassword : Exception()
    class NotABackup : Exception()
    class TooNew : Exception()

    fun isSealed(bytes: ByteArray) =
        bytes.size > SEALED.size && bytes.copyOf(SEALED.size).contentEquals(SEALED)

    fun write(backup: Backup, password: String = ""): ByteArray {
        // Passwords and the VPN key never go into a file anyone can open
        val data = if (password.isEmpty()) backup.data.copy(passwords = null, vpnConfig = null) else backup.data
        val zipped = ByteArrayOutputStream()
        ZipOutputStream(zipped).use { zip ->
            fun add(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            add(DATA, json.encodeToString(data).toByteArray())
            backup.pictures.filterKeys { picture.matches(it) }.forEach { (name, bytes) -> add(name, bytes) }
        }
        if (password.isEmpty()) return zipped.toByteArray()
        val random = SecureRandom()
        val salt = ByteArray(SALT).also(random::nextBytes)
        val iv = ByteArray(IV).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, iv)
        return SEALED + salt + iv + cipher.doFinal(zipped.toByteArray())
    }

    fun read(bytes: ByteArray, password: String = ""): Backup {
        val zipped = if (isSealed(bytes)) {
            val start = SEALED.size + SALT + IV
            if (bytes.size <= start) throw NotABackup()
            val salt = bytes.copyOfRange(SEALED.size, SEALED.size + SALT)
            val iv = bytes.copyOfRange(SEALED.size + SALT, start)
            try {
                cipher(Cipher.DECRYPT_MODE, password, salt, iv).doFinal(bytes, start, bytes.size - start)
            } catch (_: GeneralSecurityException) {
                throw WrongPassword()
            }
        } else bytes

        var data: BackupData? = null
        val pictures = HashMap<String, ByteArray>()
        var room = MAX_BYTES
        try {
            ZipInputStream(ByteArrayInputStream(zipped)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    // Only known names are read, so a file cannot name its way out of the app's folder
                    if (entry.name != DATA && !picture.matches(entry.name)) continue
                    val content = readUpTo(zip, room)
                    room -= content.size
                    if (entry.name == DATA) data = json.decodeFromString<BackupData>(content.decodeToString())
                    else pictures[entry.name] = content
                }
            }
        } catch (_: Exception) {
            throw NotABackup()
        }
        val found = data ?: throw NotABackup()
        if (found.format > FORMAT) throw TooNew()
        return Backup(found, pictures)
    }

    /** Reads a whole stream, refusing one larger than [limit]. */
    fun readUpTo(input: InputStream, limit: Int = MAX_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > limit) throw NotABackup()
            out.write(buffer, 0, n)
        }
    }

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, ROUNDS, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        }
    }

    /** What a restore keeps of the backup and of this phone. */
    fun restoredState(backup: PersistedSafariState, current: PersistedSafariState): PersistedSafariState =
        SafariStore.withoutPrivateTabs(backup).copy(
            // Downloaded files are not in a backup, so this phone's own list stays
            downloads = current.downloads,
            // A backup from before the welcome screens must not bring them back
            settings = backup.settings.copy(onboardingDone = current.settings.onboardingDone)
        )

    /** Saved passwords are added to the ones here, never replacing the whole list. */
    fun mergedPasswords(current: VaultContents, backup: VaultContents): VaultContents {
        var all = current.passwords
        backup.passwords.forEach { all = PasswordRules.save(all, it.host, it.username, it.password) }
        return VaultContents(
            all,
            (current.neverHosts + backup.neverHosts).distinct(),
            contact = if (current.contact.isEmpty) backup.contact else current.contact,
            cards = (current.cards + backup.cards).distinctBy { it.number }
        )
    }
}
