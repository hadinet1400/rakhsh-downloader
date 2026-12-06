package app.rakhsh.downloader.data.model

enum class DownloadStatus {
    QUEUED,
    CONNECTING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED,
    ;

    val isActive: Boolean
        get() = this == CONNECTING || this == DOWNLOADING

    val isFinished: Boolean
        get() = this == COMPLETED || this == FAILED || this == CANCELED
}

enum class Category(val folder: String) {
    VIDEO("Video"),
    MUSIC("Music"),
    IMAGE("Images"),
    DOCUMENT("Documents"),
    ARCHIVE("Archives"),
    APK("Apps"),
    OTHER("Other"),
}
