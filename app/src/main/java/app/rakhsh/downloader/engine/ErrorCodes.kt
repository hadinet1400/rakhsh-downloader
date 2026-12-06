package app.rakhsh.downloader.engine

import java.io.IOException

/**
 * Failures are stored as stable codes instead of English text, so the UI can show a
 * localized sentence and the database stays language-independent.
 */
object ErrorCodes {

    const val NETWORK = "NETWORK"
    const val INCOMPLETE = "INCOMPLETE"
    const val NO_SIZE = "NO_SIZE"
    const val RANGE = "RANGE"
    const val STORAGE = "STORAGE"
    const val UNKNOWN = "UNKNOWN"
    const val HTTP_PREFIX = "HTTP_"

    fun from(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            message.startsWith("HTTP ") ->
                HTTP_PREFIX + message.removePrefix("HTTP ").trim().takeWhile { it.isDigit() }

            message.contains("file size", ignoreCase = true) -> NO_SIZE
            message.contains("range", ignoreCase = true) -> RANGE
            message.contains("complete", ignoreCase = true) ||
                message.contains("shorter", ignoreCase = true) -> INCOMPLETE
            message.contains("space", ignoreCase = true) ||
                message.contains("storage", ignoreCase = true) -> STORAGE
            error is IOException -> NETWORK
            else -> UNKNOWN
        }
    }

    /** @return the HTTP status carried by a stored code, or null for other codes. */
    fun httpStatus(code: String?): String? =
        code?.takeIf { it.startsWith(HTTP_PREFIX) }?.removePrefix(HTTP_PREFIX)?.takeIf { it.isNotEmpty() }
}
