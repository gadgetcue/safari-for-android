package com.ios.safari.util

import com.ios.safari.data.TabItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SidebarTabsTest {
    private fun tab(id: String, url: String) = TabItem(id = id, url = url, title = id)
    private val tabs = listOf(
        tab("apple", "https://www.apple.com/"),
        tab("a", "https://blog.example/1"),
        tab("wiki", "https://en.wikipedia.org/x"),
        tab("b", "https://blog.example/2"),
        tab("c", "https://www.blog.example/3")
    )

    private fun keys(entries: List<SidebarTabs.Entry>) = entries.map { it.key }

    @Test
    fun threeTabsOfOneSiteGatherWhereTheFirstWas() {
        val entries = SidebarTabs.entries(tabs, "apple", emptyMap())
        assertEquals(listOf("apple", "site:blog.example", "wiki"), keys(entries))
        assertEquals(0, SidebarTabs.highlighted(entries, "apple"))
    }

    @Test
    fun theGroupOfTheOpenTabIsOpenUntilClosed() {
        val open = SidebarTabs.entries(tabs, "b", emptyMap())
        assertEquals(listOf("apple", "site:blog.example", "a", "b", "c", "wiki"), keys(open))
        assertEquals(3, SidebarTabs.highlighted(open, "b"))
        val closed = SidebarTabs.entries(tabs, "b", mapOf("blog.example" to false))
        assertEquals(1, SidebarTabs.highlighted(closed, "b"))
    }

    @Test
    fun twoTabsStaySeparate() {
        val entries = SidebarTabs.entries(tabs.filter { it.id != "c" }, "apple", emptyMap())
        assertTrue(entries.all { it is SidebarTabs.Page })
    }
}
