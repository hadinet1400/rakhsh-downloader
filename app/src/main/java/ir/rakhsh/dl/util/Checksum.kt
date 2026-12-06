package ir.rakhsh.dl.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Streams a finished file through a digest so large downloads never sit in memory.
 *
 * Handles both destinations Rakhsh can produce: a MediaStore content URI and a plain path.
 */
object Checksum {

    suspend fun md5(context: Context, location: String): String? =
        digest(context, location, "MD5")?.let(::toHex)

    suspend fun sha256(context: Context, location: String): String? =
        digest(context, location, "SHA-256")?.let(::toHex)

    private suspend fun digest(context: Context, location: String, algorithm: String): ByteArray? =
        withContext(Dispatchers.IO) {
            runCatching {
                open(context, location)?.use { input ->
                    val messageDigest = MessageDigest.getInstance(algorithm)
                    val buffer = ByteArray(128 * 1024)
                    var read = input.read(buffer)
                    while (read > 0) {
                        messageDigest.update(buffer, 0, read)
                        read = input.read(buffer)
                    }
                    messageDigest.digest()
                }
            }.getOrNull()
        }

    private fun open(context: Context, location: String): InputStream? = when {
        location.startsWith("content:") ->
            context.contentResolver.openInputStream(Uri.parse(location))

        else -> {
            val file = File(location)
            if (file.exists()) file.inputStream() else null
        }
    }

    private fun toHex(bytes: ByteArray): String {
        val out = StringBuilder(bytes.size * 2)
        bytes.forEach { byte ->
            val value = byte.toInt() and 0xFF
            if (value < 0x10) out.append('0')
            out.append(value.toString(16))
        }
        return out.toString()
    }
}
