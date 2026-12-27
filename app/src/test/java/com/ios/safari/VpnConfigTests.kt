package com.ios.safari

import com.ios.safari.engine.VpnConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VpnConfigTests {
    // Made-up keys, in the shape of a file Proton hands out
    private val file = """
        [Interface]
        # Key for test
        PrivateKey = yAnz5TF+lXXJte14tji3zlMNq+hd2rYUIgJBgB3fBmk=
        Address = 10.2.0.2/32
        DNS = 10.2.0.1

        [Peer]
        # NL-FREE#1
        PublicKey = xTIBA5rboUvnH4htodjb6e697QjLERt1NAB4mZqp8Dg=
        AllowedIPs = 0.0.0.0/0, ::/0
        Endpoint = 192.0.2.10:51820
    """.trimIndent()

    @Test
    fun onlyThisAppGoesThroughTheTunnel() {
        val config = VpnConfig.parse(file, "com.safari.browser")
        assertNotNull(config)
        assertEquals(setOf("com.safari.browser"), config!!.`interface`.includedApplications)
        assertEquals("192.0.2.10", VpnConfig.server(config))
    }

    @Test
    fun appRulesInTheFileAreReplaced() {
        val edited = file.replace("DNS = 10.2.0.1", "DNS = 10.2.0.1\nExcludedApplications = com.other")
        val config = VpnConfig.parse("\uFEFF" + edited.replace("\n", "\r\n"), "com.safari.browser")!!
        assertEquals(setOf("com.safari.browser"), config.`interface`.includedApplications)
        assertEquals(emptySet<String>(), config.`interface`.excludedApplications)
    }

    @Test
    fun otherFilesAreRefused() {
        assertNull(VpnConfig.parse("", "a"))
        assertNull(VpnConfig.parse("<html></html>", "a"))
        assertNull(VpnConfig.parse(file.replace("0.0.0.0/0, ::/0", "10.0.0.0/8"), "a"))
        assertNull(VpnConfig.parse(file.replace("Endpoint = 192.0.2.10:51820", ""), "a"))
    }
}
