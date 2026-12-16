package ir.rakhsh.dl.engine

import ir.rakhsh.dl.data.db.DownloadEntity
import ir.rakhsh.dl.data.db.DownloadPartEntity
import ir.rakhsh.dl.data.model.DownloadStatus
import ir.rakhsh.dl.data.model.LiveProgress
import ir.rakhsh.dl.storage.DownloadTarget
import ir.rakhsh.dl.storage.StorageManager
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request

data class EngineConfig(
    val connections: Int,
    val smartSplit: Boolean,
    val speedLimitBps: Long,
    val retryAttempts: Int = 4,
    val bufferSize: Int = 64 * 1024,
    val userAgent: String? = null,
    /** Smallest slice a range-capable file is cut into. */
    val partSizeBytes: Long = PartPlanner.MIN_CHUNK_BYTES,
    /** Lower cap applied while the app is in the background; 0 means "same as foreground". */
    val backgroundSpeedLimitBps: Long = 0,
    val isForeground: () -> Boolean = { true },
)

/** Foreground wins; otherwise the smaller of the two caps applies. */
internal fun effectiveSpeedLimit(
    foregroundBps: Long,
    backgroundBps: Long,
    foreground: Boolean,
): Long = when {
    foreground -> foregroundBps
    backgroundBps <= 0 -> foregroundBps
    foregroundBps <= 0 -> backgroundBps
    else -> minOf(foregroundBps, backgroundBps)
}

data class EngineMetadata(
    val fileName: String,
    val mimeType: String?,
    val totalBytes: Long,
    val etag: String?,
    val lastModified: String?,
    val supportsRanges: Boolean,
    val location: String,
)

interface EngineCallbacks {
    fun onStatus(status: DownloadStatus)
    fun onMetadata(metadata: EngineMetadata)
    fun onPlan(parts: List<DownloadPartEntity>)
    fun onProgress(progress: LiveProgress)
    fun onParts(parts: List<DownloadPartEntity>)
}

data class EngineResult(
    val totalBytes: Long,
    val location: String,
    val parts: List<DownloadPartEntity>,
)

/**
 * Splits a file into chunks and moves them in parallel.
 *
 * Chunks are pulled from a shared cursor, so a fast connection never sits idle while a slow
 * one still has work: the balancing is a property of the design rather than a special case.
 * Every byte written is tracked per chunk, which is what makes resume after a kill exact.
 */
class DownloadEngine(
    private val clients: ClientHolder,
    private val probe: HttpProbe,
    private val storage: StorageManager,
) {

    suspend fun run(
        entity: DownloadEntity,
        savedParts: List<DownloadPartEntity>,
        config: EngineConfig,
        callbacks: EngineCallbacks,
    ): EngineResult {
        callbacks.onStatus(DownloadStatus.CONNECTING)

        // A fresh row that the add form already measured needs no second round trip; a
        // resume always asks again so a changed file is caught before appending to it.
        val reuseKnown = savedParts.isEmpty() && entity.totalBytes > 0 && entity.localPath == null
        val probed = if (reuseKnown) {
            ProbeResult(
                length = entity.totalBytes,
                ranges = entity.supportsRanges,
                etag = entity.etag,
                lastModified = entity.lastModified,
                mimeType = entity.mimeType,
                fileName = entity.fileName,
            )
        } else {
            probe.probe(entity.url, config.userAgent)
        }
        val total = probed.length.takeIf { it > 0 } ?: entity.totalBytes
        if (total <= 0) throw IOException("The server did not report a file size")

        val name = probed.fileName ?: entity.fileName
        val mime = probed.mimeType ?: entity.mimeType ?: storage.suggestedMime(name)

        val handle = entity.localPath?.let { storage.openExisting(it, mime) }
            ?: storage.openNew(
                name,
                mime,
                entity.category,
                entity.treeUri,
                host = runCatching { java.net.URI(entity.url).host }.getOrNull(),
            )

        callbacks.onMetadata(
            EngineMetadata(
                fileName = handle.fileName,
                mimeType = mime,
                totalBytes = total,
                etag = probed.etag,
                lastModified = probed.lastModified,
                supportsRanges = probed.ranges,
                location = handle.location,
            ),
        )

        val canResume = canResume(savedParts, total, probed.ranges, entity, probed)
        val parts = if (canResume) {
            savedParts.map { MutablePart(entity.id, it.idx, it.start, it.end, it.downloaded, it.done) }
        } else {
            planParts(total, probed.ranges, config, entity.id)
        }

        if (!canResume) {
            callbacks.onPlan(parts.map { it.snapshot() })
        }

        handle.target.preallocate(total)
        callbacks.onStatus(DownloadStatus.DOWNLOADING)

        val moved = AtomicLong(parts.sumOf { it.downloaded })
        val limiter = RateLimiter {
            effectiveSpeedLimit(
                foregroundBps = config.speedLimitBps,
                backgroundBps = config.backgroundSpeedLimitBps,
                foreground = config.isForeground(),
            )
        }
        val cursor = AtomicInteger(0)
        val inFlight = ConcurrentHashMap.newKeySet<Int>()
        var finished = false

        try {
            coroutineScope {
                val workers = min(config.connections.coerceAtLeast(1), parts.size)
                val jobs = (0 until workers).map {
                    launch(Dispatchers.IO) {
                        while (isActive) {
                            val index = cursor.getAndIncrement()
                            if (index >= parts.size) break
                            val part = parts[index]
                            if (part.done) continue
                            inFlight.add(index)
                            try {
                                downloadPart(
                                    entity = entity,
                                    target = handle.target,
                                    part = part,
                                    ranges = probed.ranges,
                                    limiter = limiter,
                                    config = config,
                                ) { bytes ->
                                    moved.addAndGet(bytes)
                                }
                            } finally {
                                inFlight.remove(index)
                            }
                            part.done = part.downloaded >= part.size
                        }
                    }
                }

                val ticker = launch(Dispatchers.Default) {
                    var lastBytes = moved.get()
                    var lastAt = System.currentTimeMillis()
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        val now = moved.get()
                        val at = System.currentTimeMillis()
                        val elapsed = (at - lastAt).coerceAtLeast(1)
                        callbacks.onProgress(
                            LiveProgress(
                                downloaded = now,
                                total = total,
                                speedBps = ((now - lastBytes) * 1000 / elapsed).coerceAtLeast(0),
                                partsDone = parts.count { it.done },
                                partsTotal = parts.size,
                            ),
                        )
                        // Cheap in-memory snapshot: the row draws one cell per connection.
                        callbacks.onParts(parts.map { it.snapshot() })
                        lastBytes = now
                        lastAt = at
                    }
                }

                jobs.forEach { it.join() }
                ticker.cancel()
            }

            val unfinished = parts.count { !it.done }
            if (unfinished > 0) {
                throw IOException("The connection dropped before the file was complete")
            }
            if (handle.target.size() < total) {
                throw IOException("The file is shorter than expected")
            }

            handle.target.finish()
            finished = true
            callbacks.onParts(parts.map { it.snapshot() })
            callbacks.onProgress(LiveProgress(total, total, 0, parts.size, parts.size))

            return EngineResult(total, handle.location, parts.map { it.snapshot() })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (!finished) {
                runCatching { handle.target.close() }
                callbacks.onParts(parts.map { it.snapshot() })
            }
        }
    }

    private fun canResume(
        saved: List<DownloadPartEntity>,
        total: Long,
        ranges: Boolean,
        entity: DownloadEntity,
        probed: ProbeResult,
    ): Boolean {
        if (saved.isEmpty()) return false
        if (!ranges) return false
        // Without a known destination we cannot trust the saved offsets.
        if (entity.localPath == null) return false
        if (saved.first().start != 0L || saved.last().end != total - 1) return false
        if (saved.any { it.downloaded > it.size || it.end < it.start }) return false
        if (saved.zipWithNext().any { (a, b) -> a.end + 1 != b.start }) return false

        val etagChanged = entity.etag != null && probed.etag != null && entity.etag != probed.etag
        val modifiedChanged = entity.lastModified != null &&
            probed.lastModified != null &&
            entity.lastModified != probed.lastModified
        return !etagChanged && !modifiedChanged
    }

    private fun planParts(
        total: Long,
        ranges: Boolean,
        config: EngineConfig,
        downloadId: Long,
    ): List<MutablePart> =
        PartPlanner.plan(
            total = total,
            connections = config.connections,
            smartSplit = config.smartSplit,
            rangesSupported = ranges,
            minChunkBytes = config.partSizeBytes,
        ).mapIndexed { index, range ->
            MutablePart(downloadId, index, range.first, range.last, 0, false)
        }

    private suspend fun downloadPart(
        entity: DownloadEntity,
        target: DownloadTarget,
        part: MutablePart,
        ranges: Boolean,
        limiter: RateLimiter,
        config: EngineConfig,
        onBytes: (Long) -> Unit,
    ) {
        var position = part.start + part.downloaded
        var attempt = 0
        val buffer = ByteArray(config.bufferSize.coerceIn(MIN_BUFFER, MAX_BUFFER))
        val maxAttempts = config.retryAttempts.coerceAtLeast(0)

        while (position <= part.end) {
            if (!currentCoroutineContext().isActive) return

            val builder = Request.Builder().url(entity.url)
            // A per-download profile wins over the global one; that is what lets a link from a
            // logged-in page keep working.
            (entity.userAgent?.takeIf { it.isNotBlank() } ?: config.userAgent)
                ?.let { builder.header("User-Agent", it) }
            entity.referer?.takeIf { it.isNotBlank() }?.let { builder.header("Referer", it) }
            entity.cookies?.takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
            // Range offsets refer to the raw bytes; a compressed body would shift every offset.
            builder.header("Accept-Encoding", "identity")
            if (ranges) {
                builder.header("Range", "bytes=$position-${part.end}")
                val validator = entity.etag ?: entity.lastModified
                if (validator != null) builder.header("If-Range", validator)
            }

            val response = try {
                clients.get().newCall(builder.build()).execute()
            } catch (io: IOException) {
                if (++attempt > maxAttempts) throw io
                delay(backoffMs(attempt))
                continue
            }

            var dropped = false
            try {
                response.use { res ->
                    if (res.code == 416) {
                        position = part.end + 1
                        return
                    }
                    if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
                    if (ranges && res.code != 206) {
                        throw IOException("The server ignored the range request")
                    }
                    val body = res.body ?: throw IOException("Empty response")
                    val source = body.source()

                    while (position <= part.end) {
                        if (!currentCoroutineContext().isActive) {
                            part.downloaded = position - part.start
                            return
                        }
                        val want = min(buffer.size.toLong(), part.end - position + 1).toInt()
                        val read = try {
                            source.read(buffer, 0, want)
                        } catch (io: IOException) {
                            dropped = true
                            break
                        }
                        if (read <= 0) {
                            dropped = true
                            break
                        }
                        limiter.acquire(read)
                        target.writeAt(position, buffer, 0, read)
                        position += read
                        part.downloaded = position - part.start
                        onBytes(read.toLong())
                    }
                }
            } finally {
                if (dropped) {
                    if (++attempt > maxAttempts) {
                        throw IOException("The connection kept dropping")
                    }
                    delay(backoffMs(attempt))
                } else {
                    attempt = 0
                }
            }
        }
    }

    private fun backoffMs(attempt: Int): Long = (1000L shl (attempt - 1).coerceIn(0, 4)).coerceAtMost(15_000)

    private class MutablePart(
        private val downloadId: Long,
        val idx: Int,
        val start: Long,
        val end: Long,
        @Volatile var downloaded: Long,
        @Volatile var done: Boolean,
    ) {
        val size: Long get() = end - start + 1

        fun snapshot() = DownloadPartEntity(
            downloadId = downloadId,
            idx = idx,
            start = start,
            end = end,
            downloaded = downloaded,
            done = done,
        )
    }

    private companion object {
        const val MIN_BUFFER = 16 * 1024
        const val MAX_BUFFER = 512 * 1024
        const val PROGRESS_INTERVAL_MS = 300L
    }
}
