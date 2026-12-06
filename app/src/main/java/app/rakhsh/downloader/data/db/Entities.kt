package app.rakhsh.downloader.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.rakhsh.downloader.data.model.Category
import app.rakhsh.downloader.data.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val mimeType: String? = null,
    val totalBytes: Long = -1,
    val downloadedBytes: Long = 0,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val etag: String? = null,
    val lastModified: String? = null,
    val supportsRanges: Boolean = false,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val category: Category = Category.OTHER,
    val localPath: String? = null,
    val priority: Int = 0,
)

@Entity(
    tableName = "download_parts",
    primaryKeys = ["downloadId", "idx"],
    foreignKeys = [
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("downloadId")],
)
data class DownloadPartEntity(
    val downloadId: Long,
    val idx: Int,
    val start: Long,
    val end: Long,
    val downloaded: Long = 0,
    val done: Boolean = false,
) {
    val size: Long get() = end - start + 1
}
