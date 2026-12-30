package com.ios.safari.util

import com.ios.safari.data.TabItem

/** The list the landscape sidebar shows: the open tabs, with those of one site gathered under a heading. */
object SidebarTabs {
    /** How many tabs of one site it takes before they are gathered. */
    const val GROUP_FROM = 3

    sealed interface Entry {
        val key: String
    }

    data class Page(val tab: TabItem, val site: String? = null) : Entry {
        override val key: String get() = tab.id
    }

    data class Site(val site: String, val tabs: List<TabItem>, val expanded: Boolean) : Entry {
        override val key: String get() = "site:$site"
    }

    /**
     * A site's heading stands where its first tab was. It is closed until tapped, except around the open tab;
     * [chosen] holds what the person last did with a heading, which wins.
     */
    fun entries(tabs: List<TabItem>, activeId: String, chosen: Map<String, Boolean>): List<Entry> {
        val bySite = tabs.filter { !it.isStartPage && !it.isPinned }.groupBy { site(it.url) }
            .filter { (site, pages) -> site.isNotEmpty() && pages.size >= GROUP_FROM }
        val grouped = bySite.values.flatten().mapTo(HashSet()) { it.id }
        val placed = HashSet<String>()
        return buildList {
            tabs.forEach { tab ->
                if (tab.id !in grouped) add(Page(tab))
                else {
                    val site = site(tab.url)
                    if (placed.add(site)) {
                        val pages = bySite.getValue(site)
                        val expanded = chosen[site] ?: pages.any { it.id == activeId }
                        add(Site(site, pages, expanded))
                        if (expanded) pages.forEach { add(Page(it, site)) }
                    }
                }
            }
        }
    }

    /** Where the highlight sits: on the open tab, or on its site's heading while that is closed. */
    fun highlighted(entries: List<Entry>, activeId: String): Int {
        val row = entries.indexOfFirst { it is Page && it.tab.id == activeId }
        return if (row >= 0) row else entries.indexOfFirst { it is Site && it.tabs.any { tab -> tab.id == activeId } }
    }

    private fun site(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
            .removePrefix("www.").removePrefix("m.").lowercase()
}
