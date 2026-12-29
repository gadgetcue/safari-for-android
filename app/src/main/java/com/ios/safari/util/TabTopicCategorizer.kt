package com.ios.safari.util

import com.ios.safari.data.TabItem

/**
 * Automatic tab categorization powering iOS 27's "Organize Tabs by Topic" feature.
 */
object TabTopicCategorizer {

    private val topicRules: List<Pair<String, List<String>>> = listOf(
        "Shopping" to listOf("amazon", "flipkart", "myntra", "ebay", "etsy", "apple.com/shop", "walmart", "shopify", "bestbuy", "target", "ajio", "meesho"),
        "Video & Media" to listOf("youtube", "youtu.be", "netflix", "twitch", "spotify", "music.apple", "primevideo", "hotstar", "vimeo", "soundcloud", "disney"),
        "Social" to listOf("twitter", "//x.com", ".x.com", "instagram", "facebook", "reddit", "threads", "linkedin", "tiktok", "mastodon", "bluesky", "pinterest", "discord"),
        "Tech & Dev" to listOf("github", "gitlab", "stackoverflow", "developer.apple", "developer.android", "medium", "dev.to", "hackernews", "ycombinator", "vercel", "openai", "google.dev"),
        "News" to listOf("bbc", "cnn", "nytimes", "theverge", "techcrunch", "macrumors", "appleinsider", "cnet", "reuters", "thehindu", "ndtv", "guardian", "bloomberg", "news"),
        "Reference" to listOf("wikipedia", "wikimedia", "britannica", "archive.org", "docs.", "dictionary", "arxiv", "scholar", "mdn"),
        "Travel" to listOf("maps", "booking", "airbnb", "uber", "expedia", "tripadvisor", "makemytrip", "irctc", "flight", "hotels"),
        "Productivity" to listOf("icloud", "gmail", "mail", "notion", "figma", "drive.google", "docs.google", "slack", "linear", "calendar", "trello")
    )

    fun categorize(tab: TabItem): String {
        if (tab.isStartPage) return "Start Pages"
        val haystack = "${tab.url} ${tab.title}".lowercase()
        for ((topic, keywords) in topicRules) {
            if (keywords.any { haystack.contains(it) }) return topic
        }
        return "General"
    }

    fun groupByTopic(tabs: List<TabItem>): Map<String, List<TabItem>> {
        return tabs.groupBy { categorize(it) }
    }
}
