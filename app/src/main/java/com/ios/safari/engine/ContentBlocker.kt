package com.ios.safari.engine

data class BlockDecision(
    val matchedDomain: String,
    val category: String // "ad", "tracker", "annoyance"
)

/**
 * Full-strength built-in Ad, Popup, Crypto-Miner, Cookie-Banner & Tracker Blocker
 * powering Safari 27.3's Privacy & Ad Blocker Report.
 */
object ContentBlocker {

    /** EasyList and EasyPrivacy, once loaded. The built-in lists below cover the moments before. */
    @Volatile var adFilters: FilterEngine? = null
        private set
    @Volatile var privacyFilters: FilterEngine? = null
        private set
    private var loading = false

    /** Parses the bundled filter lists off the main thread. */
    @Synchronized
    fun load(context: android.content.Context) {
        if (loading) return
        loading = true
        val app = context.applicationContext
        Thread({
            fun read(tag: String, vararg names: String) = runCatching {
                FilterEngine().also { engine ->
                    fun open(name: String) =
                        (FilterUpdater.fresh(app, name)?.inputStream() ?: app.assets.open("filters/$name")).bufferedReader()
                    names.forEach { name -> open(name).useLines { engine.withdraw(it) } }
                    names.forEach { name -> open(name).useLines { engine.load(it, tag) } }
                }
            }.getOrNull()
            // EasyList with uBlock's own and Brave's rules, as Brave's shields combine them
            adFilters = read("ad", "easylist.txt", "ublock.txt")
            privacyFilters = read("tracker", "easyprivacy.txt")
            FilterUpdater.update(app)
        }, "filter-lists").apply { priority = Thread.NORM_PRIORITY - 1 }.start()
    }

    private val adDomains: Set<String> = hashSetOf(
        "doubleclick.net", "googleadservices.com", "googlesyndication.com",
        "googletagservices.com", "pagead2.googlesyndication.com", "adservice.google.com",
        "tpc.googlesyndication.com", "securepubads.g.doubleclick.net", "cm.g.doubleclick.net",
        "ads-api.twitter.com", "static.ads-twitter.com", "ads.tiktok.com",
        "px.ads.linkedin.com", "ads.yahoo.com", "adnxs.com", "adsrvr.org",
        "criteo.com", "criteo.net", "taboola.com", "cdn.taboola.com",
        "outbrain.com", "widgets.outbrain.com", "pubmatic.com", "rubiconproject.com",
        "openx.net", "casalemedia.com", "advertising.com", "moatads.com",
        "adform.net", "amazon-adsystem.com", "aax.amazon-adsystem.com", "serving-sys.com",
        "smartadserver.com", "sharethrough.com", "yieldmo.com", "indexww.com",
        "bidswitch.net", "mathtag.com", "media.net", "revcontent.com", "mgid.com",
        "zemanta.com", "teads.tv", "spotxchange.com", "33across.com", "triplelift.com",
        "sovrn.com", "lijit.com", "adcolony.com", "unityads.unity3d.com", "vungle.com",
        "applovin.com", "ironsrc.com", "chartboost.com", "popads.net", "popcash.net",
        "propellerads.com", "exoclick.com", "juicyads.com", "trafficjunky.net",
        "adsterra.com", "hilltopads.com", "clickadu.com", "adcash.com",
        "buysellads.com", "carbonads.net", "ethicalads.io", "inmobi.com",
        "smaato.net", "mopub.com", "flashtalking.com", "mediamath.com",
        "adroll.com", "undertone.com", "gumgum.com", "kargo.com", "nativo.com",
        "connatix.com", "primis.tech", "aniview.com", "yieldlove.com", "snigelweb.com",
        "ezoic.net", "adthrive.com", "mediavine.com", "raptive.com",
        "coinhive.com", "coin-hive.com", "cryptoloot.pro", "jsecoin.com",
        "ads.youtube.com", "s.youtube.com", "ad.doubleclick.net", "an.facebook.com",
        "adsystem.com", "admob.com", "adclick.g.doubleclick.net", "adsafeprotected.com",
        "doubleverify.com", "lijit.com", "turn.com", "contextweb.com", "exponential.com",
        "bidvertiser.com", "revjet.com", "adblade.com", "dianomi.com", "lockerdome.com"
    )

    private val trackerDomains: Set<String> = hashSetOf(
        "googletagmanager.com", "google-analytics.com", "ssl.google-analytics.com",
        "analytics.google.com", "connect.facebook.net", "pixel.facebook.com",
        "graph.facebook.com", "analytics.twitter.com", "analytics.tiktok.com",
        "ct.pinterest.com", "log.pinterest.com", "snap.licdn.com", "tr.snapchat.com",
        "sc-static.net", "bat.bing.com", "analytics.yahoo.com", "quantserve.com",
        "scorecardresearch.com", "sb.scorecardresearch.com", "rlcdn.com", "bluekai.com",
        "demdex.net", "omtrdc.net", "krxd.net", "lotame.com", "crwdcntrl.net",
        "agkn.com", "tapad.com", "exelator.com", "eyeota.net", "hotjar.com",
        "static.hotjar.com", "script.hotjar.com", "mixpanel.com", "api.mixpanel.com",
        "cdn.mxpnl.com", "amplitude.com", "api.amplitude.com", "segment.io",
        "api.segment.io", "cdn.segment.com", "fullstory.com", "edge.fullstory.com",
        "rs.fullstory.com", "mouseflow.com", "crazyegg.com", "clarity.ms",
        "heapanalytics.com", "kissmetrics.com", "newrelic.com", "js-agent.newrelic.com",
        "nr-data.net", "bugsnag.com", "sentry.io", "appsflyer.com", "adjust.com",
        "branch.io", "kochava.com", "flurry.com", "chartbeat.com", "static.chartbeat.com",
        "ping.chartbeat.net", "parsely.com", "optimizely.com", "log.optimizely.com",
        "braze.com", "onesignal.com", "intercom.io", "imrworldwide.com",
        "nielsen.com", "comscore.com", "tiqcdn.com", "ensighten.com",
        "everesttech.net", "quantcount.com", "pixel.wp.com", "stats.wp.com",
        "pendo.io", "logrocket.io", "datadoghq.com", "snowplowanalytics.com",
        "matomo.org", "plausible.io", "mc.yandex.ru", "metrica.yandex.com",
        "stats.g.doubleclick.net", "fingerprintjs.com", "fpjs.io", "iovation.com",
        "threatmetrix.com", "bkrtx.com", "uidapi.com", "id5-sync.com", "pubcid.org"
    )

    private val annoyanceDomains: Set<String> = hashSetOf(
        "trustarc.com", "onetrust.com", "cdn.cookielaw.org", "cookiebot.com",
        "consent.cookiebot.com", "quantcast.mgr.consensu.org", "privacy-center.org",
        "cmp.inmobi.com", "consentmanager.net", "usercentrics.eu", "didomi.io",
        "osano.com", "iubenda.com", "termly.io", "civiccomputing.com"
    )

    /** Social sites' own ad and pixel servers. They share the site's domain, so they are checked first. */
    private val socialAdHosts: Set<String> = hashSetOf(
        "alb.reddit.com", "pixel-config.reddit.com", "events.reddit.com", "events.redditmedia.com",
        "ads-api.x.com", "ads-api.twitter.com", "static.ads-twitter.com", "ads-twitter.com",
        "px.ads.linkedin.com", "ads.linkedin.com", "analytics.tiktok.com", "ads.tiktok.com",
        "an.facebook.com", "pixel.facebook.com", "trk.pinterest.com", "q.quora.com"
    )

    private val adPathKeywords = listOf(
        "/pagead/", "/adserver/", "/ads.js", "/adunit/", "/prebid",
        "/gpt.js", "/popunder", "/banners/", "/sponsored/", "/ad_banner",
        "/show_ads", "/doubleclick", "adsbygoogle"
    )

    private val trackerPathKeywords = listOf(
        "/pixel.gif", "/tracking.js", "/fbevents.js", "/analytics.js",
        "/gtag/js", "/collect?v=", "/beacon.js"
    )

    private val multiPartTlds = setOf(
        "co.uk", "org.uk", "gov.uk", "ac.uk", "co.in", "net.in", "org.in", "gov.in", "ac.in", "com.au", "net.au", "org.au",
        "co.jp", "co.kr", "co.nz", "co.za", "co.id", "co.il", "co.th", "com.br", "com.cn", "com.mx", "com.ar", "com.tr",
        "com.sg", "com.hk", "com.tw", "com.pk", "com.bd", "com.ng", "com.ph", "com.my", "com.vn", "com.sa", "com.eg",
        "com.ua", "com.co", "github.io"
    )

    fun extractRootDomain(host: String): String {
        val clean = host.lowercase().trim().removePrefix("www.")
        val parts = clean.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2 || parts.all { p -> p.all(Char::isDigit) }) return clean
        val lastTwo = "${parts[parts.size - 2]}.${parts.last()}"
        return if (lastTwo in multiPartTlds && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    /**
     * Checks whether a subresource request should be blocked, returning domain + category.
     */
    fun inspectRequest(
        requestUrl: String,
        pageHost: String,
        blockAds: Boolean,
        preventCrossSite: Boolean,
        blockCookieBanners: Boolean = false,
        allowlistedDomains: Set<String> = emptySet(),
        customBlockedDomains: Set<String> = emptySet(),
        accept: String = ""
    ): BlockDecision? {
        if (!blockAds && !preventCrossSite && !blockCookieBanners && customBlockedDomains.isEmpty()) return null
        val pageRoot = extractRootDomain(pageHost)
        if (pageRoot.isNotBlank() && allowlistedDomains.any { extractRootDomain(it) == pageRoot }) {
            return null
        }

        val reqHost = extractHost(requestUrl)?.removePrefix("www.") ?: return null
        val reqRoot = extractRootDomain(reqHost)

        // A site's check that a person is browsing: stopped, the site shows a CAPTCHA or nothing at all
        if (isBotCheck(reqHost, requestUrl) && findMatch(reqHost, customBlockedDomains) == null) return null

        val third = pageRoot.isNotBlank() && reqRoot != pageRoot
        val type = FilterEngine.guessType(requestUrl, accept)
        // The filter lists also carry rules for a site's own ad paths, so they see first-party requests
        if (blockAds) {
            adFilters?.match(requestUrl, pageHost, type, third)?.let { return BlockDecision(reqRoot, it) }
        }
        if (preventCrossSite) {
            privacyFilters?.match(requestUrl, pageHost, type, third)?.let { return BlockDecision(reqRoot, it) }
        }

        if (blockAds) {
            findMatch(reqHost, socialAdHosts)?.let { return BlockDecision(it, "ad") }
        }

        // Custom user blocklist (always wins)
        if (customBlockedDomains.isNotEmpty()) {
            findMatch(reqHost, customBlockedDomains)?.let {
                return BlockDecision(it, "ad")
            }
        }

        // Never block first-party resources with the broad built-in lists
        if (pageRoot.isNotBlank() && reqRoot == pageRoot) return null

        if (blockAds) {
            findMatch(reqHost, adDomains)?.let { return BlockDecision(it, "ad") }
        }
        if (preventCrossSite) {
            findMatch(reqHost, trackerDomains)?.let { return BlockDecision(it, "tracker") }
        }
        if (blockCookieBanners) {
            findMatch(reqHost, annoyanceDomains)?.let { return BlockDecision(it, "annoyance") }
        }

        val lowerUrl = requestUrl.lowercase()
        if (blockAds && adPathKeywords.any { lowerUrl.contains(it) }) {
            return BlockDecision(reqRoot, "ad")
        }
        if (preventCrossSite && trackerPathKeywords.any { lowerUrl.contains(it) }) {
            return BlockDecision(reqRoot, "tracker")
        }
        return null
    }

    private val botCheckHosts: Set<String> = hashSetOf("challenges.cloudflare.com", "datadome.co", "captcha-delivery.com")
    // Cloudflare and Akamai serve theirs from the site's own address
    private val botCheckPaths = listOf("/cdn-cgi/challenge-platform/", "/akam/")

    private fun isBotCheck(host: String, url: String): Boolean {
        if (findMatch(host, botCheckHosts) != null) return true
        val path = url.substringBefore('?').substringBefore('#')
        return botCheckPaths.any { path.contains(it) }
    }

    /** Backward-compatible helper returning only the matched tracker/ad domain. */
    fun matchTracker(requestUrl: String, pageHost: String, blockAds: Boolean, preventCrossSite: Boolean): String? =
        inspectRequest(requestUrl, pageHost, blockAds, preventCrossSite)?.matchedDomain

    private fun findMatch(lowerHost: String, domainSet: Set<String>): String? {
        var current = lowerHost
        while (current.contains('.')) {
            if (current in domainSet) return current
            val nextDot = current.indexOf('.')
            if (nextDot < 0 || nextDot + 1 >= current.length) break
            current = current.substring(nextDot + 1)
        }
        return null
    }

    fun extractHost(url: String): String? {
        return try {
            val uri = java.net.URI(url)
            uri.host?.lowercase()
        } catch (_: Exception) {
            val noScheme = url.substringAfter("://", "")
            val authority = noScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            authority.substringBefore(':').lowercase().ifBlank { null }
        }
    }
}
