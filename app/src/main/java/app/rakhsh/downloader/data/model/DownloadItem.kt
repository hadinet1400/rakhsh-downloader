package app.rakhsh.downloader.data.model

import app.rakhsh.downloader.data.db.DownloadEntity

/** A live snapshot the engine publishes while a file is moving. */
data class LiveProgress(
    val downloaded: Long,
    val total: Long,
    val speedBps: Long,
    val partsDone: Int,
    val partsTotal: Int,
)

/** Everything a list row needs, merged from the database row and the live snapshot. */
data class DownloadItem(
    val id: Long,
    val url: String,
    val fileName: String,
    val status: DownloadStatus,
    val category: Category,
    val downloaded: Long,
    val total: Long,
    val speedBps: Long,
    val partsDone: Int,
    val partsTotal: Int,
    val errorMessage: String?,
    val createdAt: Long,
) {
    val progress: Float
        get() = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f

    val isIndeterminate: Boolean
        get() = total <= 0 && status.isActive

    companion object {
        fun from(entity: DownloadEntity, live: LiveProgress?): DownloadItem = DownloadItem(
            id = entity.id,
            url = entity.url,
            fileName = entity.fileName,
            status = live?.let { entity.status } ?: entity.status,
            category = entity.category,
            downloaded = live?.downloaded ?: entity.downloadedBytes,
            total = live?.total?.takeIf { it > 0 } ?: entity.totalBytes,
            speedBps = live?.speedBps ?: 0L,
            partsDone = live?.partsDone ?: 0,
            partsTotal = live?.partsTotal ?: 0,
            errorMessage = entity.errorMessage,
            createdAt = entity.createdAt,
        )
    }
}

/** What the user asked us to download, before it becomes a database row. */
data class DownloadRequest(
    val url: String,
    val fileName: String? = null,
    val category: Category = Category.OTHER,
    val mimeType: String? = null,
)
