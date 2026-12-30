package com.ios.safari

import com.ios.safari.engine.EnginePack
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class EnginePackTests {
    @Test fun findsLinksInAZip() {
        // Made with `zip -y`: a file, and a link to it
        val zip = File.createTempFile("links", ".zip").apply { deleteOnExit() }
        zip.writeBytes(java.util.Base64.getDecoder().decode(javaClass.getResource("/links.zip.b64")!!.readText().trim()))
        assertEquals(setOf("lib.so"), EnginePack.links(zip))
    }

    @Test fun partsAreCompleteAndFingerprinted() {
        assertEquals(6, EnginePack.parts.size)
        assertEquals(List(6) { 64 }, EnginePack.parts.map { it.sha256.length })
    }
}
