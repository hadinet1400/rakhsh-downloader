package ir.rakhsh.dl.util

import ir.rakhsh.dl.data.model.Category
import java.net.URLDecoder

private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

fun extractFirstUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val match = URL_REGEX.find(text)?.value ?: return null
    return match.trimEnd('.', ',', ')', ']', '"', '\'')
}

/** Every http(s) link in the text, de-duplicated and in order. */
fun extractLinks(text: String?): List<String> {
    if (text.isNullOrBlank()) return emptyList()
    return URL_REGEX.findAll(text)
        .map { it.value.trimEnd('.', ',', ')', ']', '"', '\'') }
        .distinct()
        .toList()
}

fun fileNameFromUrl(url: String): String? {
    val withoutQuery = url.substringBefore('#').substringBefore('?')
    val raw = withoutQuery.trimEnd('/').substringAfterLast('/')
    if (raw.isBlank()) return null
    return runCatching { URLDecoder.decode(raw, "UTF-8") }
        .getOrDefault(raw)
        .takeIf { it.isNotBlank() }
}

fun categoryFor(fileName: String): Category = when (fileName.substringAfterLast('.', "").lowercase()) {
    "mp4", "mkv", "avi", "mov", "webm", "flv", "ts", "m4v", "wmv" -> Category.VIDEO
    "mp3", "m4a", "ogg", "opus", "wav", "flac", "aac", "amr" -> Category.MUSIC
    "jpg", "jpeg", "png", "gif", "webp", "heic", "bmp", "svg" -> Category.IMAGE
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub" -> Category.DOCUMENT
    "zip", "rar", "7z", "tar", "gz", "bz2", "xz" -> Category.ARCHIVE
    "apk", "apks", "xapk" -> Category.APK
    else -> Category.OTHER
}
