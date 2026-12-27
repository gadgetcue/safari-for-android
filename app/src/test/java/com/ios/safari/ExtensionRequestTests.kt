package com.ios.safari

import com.ios.safari.engine.ExtensionWriter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionRequestTests {

    @Test
    fun requestCarriesModelFallbackAndDescription() {
        val body = Json.parseToJsonElement(ExtensionWriter.requestBody("hide \"ads\"\n", "")).jsonObject
        assertEquals("claude-opus-5-6", body.getValue("model").jsonPrimitive.content)
        assertEquals("default", body.getValue("fallbacks").jsonPrimitive.content)
        val content = body.getValue("messages").jsonArray[0].jsonObject.getValue("content").jsonPrimitive.content
        assertTrue(content.startsWith("The current site is unknown."))
        assertTrue(content.endsWith("hide \"ads\"\n"))
    }

    @Test
    fun replyKeepsOnlyTextBlocks() {
        val reply = """{"stop_reason":"end_turn","content":[{"type":"thinking","thinking":"x"},{"type":"text","text":"{\"a\":"},{"type":"text","text":"1}"}]}"""
        assertEquals("{\"a\":1}", ExtensionWriter.readReply(reply))
    }

    @Test(expected = IllegalStateException::class)
    fun refusalIsReported() {
        ExtensionWriter.readReply("""{"stop_reason":"refusal","content":[]}""")
    }

    @Test
    fun errorsReadAsBefore() {
        assertEquals("That API key was not accepted", ExtensionWriter.errorMessage(401))
        assertEquals("Claude returned error 500", ExtensionWriter.errorMessage(500))
    }
}
