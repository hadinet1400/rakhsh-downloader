package ir.rakhsh.dl.ui.browser

import android.content.Context
import ir.rakhsh.dl.R
import org.json.JSONArray
import org.json.JSONObject

/** A page the user saved or visited. */
data class BrowserEntry(
    val url: String,
    val title: String,
    val time: Long = 0L,
)

/**
 * The one page the bottom navigation remembers. Compose throws the browser screen away when
 * another tab is opened, so the address has to live somewhere outside the composition.
 */
object BrowserSession {
    var url: String = ""
    var title: String = ""
}

/** Search engines offered on the start page. */
enum class SearchEngine(val id: String, val labelRes: Int, val template: String) {
    GOOGLE("google", R.string.engine_google, "https://www.google.com/search?q=%s"),
    BING("bing", R.string.engine_bing, "https://www.bing.com/search?q=%s"),
    DUCKDUCKGO("duckduckgo", R.string.engine_duckduckgo, "https://duckduckgo.com/?q=%s"),
    WIKIPEDIA("wikipedia", R.string.engine_wikipedia, "https://fa.wikipedia.org/w/index.php?search=%s"),
}

/**
 * Bookmarks, history and the start-page choice. A few hundred short strings live happily in
 * SharedPreferences; the download table stays untouched.
 */
@Suppress("ApplySharedPref")
class BrowserStore(context: Context) {

    private val prefs = context.getSharedPreferences("rakhsh_browser", Context.MODE_PRIVATE)

    // ---- search engine ----------------------------------------------------

    var engine: SearchEngine
        get() = SearchEngine.entries.firstOrNull { it.id == prefs.getString(KEY_ENGINE, null) }
            ?: SearchEngine.GOOGLE
        set(value) {
            prefs.edit().putString(KEY_ENGINE, value.id).apply()
        }

    // ---- privacy ----------------------------------------------------------

    /** Incognito browsing: visits are not written to history. */
    var incognito: Boolean
        get() = prefs.getBoolean(KEY_INCOGNITO, false)
        set(value) {
            prefs.edit().putBoolean(KEY_INCOGNITO, value).apply()
        }

    // ---- bookmarks --------------------------------------------------------

    fun bookmarks(): List<BrowserEntry> = read(KEY_BOOKMARKS)

    fun isBookmarked(url: String): Boolean = bookmarks().any { it.url == url }

    fun toggleBookmark(url: String, title: String): Boolean {
        val current = bookmarks()
        val existing = current.firstOrNull { it.url == url }
        val next = if (existing != null) {
            current.filterNot { it.url == url }
        } else {
            listOf(BrowserEntry(url, title.ifBlank { url })) + current
        }
        write(KEY_BOOKMARKS, next)
        return existing == null
    }

    // ---- history ----------------------------------------------------------

    fun history(): List<BrowserEntry> = read(KEY_HISTORY)

    fun recordVisit(url: String, title: String) {
        if (incognito) return
        if (url.isBlank() || url == "about:blank" || !url.startsWith("http")) return
        val name = title.ifBlank { url }
        val next = (listOf(BrowserEntry(url, name, System.currentTimeMillis())) +
            history().filterNot { it.url == url }).take(HISTORY_LIMIT)
        write(KEY_HISTORY, next)
    }

    fun removeHistory(url: String) {
        write(KEY_HISTORY, history().filterNot { it.url == url })
    }

    fun clearHistory() = write(KEY_HISTORY, emptyList())

    fun clearBookmarks() = write(KEY_BOOKMARKS, emptyList())

    // ---- storage ----------------------------------------------------------

    private fun read(key: String): List<BrowserEntry> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val url = item.optString("url")
                    if (url.isBlank()) continue
                    add(
                        BrowserEntry(
                            url = url,
                            title = item.optString("title").ifBlank { url },
                            time = item.optLong("time"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(key: String, entries: List<BrowserEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject()
                    .put("url", entry.url)
                    .put("title", entry.title)
                    .put("time", entry.time),
            )
        }
        prefs.edit().putString(key, array.toString()).commit()
    }

    private companion object {
        const val KEY_ENGINE = "engine"
        const val KEY_BOOKMARKS = "bookmarks"
        const val KEY_HISTORY = "history"
        const val KEY_INCOGNITO = "incognito"
        const val HISTORY_LIMIT = 300
    }
}
