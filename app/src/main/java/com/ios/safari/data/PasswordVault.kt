package com.ios.safari.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class SavedPassword(
    val id: String = UUID.randomUUID().toString(),
    val host: String,
    val username: String,
    val password: String,
    val changedAt: Long = System.currentTimeMillis()
)

@Serializable
data class VaultContents(
    val passwords: List<SavedPassword> = emptyList(),
    // Sites where "Never for This Website" was chosen
    val neverHosts: List<String> = emptyList()
)

/** The rules, kept apart from the storage so they can be tested. */
object PasswordRules {
    fun site(host: String) = host.lowercase().removePrefix("www.")

    /** Only an exact site match: a password is never offered to a look-alike or a sibling subdomain. */
    fun forHost(all: List<SavedPassword>, host: String) = all.filter { site(it.host) == site(host) }

    fun save(all: List<SavedPassword>, host: String, username: String, password: String): List<SavedPassword> {
        val known = forHost(all, host).firstOrNull { it.username == username }
        return if (known == null) all + SavedPassword(host = site(host), username = username, password = password)
        else all.map { if (it.id == known.id) it.copy(password = password, changedAt = System.currentTimeMillis()) else it }
    }

    /** Three groups of six, the shape Safari suggests. Look-alike characters are left out. */
    fun strongPassword(random: SecureRandom = SecureRandom()): String {
        val lower = "abcdefghijkmnopqrstuvwxyz"
        val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val digits = "23456789"
        val chars = CharArray(18) { lower[random.nextInt(lower.length)] }
        val places = (0 until 18).shuffled(random)
        chars[places[0]] = upper[random.nextInt(upper.length)]
        chars[places[1]] = digits[random.nextInt(digits.length)]
        return String(chars).chunked(6).joinToString("-")
    }
}

/** Passwords in one file, sealed with a key that never leaves the phone's Keystore. */
class PasswordVault(context: Context) {
    private val file = File(context.filesDir, "passwords.bin")
    private val json = Json { ignoreUnknownKeys = true }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    /** Null means the file is there but cannot be opened; it must then not be written over. */
    fun read(): VaultContents? {
        if (!file.exists()) return VaultContents()
        return runCatching {
            val bytes = file.readBytes()
            val cipher = Cipher.getInstance(MODE)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
            json.decodeFromString<VaultContents>(cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString())
        }.getOrNull()
    }

    fun write(contents: VaultContents): Boolean = runCatching {
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(json.encodeToString(contents).encodeToByteArray())
        val next = File(file.path + ".tmp")
        next.writeBytes(sealed)
        check(next.renameTo(file))
    }.isSuccess

    private companion object {
        const val ALIAS = "safari_passwords"
        const val MODE = "AES/GCM/NoPadding"
    }
}
