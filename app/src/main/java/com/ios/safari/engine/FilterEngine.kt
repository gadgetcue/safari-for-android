package com.ios.safari.engine

/**
 * A matcher for the EasyList / EasyPrivacy filter format, the lists Brave and uBlock Origin
 * start from. It covers network rules, exceptions, the common options and element hiding.
 * Regular-expression, scriptlet, redirect and procedural rules are skipped.
 */
class FilterEngine {

    enum class Type { DOCUMENT, SUBDOCUMENT, SCRIPT, IMAGE, STYLESHEET, FONT, MEDIA, XHR, OTHER }

    private class Rule(
        val pattern: String,      // lower case, without anchors
        val hostAnchor: Boolean,  // ||
        val startAnchor: Boolean, // |
        val endAnchor: Boolean,   // trailing |
        val types: Int,           // bit mask of Type
        val thirdParty: Boolean?, // null = either
        val include: List<String>,
        val exclude: List<String>,
        val tag: String
    )

    private class Index {
        val byHost = HashMap<String, MutableList<Rule>>()
        val byToken = HashMap<String, MutableList<Rule>>()
        val rest = ArrayList<Rule>()

        fun add(rule: Rule) {
            val host = plainHost(rule)
            if (host != null) {
                byHost.getOrPut(host) { ArrayList(1) }.add(rule)
                return
            }
            val token = bestToken(rule)
            if (token != null) byToken.getOrPut(token) { ArrayList(1) }.add(rule) else rest.add(rule)
        }

        private fun plainHost(r: Rule): String? {
            if (!r.hostAnchor || r.endAnchor) return null
            val h = r.pattern.removeSuffix("^")
            if (h.length == r.pattern.length || h.isEmpty()) return null
            return if (h.all { it.isLetterOrDigit() || it == '.' || it == '-' }) h else null
        }

        // A token can only be used if the URL must contain it as a whole word.
        private fun bestToken(r: Rule): String? {
            val p = r.pattern
            var best: String? = null
            var i = 0
            while (i < p.length) {
                if (!p[i].isLetterOrDigit()) { i++; continue }
                var j = i
                while (j < p.length && p[j].isLetterOrDigit()) j++
                val leftOk = if (i == 0) r.hostAnchor || r.startAnchor else p[i - 1] != '*'
                val rightOk = if (j == p.length) r.endAnchor else p[j] != '*'
                val word = p.substring(i, j)
                if (leftOk && rightOk && word.length >= 3 && word !in COMMON && word.length > (best?.length ?: 0)) best = word
                i = j
            }
            return best
        }
    }

    private val block = Index()
    private val allow = Index()
    private val genericSimple = HashSet<String>()        // ".class" or "#id"
    private val genericComplex = ArrayList<String>()
    private val genericExceptions = HashMap<String, MutableList<String>>() // selector -> domains
    private val domainSelectors = HashMap<String, MutableList<String>>()
    private val domainExceptions = HashMap<String, MutableList<String>>()
    private val noCosmetics = HashSet<String>()

    var ruleCount = 0
        private set

    // We are a mobile Chromium, not Manifest V3 and not uBlock Origin Lite
    private val notForUs = setOf(
        "env_firefox", "env_safari", "env_edge", "env_mv3", "!env_chromium", "!env_mobile",
        "cap_html_filtering", "ext_devbuild", "ext_ubol"
    )

    private val withdrawn = HashSet<String>()

    /**
     * A $badfilter line takes back another rule, usually one that broke a site. They can come after
     * the rule they cancel, so every list is read for them before any is loaded.
     */
    fun withdraw(lines: Sequence<String>) = lines.forEach { raw ->
        val line = raw.trim()
        if (line.contains("badfilter")) withoutBadFilter(line)?.let { withdrawn.add(it) }
    }

    private fun withoutBadFilter(line: String): String? {
        val dollar = line.lastIndexOf('$')
        if (dollar < 0) return null
        val options = line.substring(dollar + 1).split(',')
        if ("badfilter" !in options) return null
        val kept = options.filterNot { it == "badfilter" }
        return line.substring(0, dollar) + if (kept.isEmpty()) "" else "$" + kept.joinToString(",")
    }

    fun load(lines: Sequence<String>, tag: String) {
        // uBlock's lists fence off rules for other browsers with !#if blocks
        val skipping = ArrayList<Boolean>()
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("!#if ")) {
                val condition = line.removePrefix("!#if ").trim()
                skipping.add(condition in notForUs)
                continue
            }
            if (line == "!#else") {
                if (skipping.isNotEmpty()) skipping[skipping.lastIndex] = !skipping.last()
                continue
            }
            if (line == "!#endif") {
                skipping.removeLastOrNull()
                continue
            }
            if (true in skipping) continue
            if (line.isEmpty() || line[0] == '!' || line[0] == '[') continue
            if (line in withdrawn || parseCosmetic(line)) continue
            parseNetwork(line, tag)
        }
    }

    private fun parseCosmetic(line: String): Boolean {
        val hide = line.indexOf("##")
        val show = line.indexOf("#@#")
        if (hide < 0 && show < 0) {
            return line.contains("#?#") || line.contains("#$#") || line.contains("#@?#")
        }
        val isException = show >= 0
        val at = if (isException) show else hide
        val domains = line.substring(0, at).split(',').filter { it.isNotBlank() }
        val selector = line.substring(at + if (isException) 3 else 2)
        if (selector.isEmpty() || selector.startsWith("+js") || selector.startsWith("^") ||
            selector.contains(":-abp-") || selector.contains(":has-text") || selector.contains('{') || selector.contains('}')
        ) return true
        ruleCount++
        if (isException) {
            if (domains.isEmpty()) genericSimple.remove(selector)
            else domains.forEach { domainExceptions.getOrPut(it) { ArrayList(1) }.add(selector) }
            return true
        }
        val positive = domains.filterNot { it.startsWith('~') }
        if (positive.isEmpty()) {
            domains.forEach { genericExceptions.getOrPut(selector) { ArrayList(1) }.add(it.drop(1)) }
            if (isSimple(selector)) genericSimple.add(selector) else genericComplex.add(selector)
        } else {
            positive.forEach { domainSelectors.getOrPut(it) { ArrayList(1) }.add(selector) }
        }
        return true
    }

    private fun isSimple(s: String) = s.length > 1 && (s[0] == '.' || s[0] == '#') &&
        s.drop(1).all { it.isLetterOrDigit() || it == '-' || it == '_' }

    private fun parseNetwork(line: String, tag: String) {
        var text = line
        val isAllow = text.startsWith("@@")
        if (isAllow) text = text.drop(2)

        var options = ""
        val dollar = text.lastIndexOf('$')
        if (dollar >= 0 && !text.endsWith("/")) {
            options = text.substring(dollar + 1)
            text = text.substring(0, dollar)
        }
        if (text.length > 1 && text.startsWith("/") && text.endsWith("/")) return // regular expression

        var included = 0
        var excluded = 0
        var thirdParty: Boolean? = null
        var include: List<String> = emptyList()
        var exclude: List<String> = emptyList()
        var hidingException = false
        var documentException = false
        if (options.isNotEmpty()) {
            for (o in options.lowercase().split(',')) {
                val not = o.startsWith('~')
                val name = o.removePrefix("~")
                val type = TYPE_OPTIONS[name]
                when {
                    type != null -> if (not) excluded = excluded or bit(type) else included = included or bit(type)
                    name == "third-party" || name == "3p" -> thirdParty = !not
                    name == "first-party" || name == "1p" -> thirdParty = not
                    name.startsWith("domain=") || name.startsWith("from=") -> {
                        val all = name.substringAfter('=').split('|')
                        include = all.filterNot { it.startsWith('~') }
                        exclude = all.filter { it.startsWith('~') }.map { it.drop(1) }
                    }
                    isAllow && (name == "elemhide" || name == "generichide" || name == "ehide" || name == "ghide") -> hidingException = true
                    isAllow && (name == "document" || name == "doc") -> documentException = true
                    name == "important" || name == "match-case" -> Unit
                    name == "all" -> included = included or ALL_SUBRESOURCES
                    // Brave and uBlock swap in a stand-in here; blocking the request is the part that matters
                    !isAllow && (name.startsWith("redirect=") || name == "empty" || name == "mp4") -> Unit
                    else -> return // popup, csp, redirect, removeparam and other things we don't do
                }
            }
        }

        var pattern = text.lowercase()
        val hostAnchor = pattern.startsWith("||")
        if (hostAnchor) pattern = pattern.drop(2)
        val startAnchor = !hostAnchor && pattern.startsWith("|")
        if (startAnchor) pattern = pattern.drop(1)
        val endAnchor = pattern.endsWith("|")
        if (endAnchor) pattern = pattern.dropLast(1)
        pattern = pattern.trim('*')

        if (hidingException || documentException) {
            if (hostAnchor) noCosmetics.add(pattern.removeSuffix("^").substringBefore('/'))
            return
        }
        // Too broad to be safe without a domain or type restriction
        if (pattern.length < 3 && include.isEmpty()) return

        val types = (if (included != 0) included else ALL_SUBRESOURCES) and excluded.inv()
        if (types == 0) return
        ruleCount++
        (if (isAllow) allow else block).add(
            Rule(pattern, hostAnchor, startAnchor, endAnchor, types, thirdParty, include, exclude, tag)
        )
    }

    /** Returns the list tag ("ad", "tracker") of the rule that blocks this request, or null. */
    fun match(url: String, pageHost: String, type: Type, isThirdParty: Boolean): String? {
        val lower = url.lowercase()
        val hit = find(block, lower, pageHost, type, isThirdParty) ?: return null
        return if (find(allow, lower, pageHost, type, isThirdParty) != null) null else hit.tag
    }

    private fun find(index: Index, url: String, pageHost: String, type: Type, third: Boolean): Rule? {
        val hostStart = url.indexOf("://").let { if (it < 0) 0 else it + 3 }
        var hostEnd = hostStart
        while (hostEnd < url.length && url[hostEnd] != '/' && url[hostEnd] != '?' && url[hostEnd] != ':') hostEnd++
        fun ok(r: Rule) = r.types and bit(type) != 0 &&
            (r.thirdParty == null || r.thirdParty == third) &&
            (r.include.isEmpty() || r.include.any { isSubdomain(pageHost, it) }) &&
            r.exclude.none { isSubdomain(pageHost, it) }

        var host = url.substring(hostStart, hostEnd)
        while (host.isNotEmpty()) {
            index.byHost[host]?.firstOrNull { ok(it) }?.let { return it }
            host = host.substringAfter('.', "")
        }
        var i = 0
        while (i < url.length) {
            if (!url[i].isLetterOrDigit()) { i++; continue }
            var j = i
            while (j < url.length && url[j].isLetterOrDigit()) j++
            if (j - i >= 3) {
                index.byToken[url.substring(i, j)]?.firstOrNull { ok(it) && matches(it, url, hostStart, hostEnd) }?.let { return it }
            }
            i = j
        }
        return index.rest.firstOrNull { ok(it) && matches(it, url, hostStart, hostEnd) }
    }

    private fun matches(r: Rule, url: String, hostStart: Int, hostEnd: Int): Boolean {
        val p = r.pattern
        if (r.startAnchor) return glob(p, 0, url, 0, r.endAnchor)
        if (r.hostAnchor) {
            var at = hostStart
            while (at < hostEnd) {
                if ((at == hostStart || url[at - 1] == '.') && glob(p, 0, url, at, r.endAnchor)) return true
                at++
            }
            return false
        }
        for (at in 0..url.length) if (glob(p, 0, url, at, r.endAnchor)) return true
        return false
    }

    private fun glob(p: String, pi: Int, url: String, ui: Int, toEnd: Boolean): Boolean {
        var i = pi
        var u = ui
        while (i < p.length) {
            val c = p[i]
            if (c == '*') {
                for (next in u..url.length) if (glob(p, i + 1, url, next, toEnd)) return true
                return false
            }
            if (c == '^') {
                if (u == url.length) { i++; continue }
                val d = url[u]
                if (d.isLetterOrDigit() || d == '_' || d == '-' || d == '.' || d == '%') return false
            } else if (u >= url.length || url[u] != c) return false
            i++
            u++
        }
        return !toEnd || u == url.length
    }

    private fun cosmeticsOff(host: String) = chain(host).any { it in noCosmetics }

    /** Selectors to hide on every load of a page on [host]. */
    fun pageSelectors(host: String): List<String> {
        if (cosmeticsOff(host)) return emptyList()
        val excluded = chain(host).flatMap { domainExceptions[it].orEmpty() }.toHashSet()
        val own = chain(host).flatMap { domainSelectors[it].orEmpty() }
        val generic = genericComplex.filter { allowedOn(it, host) }
        return (own + generic).filterNot { it in excluded }
    }

    /** Of the classes and ids a page actually uses (".a", "#b"), those that a generic rule hides. */
    fun genericMatches(host: String, names: Collection<String>): List<String> {
        if (cosmeticsOff(host)) return emptyList()
        val excluded = chain(host).flatMap { domainExceptions[it].orEmpty() }.toHashSet()
        return names.filter { it in genericSimple && it !in excluded && allowedOn(it, host) }
    }

    private fun allowedOn(selector: String, host: String) =
        genericExceptions[selector]?.none { isSubdomain(host, it) } ?: true

    private fun chain(host: String): List<String> =
        generateSequence(host.lowercase()) { it.substringAfter('.', "").ifEmpty { null } }.toList()

    private fun isSubdomain(host: String, domain: String): Boolean {
        // "google.*" is that name under any country's ending
        if (domain.endsWith(".*")) {
            val name = domain.dropLast(1)
            val at = if (host.startsWith(name)) 0 else host.indexOf(".$name").let { if (it < 0) return false else it + 1 }
            val ending = host.substring(at + name.length)
            return ending.length in 2..3 || (ending.length in 5..6 && ending[ending.length - 3] == '.')
        }
        return host == domain || (host.length > domain.length && host.endsWith(domain) && host[host.length - domain.length - 1] == '.')
    }

    companion object {
        private fun bit(t: Type) = 1 shl t.ordinal
        private val ALL_SUBRESOURCES = Type.values().filter { it != Type.DOCUMENT }.fold(0) { acc, t -> acc or bit(t) }
        private val COMMON = hashSetOf("http", "https", "www", "com", "net", "org")
        private val TYPE_OPTIONS = mapOf(
            "script" to Type.SCRIPT, "image" to Type.IMAGE, "stylesheet" to Type.STYLESHEET, "css" to Type.STYLESHEET,
            "font" to Type.FONT, "media" to Type.MEDIA, "xmlhttprequest" to Type.XHR, "xhr" to Type.XHR,
            "subdocument" to Type.SUBDOCUMENT, "frame" to Type.SUBDOCUMENT, "other" to Type.OTHER,
            "ping" to Type.OTHER, "websocket" to Type.OTHER, "object" to Type.OTHER
        )

        /** WebView doesn't say what a request is for, so work it out from its headers and path. */
        fun guessType(url: String, accept: String): Type {
            val path = url.substringBefore('?').substringBefore('#').lowercase()
            val ext = path.substringAfterLast('/').substringAfterLast('.', "")
            return when {
                ext == "js" || ext == "mjs" -> Type.SCRIPT
                ext == "css" || accept.startsWith("text/css") -> Type.STYLESHEET
                ext in setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "avif", "ico") || accept.startsWith("image/") -> Type.IMAGE
                ext in setOf("woff", "woff2", "ttf", "otf") -> Type.FONT
                ext in setOf("mp4", "webm", "m3u8", "mp3", "m4a", "ts") -> Type.MEDIA
                accept.startsWith("text/html") -> Type.SUBDOCUMENT
                accept.contains("json") -> Type.XHR
                ext == "" || ext == "json" -> Type.XHR
                else -> Type.OTHER
            }
        }
    }
}
