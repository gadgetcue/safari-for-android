package com.ios.safari.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Import and Export: the plain files every browser understands (a bookmarks page, a passwords table
 * and a history list), zipped together as Safari's export is.
 */
object SafariExchange {
    const val BOOKMARKS = "Bookmarks.html"
    const val HISTORY = "History.json"
    const val PASSWORDS = "Passwords.csv"
    private const val MAX_ENTRY = 16 * 1024 * 1024
    private const val READING = "Reading List"

    data class Imported(
        val bookmarks: List<Pair<String, BookmarkItem>> = emptyList(),
        val readingList: List<ReadingListItem> = emptyList(),
        val history: List<HistoryItem> = emptyList(),
        val passwords: List<SavedPassword> = emptyList()
    ) {
        val isEmpty get() = bookmarks.isEmpty() && readingList.isEmpty() && history.isEmpty() && passwords.isEmpty()
        operator fun plus(o: Imported) = Imported(bookmarks + o.bookmarks, readingList + o.readingList, history + o.history, passwords + o.passwords)
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&#39;", "'").replace("&amp;", "&")

    fun bookmarksHtml(state: PersistedSafariState): String = buildString {
        append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
        append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
        fun folder(name: String, links: List<Pair<String, String>>) {
            if (links.isEmpty()) return
            append("<DT><H3>").append(escape(name)).append("</H3>\n<DL><p>\n")
            links.forEach { (title, url) -> append("<DT><A HREF=\"").append(escape(url)).append("\">").append(escape(title)).append("</A>\n") }
            append("</DL><p>\n")
        }
        state.bookmarkFolders.forEach { f ->
            folder(f.name, state.bookmarks.filter { it.folderId == f.id }.map { it.title to it.url })
        }
        folder(READING, state.readingList.map { it.title to it.url })
        append("</DL><p>\n")
    }

    private val piece = Regex("(?is)<h3[^>]*>(.*?)</h3>|<a\\s[^>]*?href\\s*=\\s*\"([^\"]*)\"[^>]*>(.*?)</a>|(</dl>)")

    /** Reads the bookmarks page any browser exports. Each bookmark comes with its folder's name. */
    fun parseBookmarks(html: String): Imported {
        val folders = ArrayList<String>()
        val bookmarks = ArrayList<Pair<String, BookmarkItem>>()
        val reading = ArrayList<ReadingListItem>()
        piece.findAll(html).forEach { match ->
            val (heading, href, title, end) = match.destructured
            when {
                end.isNotEmpty() -> folders.removeLastOrNull()
                href.isNotEmpty() -> {
                    val url = unescape(href)
                    if (!url.startsWith("http://") && !url.startsWith("https://")) return@forEach
                    val name = unescape(title.replace(Regex("<[^>]*>"), "")).trim().ifBlank { url }
                    val folder = folders.lastOrNull().orEmpty()
                    if (folder.equals(READING, true)) reading += ReadingListItem(title = name, url = url)
                    else bookmarks += folder to BookmarkItem(title = name, url = url)
                }
                else -> folders.add(unescape(heading.replace(Regex("<[^>]*>"), "")).trim())
            }
        }
        return Imported(bookmarks = bookmarks, readingList = reading)
    }

    fun historyJson(history: List<HistoryItem>): String = buildJsonObject {
        put("metadata", buildJsonObject { put("data_type", "history") })
        put("history", buildJsonArray {
            history.forEach { item ->
                add(buildJsonObject {
                    put("url", item.url)
                    put("title", item.title)
                    put("time_usec", item.visitedAt * 1000)
                    put("visit_count", item.visitCount)
                })
            }
        })
    }.toString()

    fun parseHistory(text: String): Imported {
        val list = runCatching { (Json.parseToJsonElement(text) as JsonObject)["history"] as JsonArray }.getOrNull()
            ?: return Imported()
        return Imported(history = list.mapNotNull { element ->
            val o = element as? JsonObject ?: return@mapNotNull null
            fun text(name: String) = runCatching { o[name]?.jsonPrimitive?.content }.getOrNull()
            val url = text("url")?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
            HistoryItem(
                title = text("title")?.ifBlank { null } ?: url,
                url = url,
                visitCount = text("visit_count")?.toIntOrNull() ?: 1,
                visitedAt = text("time_usec")?.toLongOrNull()?.div(1000) ?: System.currentTimeMillis()
            )
        })
    }

    private fun cell(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    fun passwordsCsv(passwords: List<SavedPassword>): String = buildString {
        append("Title,URL,Username,Password\n")
        passwords.forEach { p ->
            append(listOf(p.host, "https://${p.host}/", p.username, p.password).joinToString(",") { cell(it) }).append('\n')
        }
    }

    fun csvRows(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"' && text.getOrNull(i + 1) == '"') { cell.append('"'); i++ }
                else if (c == '"') quoted = false
                else cell.append(c)
            } else when (c) {
                '"' -> quoted = true
                ',' -> { row.add(cell.toString()); cell.clear() }
                '\n', '\r' -> {
                    if (row.isNotEmpty() || cell.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
                    row = ArrayList(); cell.clear()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (row.isNotEmpty() || cell.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows
    }

    /** Safari, Chrome and Firefox name their columns differently; these are the ones they share. */
    fun parsePasswords(text: String): Imported {
        val rows = csvRows(text.removePrefix("\uFEFF"))
        val head = rows.firstOrNull()?.map { it.trim().lowercase() } ?: return Imported()
        val url = head.indexOfFirst { it == "url" || it == "login_uri" }
        val user = head.indexOfFirst { it == "username" || it == "login_username" }
        val secret = head.indexOfFirst { it == "password" || it == "login_password" }
        if (url < 0 || secret < 0) return Imported()
        return Imported(passwords = rows.drop(1).mapNotNull { r ->
            val host = PasswordRules.hostOf(r.getOrElse(url) { "" })
            val password = r.getOrElse(secret) { "" }
            if (host.isBlank() || password.isEmpty()) null
            else SavedPassword(id = UUID.randomUUID().toString(), host = host, username = r.getOrElse(user) { "" }, password = password)
        })
    }

    fun zip(state: PersistedSafariState, passwords: List<SavedPassword>?): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun add(name: String, text: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
            add(BOOKMARKS, bookmarksHtml(state))
            add(HISTORY, historyJson(state.history))
            if (passwords != null) add(PASSWORDS, passwordsCsv(passwords))
        }
        return out.toByteArray()
    }

    private fun one(name: String, text: String): Imported {
        val lower = name.lowercase()
        val start = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when {
            lower.endsWith(".csv") -> parsePasswords(text)
            lower.endsWith(".json") || start.startsWith("{") -> parseHistory(start)
            lower.endsWith(".htm") || lower.endsWith(".html") || start.startsWith("<") -> parseBookmarks(text)
            else -> parsePasswords(text)
        }
    }

    private fun InputStream.readLimited(): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            require(out.size() + n <= MAX_ENTRY) { "Too large" }
            out.write(buffer, 0, n)
        }
    }

    /** Reads an export zip, or one of the files that would be in it. */
    fun read(name: String, input: InputStream): Imported {
        val bytes = input.readLimited()
        if (bytes.size < 2 || bytes[0] != 'P'.code.toByte() || bytes[1] != 'K'.code.toByte()) return one(name, bytes.decodeToString())
        var all = Imported()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val file = entry.name.substringAfterLast('/')
                if (!entry.isDirectory && listOf(".csv", ".json", ".html", ".htm").any { file.endsWith(it, true) }) {
                    all += one(file, zip.readLimited().decodeToString())
                }
            }
        }
        return all
    }

    /** Adds what was read, leaving out what is already there. */
    fun merge(state: PersistedSafariState, imported: Imported): PersistedSafariState {
        val folders = state.bookmarkFolders.toMutableList()
        val bookmarks = state.bookmarks.toMutableList()
        val known = bookmarks.mapTo(HashSet()) { it.folderId to it.url }
        imported.bookmarks.forEach { (folderName, item) ->
            val folder = when {
                folderName.isBlank() || folderName.equals("Bookmarks", true) -> BookmarkItem.ROOT_FOLDER_ID
                folderName.equals("Favorites", true) || folderName.equals("Favourites", true) ||
                    folderName.equals("Bookmarks bar", true) -> BookmarkItem.FAVORITES_FOLDER_ID
                else -> folders.firstOrNull { it.name.equals(folderName, true) }?.id
                    ?: BookmarkFolder(name = folderName).also { folders.add(it) }.id
            }
            if (known.add(folder to item.url)) {
                bookmarks.add(item.copy(folderId = folder, isFavorite = folder == BookmarkItem.FAVORITES_FOLDER_ID))
            }
        }
        val reading = (state.readingList + imported.readingList).distinctBy { it.url }
        val history = (state.history + imported.history).distinctBy { it.url }.sortedByDescending { it.visitedAt }.take(500)
        return state.copy(bookmarks = bookmarks, bookmarkFolders = folders, readingList = reading, history = history)
    }
}
