package ir.rakhsh.dl.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import ir.rakhsh.dl.data.model.Category
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * A seekable destination for a running download.
 *
 * Every implementation supports positioned writes, so several connections can write
 * to different offsets of the same file without locking each other out.
 */
interface DownloadTarget {
    val location: String

    fun writeAt(position: Long, data: ByteArray, offset: Int, length: Int)

    /** Reserve the space up front so offset writes never leave a hole and disk-full fails early. */
    fun preallocate(total: Long)

    fun size(): Long

    /** Flush, close and publish the finished file. */
    fun finish()

    /** Close but keep the partial data so it can be resumed later. */
    fun close()

    /** Close and delete everything. */
    fun discard()
}

class TargetHandle(
    val target: DownloadTarget,
    val fileName: String,
    val location: String,
    val isPublic: Boolean,
)

class StorageManager(
    private val context: Context,
    /** Current sub-folder under Downloads, kept in sync with settings by the container. */
    private val folderProvider: () -> String = { "Rakhsh" },
    private val categoryFoldersProvider: () -> Boolean = { false },
) {

    /** Full relative path for a file of [category], e.g. "Download/Rakhsh/Video". */
    private fun relativeFolder(category: Category): String {
        val base = folderProvider().ifBlank { "Rakhsh" }
        return if (categoryFoldersProvider()) "$base/${category.folder}" else base
    }

    fun suggestedMime(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "mp4", "mkv", "avi", "mov", "webm", "flv", "ts" -> "video/*"
        "mp3", "m4a", "ogg", "opus", "wav", "flac", "aac" -> "audio/*"
        "jpg", "jpeg", "png", "gif", "webp", "heic" -> "image/*"
        "pdf" -> "application/pdf"
        "apk" -> "application/vnd.android.package-archive"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "txt" -> "text/plain"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }

    fun openNew(fileName: String, mime: String?, category: Category = Category.OTHER): TargetHandle {
        val safeName = sanitize(fileName)
        val type = mime ?: suggestedMime(safeName)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openMediaStore(safeName, type, relativeFolder(category))
        } else {
            openLegacyFile(safeName, relativeFolder(category))
        }
    }

    fun openExisting(location: String, mime: String?): TargetHandle? = runCatching {
        if (location.startsWith("content:")) {
            val uri = Uri.parse(location)
            val pfd = context.contentResolver.openFileDescriptor(uri, "rw") ?: return null
            val out = FileOutputStream(pfd.fileDescriptor)
            val name = queryDisplayName(uri) ?: "download"
            TargetHandle(
                target = ChannelTarget(out.channel) {
                    runCatching { pfd.close() }
                },
                fileName = name,
                location = location,
                isPublic = true,
            )
        } else {
            val file = File(location)
            if (!file.exists()) return null
            TargetHandle(
                target = ChannelTarget(RandomAccessFile(file, "rw").channel) {},
                fileName = file.name,
                location = location,
                isPublic = true,
            )
        }
    }.getOrNull()

    fun discard(location: String?) {
        if (location == null) return
        runCatching {
            if (location.startsWith("content:")) {
                context.contentResolver.delete(Uri.parse(location), null, null)
            } else {
                File(location).delete()
            }
        }
    }

    /** Free bytes on the volume that holds the downloads folder. */
    fun freeSpaceBytes(): Long = runCatching {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        dir.usableSpace.coerceAtLeast(0)
    }.getOrDefault(0L)

    fun publicFolderLabel(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${Environment.DIRECTORY_DOWNLOADS}/${folderProvider().ifBlank { "Rakhsh" }}"
        } else {
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                folderProvider().ifBlank { "Rakhsh" },
            ).absolutePath
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun openMediaStore(fileName: String, mime: String, folder: String): TargetHandle {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/$folder",
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IOException("Could not create the file in Downloads")

        val pfd = resolver.openFileDescriptor(uri, "rw")
            ?: throw IOException("Could not open the new file")

        val out = FileOutputStream(pfd.fileDescriptor)
        val target = ChannelTarget(out.channel) {
            runCatching { pfd.close() }
        }
        val pending = object : DownloadTarget by target {
            override fun finish() {
                target.finish()
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                runCatching { resolver.update(uri, done, null, null) }
            }

            override fun discard() {
                target.close()
                runCatching { resolver.delete(uri, null, null) }
            }
        }
        return TargetHandle(pending, fileName, uri.toString(), isPublic = true)
    }

    private fun openLegacyFile(fileName: String, folderPath: String): TargetHandle {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            folderPath,
        ).apply { if (!exists()) mkdirs() }

        val writable = dir.canWrite()
        val folder = if (writable) {
            dir
        } else {
            File(context.getExternalFilesDir(null), folderPath).apply { mkdirs() }
        }
        var file = File(folder, fileName)
        var counter = 1
        while (file.exists()) {
            val base = fileName.substringBeforeLast('.', fileName)
            val ext = fileName.substringAfterLast('.', "")
            val suffix = if (ext.isEmpty()) " ($counter)" else " ($counter).$ext"
            file = File(folder, "$base$suffix")
            counter++
        }
        return TargetHandle(
            target = ChannelTarget(RandomAccessFile(file, "rw").channel) {},
            fileName = file.name,
            location = file.absolutePath,
            isPublic = writable,
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun queryDisplayName(uri: Uri): String? {
        val projection = arrayOf(MediaStore.Downloads.DISPLAY_NAME)
        return context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun sanitize(name: String): String {
        val cleaned = name
            .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
            .trim()
            .trimStart('.')
        return cleaned.ifBlank { "download" }.take(180)
    }
}

private class ChannelTarget(
    private val channel: FileChannel,
    private val onClose: () -> Unit,
) : DownloadTarget {

    @Volatile
    private var closed = false

    override val location: String get() = ""

    override fun writeAt(position: Long, data: ByteArray, offset: Int, length: Int) {
        val buffer = ByteBuffer.wrap(data, offset, length)
        var cursor = position
        while (buffer.hasRemaining()) {
            val written = channel.write(buffer, cursor)
            if (written <= 0) continue
            cursor += written
        }
    }

    override fun preallocate(total: Long) {
        if (total <= 0) return
        if (channel.size() > total) {
            runCatching { channel.truncate(total) }
        }
        if (channel.size() < total) {
            channel.write(ByteBuffer.wrap(ByteArray(1)), total - 1)
        }
    }

    override fun size(): Long = channel.size()

    override fun finish() {
        if (closed) return
        closed = true
        runCatching { channel.force(true) }
        runCatching { channel.close() }
        onClose()
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { channel.force(true) }
        runCatching { channel.close() }
        onClose()
    }

    override fun discard() = close()
}
