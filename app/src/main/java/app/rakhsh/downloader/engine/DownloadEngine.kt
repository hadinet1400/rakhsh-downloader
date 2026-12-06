package app.rakhsh.downloader.engine

import app.rakhsh.downloader.data.db.DownloadEntity
import app.rakhsh.downloader.data.db.DownloadPartEntity
import app.rakhsh.downloader.data.model.DownloadStatus
import app.rakhsh.downloader.data.model.LiveProgress
import app.rakhsh.downloader.storage.DownloadTarget
import app.rakhsh.downloader.storage.StorageManager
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
import okhttp3.OkHttpClient
import okhttp3.Request

data class EngineConfig(
    val connections: Int,
    val smartSplit: Boolean,
    val speedLimitBps: Long,
)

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
    private val client: OkHttpClient,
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

        val probed = probe.probe(entity.url)
        val total = probed.length.takeIf { it > 0 } ?: entity.totalBytes
        if (total <= 0) throw IOException("The server did not report a file size")

        val name = probed.fileName ?: entity.fileName
        val mime = probed.mimeType ?: entity.mimeType ?: storage.suggestedMime(name)

        val handle = entity.localPath?.let { storage.openExisting(it, mime) }
            ?: storage.openNew(name, mime)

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
        val limiter = RateLimiter(config.speedLimitBps)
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
                                downloadPart(entity, handle.target, part, probed.ranges, limiter) { bytes ->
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
                    var lastPersist = 0L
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
                        if (at - lastPersist >= PERSIST_INTERVAL_MS) {
                            lastPersist = at
                            callbacks.onParts(parts.map { it.snapshot() })
                        }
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
    ): List<MutablePart> {
        if (!ranges || total < MIN_CHUNK_BYTES * 2) {
            return listOf(MutablePart(downloadId, 0, 0, total - 1, 0, false))
        }

        val availableChunks = (total / MIN_CHUNK_BYTES).toInt().coerceAtLeast(1)
        val wanted = if (config.smartSplit) {
            availableChunks.coerceAtMost(MAX_CHUNKS).coerceAtLeast(config.connections.coerceAtMost(availableChunks))
        } else {
            config.connections.coerceAtMost(availableChunks)
        }.coerceAtLeast(1)

        val chunkSize = ceilDiv(total, wanted.toLong())
        val parts = ArrayList<MutablePart>(wanted)
        var start = 0L
        var index = 0
        while (start < total) {
            val end = min(start + chunkSize - 1, total - 1)
            parts += MutablePart(downloadId, index++, start, end, 0, false)
            start = end + 1
        }
        return parts
    }

    private suspend fun downloadPart(
        entity: DownloadEntity,
        target: DownloadTarget,
        part: MutablePart,
        ranges: Boolean,
        limiter: RateLimiter,
        onBytes: (Long) -> Unit,
    ) {
        var position = part.start + part.downloaded
        var attempt = 0
        val buffer = ByteArray(BUFFER_SIZE)

        while (position <= part.end) {
            if (!currentCoroutineContext().isActive) return

            val builder = Request.Builder().url(entity.url)
            if (ranges) {
                builder.header("Range", "bytes=$position-${part.end}")
                val validator = entity.etag ?: entity.lastModified
                if (validator != null) builder.header("If-Range", validator)
            }

            val response = try {
                client.newCall(builder.build()).execute()
            } catch (io: IOException) {
                if (++attempt > MAX_ATTEMPTS) throw io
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
                    if (++attempt > MAX_ATTEMPTS) {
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

    private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b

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
        const val BUFFER_SIZE = 64 * 1024
        const val MIN_CHUNK_BYTES = 1L * 1024 * 1024
        const val MAX_CHUNKS = 256
        const val MAX_ATTEMPTS = 4
        const val PROGRESS_INTERVAL_MS = 500L
        const val PERSIST_INTERVAL_MS = 2000L
    }
}
