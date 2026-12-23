package com.ios.safari.engine

import android.content.Context
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import com.ios.safari.data.UserScript
import java.io.File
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
        val client = AnthropicOkHttpClient.builder().apiKey(key).build()
        try {
            val params = MessageCreateParams.builder()
                .model("claude-opus-5-6")
                .maxTokens(16000L)
                .system(SYSTEM)
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .addUserMessage("The current site is ${pageHost.ifBlank { "unknown" }}. The extension should: $description")
                .build()
            val response = client.beta().messages().create(params)
            val stop = response.stopReason().orElse(null)
            check(stop != BetaStopReason.REFUSAL) { "Claude declined to write that extension" }
            check(stop != BetaStopReason.MAX_TOKENS) { "The extension came out too long. Try a smaller one" }
            val text = buildString { response.content().forEach { block -> block.text().ifPresent { append(it.text()) } } }
            return parse(text, description)
        } catch (e: UnauthorizedException) {
            throw IllegalStateException("That API key was not accepted")
        } catch (e: RateLimitException) {
            throw IllegalStateException("Too many requests. Try again in a minute")
        } catch (e: AnthropicServiceException) {
            throw IllegalStateException("Claude returned error ${e.statusCode()}")
        } catch (e: com.anthropic.errors.AnthropicIoException) {
            throw IllegalStateException("Couldn't reach Claude. Check your connection")
        } finally {
            client.close()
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
