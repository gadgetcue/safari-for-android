package com.ios.safari

import com.ios.safari.data.SearchEngine
import com.ios.safari.engine.ContentBlocker
import com.ios.safari.util.BrowserUtils
import com.ios.safari.util.FileTypes
import org.junit.Assert.assertEquals
import org.junit.Test

class BugFixTests {
    private fun resolve(input: String) = BrowserUtils.resolveInputToUrl(input, SearchEngine.GOOGLE, true)

    @Test
    fun homeNetworkAddressesStayOnHttp() {
        assertEquals("http://192.168.1.1/admin", resolve("192.168.1.1/admin"))
        assertEquals("http://10.0.0.2:8080", resolve("http://10.0.0.2:8080"))
        assertEquals("http://localhost:3000", resolve("localhost:3000"))
        assertEquals("https://8.8.8.8", resolve("8.8.8.8"))
        // A page address that merely mentions localhost is still upgraded
        assertEquals("https://example.com/?back=localhost", resolve("http://example.com/?back=localhost"))
    }

    @Test
    fun addressWithQueryButNoPathIsAnAddress() {
        assertEquals("https://example.com?page=2", resolve("example.com?page=2"))
    }

    @Test
    fun countrySitesAreNotOneSite() {
        assertEquals("shop.co.nz", ContentBlocker.extractRootDomain("www.shop.co.nz"))
        assertEquals("192.168.1.1", ContentBlocker.extractRootDomain("192.168.1.1"))
    }

    @Test
    fun acceptListBecomesPickerTypes() {
        val known = { ext: String -> mapOf("pdf" to "application/pdf", "png" to "image/png")[ext] }
        assertEquals(listOf("application/pdf", "image/png"), FileTypes.accepted(arrayOf(".pdf,.PNG"), known))
        assertEquals(listOf("image/*"), FileTypes.accepted(arrayOf("image/*"), known))
        assertEquals(emptyList<String>(), FileTypes.accepted(arrayOf(".pdf", ".xyz"), known))
        assertEquals(emptyList<String>(), FileTypes.accepted(arrayOf(""), known))
    }
}
