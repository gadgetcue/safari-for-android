package com.ios.safari.util

import com.ios.safari.data.QuickSite
import java.net.URLDecoder
import java.net.URLEncoder

/** Quick Website Search: sites learn their way into the address field once they have been searched. */
object QuickSearch {
    private val queryNames = listOf("search_query", "searchterm", "query", "search", "q", "k")
    private val engines = listOf("google.", "duckduckgo.", "bing.", "yahoo.", "ecosia.", "search.brave.")
    const val MAX_SITES = 30

    /** The search a results address stands for, or null when it is not one. */
    fun learn(url: String): QuickSite? {
        if (!url.startsWith("https://")) return null
        val base = url.substringBefore('#').substringBefore('?')
        val query = url.substringBefore('#').substringAfter('?', "")
        val host = base.removePrefix("https://").substringBefore('/').removePrefix("www.").removePrefix("m.")
        if (host.isBlank() || engines.any { host.startsWith(it) || host.contains(".$it") }) return null
        val path = base.removePrefix("https://").substringAfter('/', "")
        val pairs = query.split('&').mapNotNull { part ->
            part.split('=', limit = 2).takeIf { it.size == 2 && it[1].isNotBlank() }?.let { it[0] to it[1] }
        }
        val found = queryNames.firstNotNullOfOrNull { name -> pairs.firstOrNull { it.first.equals(name, true) } } ?: return null
        // A bare ?q= on any page can mean anything; only a page that reads as a search counts
        if (found.first in listOf("q", "k") && !path.contains("search", true) && !path.startsWith("s") && path.isNotEmpty()) return null
        val words = runCatching { URLDecoder.decode(found.second, "UTF-8") }.getOrNull() ?: return null
        if (words.length > 200) return null
        return QuickSite(host, "$base?${found.first}=%s")
    }

    fun remember(sites: List<QuickSite>, site: QuickSite): List<QuickSite> =
        (listOf(site) + sites.filterNot { it.host == site.host }).take(MAX_SITES)

    /** "wikipedia liquid glass" is a search of wikipedia for "liquid glass". */
    fun match(typed: String, sites: List<QuickSite>): Pair<QuickSite, String>? {
        val first = typed.trim().substringBefore(' ', "").lowercase()
        val words = typed.trim().substringAfter(' ', "").trim()
        if (first.length < 3 || words.isEmpty()) return null
        val site = sites.firstOrNull { site ->
            site.host == first || site.host.split('.').dropLast(1).any { it.length > 2 && it.startsWith(first) }
        } ?: return null
        return site to words
    }

    fun url(site: QuickSite, words: String): String =
        site.template.replace("%s", URLEncoder.encode(words, "UTF-8"))
}
