package ir.rakhsh.dl.engine

import java.io.IOException
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

data class ProbeResult(
    val length: Long,
    val ranges: Boolean,
    val etag: String?,
    val lastModified: String?,
    val mimeType: String?,
    val fileName: String?,
)

class HttpProbe(private val client: OkHttpClient) {

    /**
     * Asks the server about a link as fast as it can.
     *
     * A HEAD request is cheapest, but plenty of hosts answer it with 405 or a bogus length,
     * and a few simply hang until the read timeout. So both shapes are sent at once and the
     * first usable answer wins; the loser is cancelled. That turns a worst case of two
     * sequential waits into one.
     */
    suspend fun probe(url: String, userAgent: String? = null): ProbeResult =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val answers = Channel<ProbeResult>(2)

                launch { runCatching { headProbe(url, userAgent) }.getOrNull()?.let { answers.send(it) } }
                launch { runCatching { rangeProbe(url, userAgent) }.getOrNull()?.let { answers.send(it) } }

                val first = withTimeoutOrNull(PROBE_TIMEOUT_MS) { answers.receive() }
                    ?: throw IOException("The server did not answer in time")

                // HEAD often omits Accept-Ranges even when ranges work, so if the range
                // answer is close behind, it wins: it is the one that knows the truth.
                val second = withTimeoutOrNull(SECOND_GRACE_MS) { answers.receive() }
                if (second != null && second.ranges) second else first
            }
        }

    private fun headProbe(url: String, userAgent: String?): ProbeResult? {
        client.newCall(request(url, userAgent).head().build()).execute().use { response ->
            val length = response.header("Content-Length")?.toLongOrNull() ?: -1L
            if (!response.isSuccessful || length <= 0) return null
            return ProbeResult(
                length = length,
                ranges = response.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true,
                etag = response.header("ETag"),
                lastModified = response.header("Last-Modified"),
                mimeType = response.header("Content-Type")?.substringBefore(';')?.trim(),
                fileName = response.header("Content-Disposition")?.let(::parseFileName),
            )
        }
    }

    /** One byte of the file: the answer carries the total size even when HEAD is refused. */
    private fun rangeProbe(url: String, userAgent: String?): ProbeResult? {
        client.newCall(
            request(url, userAgent)
                .header("Range", "bytes=0-0")
                .build(),
        ).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) return null

            val contentRange = response.header("Content-Range")
            val total = contentRange?.substringAfterLast('/')?.toLongOrNull()
                ?.takeIf { it > 0 }
                ?: response.header("Content-Length")?.toLongOrNull()
                ?: -1L
            if (total <= 0) return null

            return ProbeResult(
                length = total,
                // A 200 answer means the range was ignored, so the engine must not split.
                ranges = response.code == 206,
                etag = response.header("ETag"),
                lastModified = response.header("Last-Modified"),
                mimeType = response.header("Content-Type")?.substringBefore(';')?.trim(),
                fileName = response.header("Content-Disposition")?.let(::parseFileName),
            )
        }
    }

    private fun request(url: String, userAgent: String?): Request.Builder {
        val builder = Request.Builder().url(url)
        if (userAgent != null) builder.header("User-Agent", userAgent)
        // Ask for the raw bytes so the reported length matches the bytes we will write.
        builder.header("Accept-Encoding", "identity")
        return builder
    }

    private fun parseFileName(header: String): String? {
        val encoded = Regex("""filename\*\s*=\s*(?:UTF-8'')?([^;]+)""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.getOrNull(1)
        val plain = Regex("""filename\s*=\s*"?([^";]+)"?""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.getOrNull(1)

        return (encoded ?: plain)?.let {
            runCatching { URLDecoder.decode(it.trim().trim('"'), "UTF-8") }.getOrDefault(it.trim().trim('"'))
        }?.takeIf { it.isNotBlank() }
    }

    private companion object {
        const val PROBE_TIMEOUT_MS = 12_000L
        const val SECOND_GRACE_MS = 900L
    }
}
