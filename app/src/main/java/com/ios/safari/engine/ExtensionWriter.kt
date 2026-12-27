package com.ios.safari.engine

import android.content.Context
import com.ios.safari.data.UserScript
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.json.JSONObject

/** "Describe Extension": asks Claude, with the person's own API key, to write a page script. */
object ExtensionWriter {

    // Kept outside the saved browser state so the key is never part of a backup
    private fun keyFile(context: Context) = File(context.noBackupFilesDir, "claude_api_key")

    fun apiKey(context: Context): String = runCatching { keyFile(context).readText().trim() }.getOrDefault("")

    fun setApiKey(context: Context, key: String) {
        if (key.isBlank()) keyFile(context).delete() else keyFile(context).writeText(key.trim())
    }

    private const val SYSTEM = "You write small browser extensions that run as content scripts in a mobile WebView. " +
        "Answer with one JSON object and nothing else, with the string fields \"name\" (a few words), " +
        "\"match\" (the host it applies to, such as wikipedia.org, or * for every site), \"css\" and \"js\". " +
        "Use an empty string for css or js when not needed. The script must not send page data anywhere, " +
        "load remote code, or read passwords, cookies or payment fields."

    /** Blocking; call off the main thread. Throws with a message fit to show. */
    fun write(context: Context, description: String, pageHost: String): UserScript {
        val key = apiKey(context)
        require(key.isNotBlank()) { "Add your Claude API key first" }
        return parse(readReply(send(key, requestBody(description, pageHost))), description)
    }

    internal fun requestBody(description: String, pageHost: String): String = buildJsonObject {
        put("model", "claude-opus-5-6")
        put("max_tokens", 16000)
        put("system", SYSTEM)
        // Lets the server answer with another Claude model instead of declining outright
        put("fallbacks", "default")
        putJsonArray("messages") {
            addJsonObject {
                put("role", "user")
                put("content", "The current site is ${pageHost.ifBlank { "unknown" }}. The extension should: $description")
            }
        }
    }.toString()

    /** The text of a finished reply. */
    internal fun readReply(body: String): String {
        val reply = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull()
        checkNotNull(reply) { "Claude's reply was not an extension. Try again" }
        val stop = (reply["stop_reason"] as? JsonPrimitive)?.contentOrNull
        check(stop != "refusal") { "Claude declined to write that extension" }
        check(stop != "max_tokens") { "The extension came out too long. Try a smaller one" }
        return buildString {
            (reply["content"] as? JsonArray)?.forEach { element ->
                val block = element as? JsonObject ?: return@forEach
                if ((block["type"] as? JsonPrimitive)?.contentOrNull == "text") {
                    append((block["text"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                }
            }
        }
    }

    internal fun errorMessage(status: Int): String = when (status) {
        401 -> "That API key was not accepted"
        429 -> "Too many requests. Try again in a minute"
        else -> "Claude returned error $status"
    }

    private fun send(key: String, body: String): String {
        var attempt = 0
        while (true) {
            val connection: HttpURLConnection
            val status: Int
            try {
                connection = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 30_000
                // A long extension takes minutes to write and nothing arrives until it is done
                connection.readTimeout = 600_000
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.setRequestProperty("x-api-key", key)
                connection.setRequestProperty("anthropic-version", "2026-10-21")
                connection.setRequestProperty("anthropic-beta", "server-side-fallback-2026-07-01")
                connection.outputStream.use { it.write(body.toByteArray()) }
                status = connection.responseCode
            } catch (e: IOException) {
                throw IllegalStateException("Couldn't reach Claude. Check your connection")
            }
            if (status == 200) {
                return try {
                    connection.inputStream.use { it.readBytes().decodeToString() }
                } catch (e: IOException) {
                    throw IllegalStateException("Couldn't reach Claude. Check your connection")
                } finally {
                    connection.disconnect()
                }
            }
            connection.disconnect()
            // Busy or briefly broken servers get two more tries
            val retry = status == 408 || status == 409 || status == 429 || status >= 500
            if (!retry || attempt >= 2) throw IllegalStateException(errorMessage(status))
            val wait = connection.getHeaderField("retry-after")?.toLongOrNull()?.coerceIn(1, 30)
            Thread.sleep(1000 * (wait ?: (1L shl attempt)))
            attempt++
        }
    }

    fun parse(reply: String, description: String): UserScript {
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        check(start >= 0 && end > start) { "Claude's reply was not an extension. Try again" }
        val json = JSONObject(reply.substring(start, end + 1))
        return UserScript(
            name = json.optString("name").ifBlank { description.take(40) },
            match = json.optString("match").ifBlank { "*" },
            css = json.optString("css"),
            js = json.optString("js"),
            enabled = false
        )
    }
}
