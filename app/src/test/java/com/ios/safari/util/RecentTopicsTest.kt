package com.ios.safari.util

import com.ios.safari.data.HistoryItem
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentTopicsTest {
    private val now = 1_000_000_000_000L
    private fun visit(url: String, ago: Long) = HistoryItem(title = url, url = url, visitedAt = now - ago)

    @Test
    fun groupsVisitsBySiteNewestFirstAndLeavesOutHiddenAndOldOnes() {
        val history = listOf(
            visit("https://www.github.com/a", 3000),
            visit("https://m.youtube.com/watch?v=1", 1000),
            visit("https://github.com/b", 2000),
            visit("https://hidden.com/", 10),
            visit("https://old.com/", 30L * 24 * 60 * 60 * 1000),
        )
        val topics = RecentTopics.from(history, listOf("site:hidden.com"), now)
        assertEquals(listOf("youtube.com", "github.com"), topics.map { it.group.name })
        assertEquals(listOf("https://github.com/b", "https://www.github.com/a"), topics[1].pages.map { it.url })
    }
}
