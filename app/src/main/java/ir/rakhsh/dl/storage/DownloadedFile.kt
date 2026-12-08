package ir.rakhsh.dl.storage

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import ir.rakhsh.dl.data.db.DownloadEntity
import java.io.File

/** Every way the app can hand a finished file to someone else. */
enum class FileAction {
    OPEN,
    OPEN_WITH,
    SHOW_IN_FOLDER,
    SHARE,
    COPY_PATH,
    COPY_LINK,
}

/** What actually happened, so the caller can explain the failure instead of doing nothing. */
sealed interface FileActionResult {
    data object Done : FileActionResult
    data object Missing : FileActionResult
    data object NoApp : FileActionResult

    /** Nothing could open the folder, so its path was copied instead. */
    data object Copied : FileActionResult
}

/**
 * One place that knows where a finished download lives and how to hand it to Android.
 *
 * Three storage shapes exist: a MediaStore row (`content://media/...`), a file inside a
 * user-picked SAF tree (`content://...documents/tree/...`), and a plain path on older
 * releases. Each needs a different URI, so screens should never build one themselves.
 */
object FileActions {

    private const val DIRECTORY_MIME = "vnd.android.document/directory"
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    fun perform(context: Context, entity: DownloadEntity, action: FileAction): FileActionResult {
        return when (action) {
            FileAction.OPEN -> open(context, entity, chooser = false)
            FileAction.OPEN_WITH -> open(context, entity, chooser = true)
            FileAction.SHOW_IN_FOLDER -> showInFolder(context, entity)
            FileAction.SHARE -> share(context, entity)
            FileAction.COPY_PATH -> copy(context, locationLabel(context, entity))
            FileAction.COPY_LINK -> copy(context, entity.url)
        }
    }

    // ---- opening ----------------------------------------------------------

    fun open(context: Context, entity: DownloadEntity, chooser: Boolean): FileActionResult {
        val uri = fileUri(context, entity) ?: return FileActionResult.Missing
        // Content URIs are validated by the receiving app; only plain paths need a stat here.
        val path = entity.localPath.orEmpty()
        if (!path.startsWith("content:") && !File(path).exists()) return FileActionResult.Missing

        val mime = entity.mimeType ?: StorageMime.forName(entity.fileName)
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        return try {
            if (chooser) {
                context.startActivity(
                    Intent.createChooser(view, context.getString(ir.rakhsh.dl.R.string.open_with))
                        .newTaskIfNeeded(context),
                )
            } else {
                context.startActivity(view.newTaskIfNeeded(context))
            }
            FileActionResult.Done
        } catch (_: ActivityNotFoundException) {
            // No app claims this type; the chooser at least lets the user pick a browser etc.
            if (!chooser) return open(context, entity, chooser = true)
            FileActionResult.NoApp
        } catch (_: SecurityException) {
            FileActionResult.Missing
        }
    }

    /**
     * Opens the folder that holds the file in whatever file manager the phone ships with.
     *
     * There is no single intent that every launcher understands, so the same folder is tried
     * as a tree, as a document, and as the app's own SAF grant in turn. Only when all of them
     * fail does the path go to the clipboard, which is still better than a dead button.
     */
    fun showInFolder(context: Context, entity: DownloadEntity): FileActionResult {
        val candidates = folderCandidates(context, entity)
        if (candidates.isEmpty()) return copyFolderPath(context, entity)

        for (uri in candidates) {
            val opened = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, DIRECTORY_MIME)
                        .addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
                        )
                        .newTaskIfNeeded(context),
                )
            }.isSuccess
            if (opened) return FileActionResult.Done

            // Some file managers refuse directory URIs but accept a plain file URI hint.
            val viaFile = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, DIRECTORY_MIME)
                        .putExtra("android.provider.extra.INITIAL_URI", uri)
                        .newTaskIfNeeded(context),
                )
            }.isSuccess
            if (viaFile) return FileActionResult.Done
        }

        return copyFolderPath(context, entity)
    }

    /** Every URI shape that might point at the file's folder, most specific first. */
    fun folderCandidates(context: Context, entity: DownloadEntity): List<Uri> {
        val result = LinkedHashSet<Uri>()

        // 1. The SAF tree the user granted, stepping up to the file's own directory.
        val tree = entity.treeUri
        if (!tree.isNullOrBlank()) {
            val treeUri = runCatching { Uri.parse(tree) }.getOrNull()
            val docId = entity.treePath
                ?.let { runCatching { DocumentsContract.getDocumentId(Uri.parse(it)) }.getOrNull() }
                ?: treeUri?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }
            if (treeUri != null && docId != null) {
                runCatching {
                    result += DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocumentId(docId))
                }
            }
        }

        val path = entity.localPath ?: return result.toList()

        // 2. A MediaStore row: its folder is described by RELATIVE_PATH.
        val relative = if (path.startsWith("content:")) {
            relativePathOf(context, Uri.parse(path))
        } else {
            runCatching {
                val root = android.os.Environment.getExternalStorageDirectory()
                File(path).parentFile?.relativeTo(root)?.path
            }.getOrNull()
        }

        if (!relative.isNullOrBlank()) {
            val docId = folderDocumentId(relative) ?: ""
            if (docId.isNotEmpty()) {
                runCatching { result += DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_AUTHORITY, docId) }
                runCatching { result += DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, docId) }
            }
        }

        // 3. The Downloads root is always present, so it is a decent last try.
        runCatching {
            result += DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:Download")
        }
        runCatching {
            result += DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:Download")
        }

        return result.toList()
    }

    private fun copyFolderPath(context: Context, entity: DownloadEntity): FileActionResult {
        copy(context, locationLabel(context, entity))
        return FileActionResult.Copied
    }

    fun share(context: Context, entity: DownloadEntity): FileActionResult {
        val uri = fileUri(context, entity) ?: return FileActionResult.Missing
        val path = entity.localPath.orEmpty()
        if (!path.startsWith("content:") && !File(path).exists()) return FileActionResult.Missing
        val mime = entity.mimeType ?: StorageMime.forName(entity.fileName)

        val intent = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(
                Intent.createChooser(intent, context.getString(ir.rakhsh.dl.R.string.action_share_file))
                    .newTaskIfNeeded(context),
            )
            FileActionResult.Done
        } catch (_: ActivityNotFoundException) {
            FileActionResult.NoApp
        }
    }

    private fun copy(context: Context, text: String): FileActionResult {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return FileActionResult.NoApp
        clipboard.setPrimaryClip(ClipData.newPlainText("Rakhsh", text))
        return FileActionResult.Done
    }

    // ---- where the file is ------------------------------------------------

    fun exists(context: Context, entity: DownloadEntity): Boolean {
        val path = entity.localPath ?: return false
        return if (path.startsWith("content:")) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(path), "r")?.use { true }
                    ?: false
            }.getOrDefault(false)
        } else {
            File(path).exists()
        }
    }

    fun fileUri(context: Context, entity: DownloadEntity): Uri? {
        val path = entity.localPath ?: return null
        if (path.startsWith("content:")) return runCatching { Uri.parse(path) }.getOrNull()
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))
        }.getOrNull()
    }

    /** The folder shown by the system file manager, for the three storage shapes. */
    fun folderUri(context: Context, entity: DownloadEntity): Uri? {
        // 1. SAF: reuse the granted tree and step up to the file's own directory.
        val tree = entity.treeUri
        val treePath = entity.treePath
        if (!tree.isNullOrBlank()) {
            val treeUri = runCatching { Uri.parse(tree) }.getOrNull() ?: return null
            val docId = treePath?.let { runCatching { DocumentsContract.getDocumentId(Uri.parse(it)) }.getOrNull() }
                ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return null
            val parent = parentDocumentId(docId)
            return runCatching {
                DocumentsContract.buildDocumentUriUsingTree(treeUri, parent)
            }.getOrNull()
        }

        val path = entity.localPath ?: return null

        // 2. MediaStore: ask the row where it lives, then point DocumentsUI at that folder.
        if (path.startsWith("content:")) {
            val relative = relativePathOf(context, Uri.parse(path)) ?: return null
            return documentUriFor(relative.trimEnd('/'))
        }

        // 3. Plain path on shared storage.
        val file = File(path)
        val root = android.os.Environment.getExternalStorageDirectory()
        val relative = runCatching { file.parentFile?.relativeTo(root)?.path }.getOrNull()
            ?: return documentUriFor("Download")
        return documentUriFor(relative)
    }

    /** A readable location such as "Download/Rakhsh/Video" or the raw path for odd URIs. */
    fun locationLabel(context: Context, entity: DownloadEntity): String {
        entity.treePath?.takeIf { it.isNotBlank() }?.let { treePath ->
            runCatching {
                val docId = DocumentsContract.getDocumentId(Uri.parse(treePath))
                docId.substringAfter(':')
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val path = entity.localPath ?: return entity.fileName
        if (path.startsWith("content:")) {
            relativePathOf(context, Uri.parse(path))?.let { return it.trimEnd('/') }
            return "Download"
        }
        return path
    }

    private fun relativePathOf(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull()

    private fun documentUriFor(relativePath: String): Uri? {
        val docId = folderDocumentId(relativePath) ?: return null
        return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, docId)
    }

    private fun Intent.newTaskIfNeeded(context: Context): Intent {
        if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return this
    }

    /** MIME for a name, used when a download never recorded one. */
    object StorageMime {
        fun forName(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "flv" -> "video/x-flv"
            "ts" -> "video/mp2t"
            "3gp" -> "video/3gpp"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "svg" -> "image/svg+xml"
            "pdf" -> "application/pdf"
            "apk", "apks", "xapk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "rar" -> "application/vnd.rar"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "epub" -> "application/epub+zip"
            "txt" -> "text/plain"
            "json" -> "application/json"
            "html", "htm" -> "text/html"
            "doc", "docx" ->
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls", "xlsx" ->
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt", "pptx" ->
                "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "m3u8" -> "application/vnd.apple.mpegurl"
            "mpd" -> "application/dash+xml"
            else -> "application/octet-stream"
        }
    }
}

/**
 * Turns a storage-relative folder ("Download/Rakhsh/Video", "Document/Books") into the
 * document id DocumentsUI wants ("primary:Download/Rakhsh/Video"). Pure string work, so it
 * is unit-testable without an Android device.
 */
internal fun folderDocumentId(relativePath: String): String? {
    val normalized = relativePath.trim('/')
    if (normalized.isBlank()) return null
    return if (normalized.startsWith("Download")) {
        "primary:$normalized"
    } else {
        "primary:Download/$normalized"
    }
}

/** Steps one folder up inside a document id; the volume root stays at "primary:". */
internal fun parentDocumentId(docId: String): String {
    val volume = docId.substringBefore(':', "")
    val path = docId.substringAfter(':', docId)
    val parent = path.substringBeforeLast('/', "")
    return if (parent.isBlank()) "$volume:" else "$volume:$parent"
}

/** Kept so the notification code can build the same intent without duplicating rules. */
fun buildOpenFileIntent(context: Context, location: String, mimeType: String?, openFile: Boolean): Intent? {
    if (!openFile) return null
    val entity = DownloadEntity(
        url = "",
        fileName = location.substringAfterLast('/'),
        mimeType = mimeType,
        localPath = location,
    )
    val uri = FileActions.fileUri(context, entity) ?: return null
    return Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeType ?: FileActions.StorageMime.forName(entity.fileName))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}
