package ir.rakhsh.dl.storage

import org.json.JSONArray
import org.json.JSONObject

/** One rule: everything coming from this site is saved in this sub-folder. */
data class SiteFolderRule(val host: String, val folder: String)

/**
 * Rules of the form "downloads from example.com go into the Example folder".
 *
 * They live in one JSON string so the whole list travels with a backup, and the match is on
 * the host name (or any parent of it) so `cdn.example.com` follows `example.com`.
 */
object SiteFolders {

    fun parse(json: String): List<SiteFolderRule> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val host = item.optString("host").trim().lowercase().removePrefix("www.")
                    val folder = sanitizeFolder(item.optString("folder"))
                    if (host.isNotBlank() && folder.isNotBlank()) {
                        add(SiteFolderRule(host, folder))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encode(rules: List<SiteFolderRule>): String {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(JSONObject().put("host", rule.host).put("folder", rule.folder))
        }
        return array.toString()
    }

    /** The folder for a URL host, or null when no rule matches. */
    fun folderFor(rules: List<SiteFolderRule>, host: String?): String? {
        val target = host?.lowercase()?.removePrefix("www.") ?: return null
        return rules
            .filter { target == it.host || target.endsWith("." + it.host) }
            .maxByOrNull { it.host.length }
            ?.folder
    }

    /** Folder names follow the same rules as the main download folder. */
    fun sanitizeFolder(raw: String): String = raw
        .trim()
        .filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == ' ' }
        .trim()
        .replace(Regex("\\s+"), "-")
        .take(40)

    /** The host part of a URL, without a port or user info. */
    fun hostOf(url: String): String? = runCatching {
        java.net.URI(url).host?.lowercase()
    }.getOrNull()
}
