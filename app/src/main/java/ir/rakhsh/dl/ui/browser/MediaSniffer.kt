package ir.rakhsh.dl.ui.browser

/** What a detected address most likely is, used for the icon and the label. */
enum class LinkKind { VIDEO, HLS, DASH, AUDIO, IMAGE, ARCHIVE, APP, DOCUMENT, OTHER }

/** One address the page asked for that the download engine can fetch. */
data class DetectedLink(
    val url: String,
    val kind: LinkKind,
) {
    /** A readable name for the list: the last path segment, decoded. */
    val name: String
        get() {
            val path = url.substringBefore('#').substringBefore('?')
            val tail = path.substringAfterLast('/', "")
            if (tail.isBlank()) return url
            return runCatching { java.net.URLDecoder.decode(tail, "UTF-8") }.getOrDefault(tail)
        }
}

private val VIDEO = setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "ts", "m4v", "3gp", "ogv")
private val AUDIO = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "weba")
private val IMAGE = setOf("jpg", "jpeg", "png", "gif", "webp", "svg", "bmp")
private val ARCHIVE = setOf("zip", "rar", "7z", "tar", "gz", "iso", "dmg")
private val APP = setOf("apk", "apks", "xapk", "exe", "msi", "ipa")
private val DOCUMENT = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub")

/** Extensions the engine should take over. Pages themselves never reach this list. */
private val DOWNLOADABLE = VIDEO + AUDIO + IMAGE + ARCHIVE + APP + DOCUMENT +
    setOf("m3u8", "mpd")

/**
 * Classifies a URL purely by its extension. Query strings are ignored, and streaming manifests
 * are recognised before plain video because the engine handles them differently.
 */
fun classifyLink(url: String): LinkKind? {
    if (!url.startsWith("http", ignoreCase = true)) return null
    val path = url.substringBefore('#').substringBefore('?')
    val extension = path.substringAfterLast('.', "").lowercase()
    if (extension.isEmpty() || extension !in DOWNLOADABLE) return null
    return when (extension) {
        "m3u8" -> LinkKind.HLS
        "mpd" -> LinkKind.DASH
        else -> when (extension) {
            in VIDEO -> LinkKind.VIDEO
            in AUDIO -> LinkKind.AUDIO
            in IMAGE -> LinkKind.IMAGE
            in ARCHIVE -> LinkKind.ARCHIVE
            in APP -> LinkKind.APP
            in DOCUMENT -> LinkKind.DOCUMENT
            else -> LinkKind.OTHER
        }
    }
}
