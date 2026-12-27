package com.ios.safari.util

import com.ios.safari.data.HistoryItem
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem

/**
 * Recently Viewed on the Start Page: the pages in history gathered by site, newest first. It comes from history
 * and not from the open tabs, so a page stays there after its tab is closed.
 */
object RecentTopics {
    private const val KEPT_MILLIS = 14 * 24 * 60 * 60 * 1000L

    data class Topic(val group: TabGroup, val pages: List<TabItem>)

    fun from(history: List<HistoryItem>, hidden: List<String>, now: Long = System.currentTimeMillis()): List<Topic> =
        history.asSequence()
            .filter { now - it.visitedAt < KEPT_MILLIS && it.url.startsWith("http") }
            .sortedByDescending { it.visitedAt }
            .groupBy { site(it.url) }
            .filter { (site, _) -> site.isNotEmpty() && "site:$site" !in hidden }
            .entries.take(8)
            .map { (site, visits) ->
                Topic(
                    TabGroup(id = "site:$site", name = site),
                    visits.distinctBy { it.url }.map { TabItem(id = it.id, url = it.url, title = it.title, lastAccessed = it.visitedAt) }
                )
            }

    private fun site(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
            .removePrefix("www.").removePrefix("m.").lowercase()
}
