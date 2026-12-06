package ir.rakhsh.dl.engine

import java.io.IOException
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    suspend fun probe(url: String, userAgent: String? = null): ProbeResult = withContext(Dispatchers.IO) {
        val head = runCatching {
            client.newCall(request(url, userAgent).head().build()).execute()
        }.getOrNull()

        head?.use { response ->
            val length = response.header("Content-Length")?.toLongOrNull() ?: -1L
            if (response.isSuccessful && length > 0) {
                return@withContext ProbeResult(
                    length = length,
                    ranges = response.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true,
                    etag = response.header("ETag"),
                    lastModified = response.header("Last-Modified"),
                    mimeType = response.header("Content-Type")?.substringBefore(';')?.trim(),
                    fileName = response.header("Content-Disposition")?.let(::parseFileName),
                )
            }
        }

        // Some hosts answer HEAD with 405 or a bogus length; a one-byte range is the reliable probe.
        val get = client.newCall(
            request(url, userAgent)
                .header("Range", "bytes=0-0")
                .build(),
        ).execute()

        get.use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IOException("HTTP ${response.code}")
            }
            val contentRange = response.header("Content-Range")
            val total = contentRange?.substringAfterLast('/')?.toLongOrNull()
                ?: response.header("Content-Length")?.toLongOrNull()
                ?: -1L
            ProbeResult(
                length = total,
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
}
