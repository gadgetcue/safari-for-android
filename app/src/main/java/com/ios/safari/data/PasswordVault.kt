package com.ios.safari.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.util.UUID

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
    val neverHosts: List<String> = emptyList(),
    val contact: ContactInfo = ContactInfo(),
    val cards: List<SavedCard> = emptyList()
)

/** The person's own details, for filling forms. */
@Serializable
data class ContactInfo(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val region: String = "",
    val postalCode: String = "",
    val country: String = ""
) {
    val isEmpty get() = this == ContactInfo()
}

/** A payment card. The security code is never kept. */
@Serializable
data class SavedCard(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val number: String,
    val expiryMonth: Int,
    val expiryYear: Int
) {
    val lastFour get() = number.takeLast(4)

    companion object {
        /** The check digit every real card number carries, so a mistyped one is not saved. */
        fun isValidNumber(number: String): Boolean {
            if (number.length !in 12..19 || !number.all(Char::isDigit)) return false
            return number.reversed().mapIndexed { i, c ->
                val d = c - '0'
                if (i % 2 == 0) d else if (d > 4) d * 2 - 9 else d * 2
            }.sum() % 10 == 0
        }
    }
}

/** The rules, kept apart from the storage so they can be tested. */
object PasswordRules {
    fun site(host: String) = host.lowercase().removePrefix("www.")

    /** The site in an address as typed, which may have a scheme, a port or a path. */
    fun hostOf(typed: String): String {
        val authority = typed.trim().substringAfter("://")
            .substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
        // An IPv6 address keeps its colons, which are inside brackets
        val host = if (authority.startsWith("[")) authority.substringBefore(']') + "]" else authority.substringBefore(':')
        return site(host)
    }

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
    private val sealed = SealedFile(File(context.filesDir, "passwords.bin"), "safari_passwords")
    private val json = Json { ignoreUnknownKeys = true }

    /** Null means the file is there but cannot be opened; it must then not be written over. */
    fun read(): VaultContents? {
        if (!sealed.exists) return VaultContents()
        val text = sealed.read() ?: return null
        return runCatching { json.decodeFromString<VaultContents>(text) }.getOrNull()
    }

    fun write(contents: VaultContents): Boolean = sealed.write(json.encodeToString(contents))
}
