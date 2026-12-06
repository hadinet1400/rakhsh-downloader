package app.rakhsh.downloader.engine

import android.content.Context
import app.rakhsh.downloader.data.db.DownloadDao
import app.rakhsh.downloader.data.db.DownloadEntity
import app.rakhsh.downloader.data.db.DownloadPartEntity
import app.rakhsh.downloader.data.model.Category
import app.rakhsh.downloader.data.model.DownloadRequest
import app.rakhsh.downloader.data.model.DownloadStatus
import app.rakhsh.downloader.data.model.LiveProgress
import app.rakhsh.downloader.data.prefs.AppSettings
import app.rakhsh.downloader.data.prefs.SettingsRepository
import app.rakhsh.downloader.storage.StorageManager
import app.rakhsh.downloader.util.NetworkState
import app.rakhsh.downloader.util.categoryFor
import app.rakhsh.downloader.util.fileNameFromUrl
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Owns the queue: which downloads run, which wait, and how their state reaches the database.
 * The engine only moves bytes; everything about ordering and lifecycle lives here.
 */
class DownloadManager(
    private val context: Context,
    private val dao: DownloadDao,
    private val settings: SettingsRepository,
    private val engine: DownloadEngine,
    private val storage: StorageManager,
    private val notifier: Notifier,
    private val network: NetworkState,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val latestParts = ConcurrentHashMap<Long, List<DownloadPartEntity>>()
    private val dbMutex = Mutex()
    private val pumpMutex = Mutex()

    private val _live = MutableStateFlow<Map<Long, LiveProgress>>(emptyMap())
    val live: StateFlow<Map<Long, LiveProgress>> = _live.asStateFlow()

    private val _pausedAll = MutableStateFlow(false)
    val pausedAll: StateFlow<Boolean> = _pausedAll.asStateFlow()

    fun restore() {
        scope.launch {
            dao.requeueStale()
            val config = settings.settings.first()
            if (config.autoResume) pump()
        }
    }

    suspend fun enqueue(request: DownloadRequest): Long {
        val name = request.fileName?.takeIf { it.isNotBlank() }
            ?: fileNameFromUrl(request.url)
            ?: "download-${System.currentTimeMillis()}"
        val category = request.category.takeUnless { it == Category.OTHER } ?: categoryFor(name)

        val id = dao.insert(
            DownloadEntity(
                url = request.url,
                fileName = name,
                mimeType = request.mimeType,
                category = category,
                status = DownloadStatus.QUEUED,
            ),
        )
        pump()
        return id
    }

    suspend fun resume(id: Long) {
        val entity = dao.getById(id) ?: return
        if (entity.status == DownloadStatus.COMPLETED) return
        dao.updateStatus(id, DownloadStatus.QUEUED)
        pump()
    }

    suspend fun pause(id: Long) {
        // Mark first so the queue never restarts it while the job unwinds.
        dao.updateStatus(id, DownloadStatus.PAUSED)
        jobs[id]?.cancelAndJoin()
        jobs.remove(id)
        val parts = latestParts[id]
        withContext(NonCancellable) {
            if (parts != null) {
                dbMutex.withLock { dao.insertParts(parts) }
            }
            dao.updateStatus(id, DownloadStatus.PAUSED)
        }
        _live.update { it - id }
        latestParts.remove(id)
    }

    suspend fun pauseAll() {
        _pausedAll.value = true
        jobs.keys.toList().forEach { pause(it) }
    }

    suspend fun resumeAll() {
        _pausedAll.value = false
        dao.requeuePaused()
        pump()
    }

    suspend fun cancel(id: Long) {
        dao.updateStatus(id, DownloadStatus.CANCELED)
        jobs[id]?.cancelAndJoin()
        jobs.remove(id)
        val entity = dao.getById(id)
        withContext(NonCancellable) {
            dao.deleteById(id)
        }
        _live.update { it - id }
        latestParts.remove(id)
        storage.discard(entity?.localPath)
    }

    suspend fun delete(id: Long, deleteFile: Boolean): DownloadEntity? {
        dao.updateStatus(id, DownloadStatus.CANCELED)
        jobs[id]?.cancelAndJoin()
        jobs.remove(id)
        val entity = dao.getById(id)
        withContext(NonCancellable) {
            dao.deleteById(id)
        }
        _live.update { it - id }
        latestParts.remove(id)
        if (deleteFile) storage.discard(entity?.localPath)
        return entity
    }

    /** Re-inserts a row the user just removed, keeping its id so history stays intact. */
    suspend fun restoreRow(entity: DownloadEntity) {
        dao.insert(entity)
        pump()
    }

    suspend fun clearCompleted(deleteFiles: Boolean) {
        val finished = dao.completed()
        finished.forEach { entity ->
            jobs[entity.id]?.cancelAndJoin()
            jobs.remove(entity.id)
            latestParts.remove(entity.id)
            _live.update { it - entity.id }
            if (deleteFiles) storage.discard(entity.localPath)
        }
        dao.deleteCompleted()
    }

    suspend fun retry(id: Long) {
        jobs[id]?.cancelAndJoin()
        jobs.remove(id)
        dao.clearParts(id)
        latestParts.remove(id)
        dao.updateStatus(id, DownloadStatus.QUEUED, null)
        pump()
    }

    suspend fun pump() {
        pumpMutex.withLock {
            if (_pausedAll.value) return@withLock
            val config = settings.settings.first()
            if (!networkReady(config)) return@withLock

            val pending = dao.pending()
            var running = jobs.size
            for (entity in pending) {
                if (running >= config.maxConcurrent) break
                if (jobs.containsKey(entity.id)) continue
                launchJob(entity, config)
                running++
            }
        }
    }

    fun onNetworkChanged(online: Boolean) {
        if (!online) return
        scope.launch {
            if (settings.settings.first().autoResume) pump()
        }
    }

    private fun networkReady(config: AppSettings): Boolean =
        !config.wifiOnly || network.isUnmetered()

    private fun launchJob(entity: DownloadEntity, config: AppSettings) {
        _live.update {
            it + (entity.id to LiveProgress(entity.downloadedBytes, entity.totalBytes, 0, 0, 0))
        }

        val job = scope.launch(start = CoroutineStart.LAZY) { execute(entity, config) }
        jobs[entity.id] = job
        job.invokeOnCompletion {
            jobs.remove(entity.id)
            scope.launch { pump() }
        }
        job.start()

        DownloadService.ensureRunning(context)
    }

    private suspend fun execute(entity: DownloadEntity, config: AppSettings) {
        val saved = dao.parts(entity.id)
        var settled = false

        val callbacks = object : EngineCallbacks {
            override fun onStatus(status: DownloadStatus) {
                if (settled) return
                scope.launch { runCatching { dao.updateStatus(entity.id, status) } }
            }

            override fun onMetadata(metadata: EngineMetadata) {
                scope.launch {
                    runCatching {
                        dao.updateMetadata(
                            id = entity.id,
                            name = metadata.fileName,
                            mime = metadata.mimeType,
                            total = metadata.totalBytes,
                            etag = metadata.etag,
                            lastModified = metadata.lastModified,
                            ranges = metadata.supportsRanges,
                            path = metadata.location,
                        )
                    }
                }
            }

            override fun onPlan(parts: List<DownloadPartEntity>) {
                latestParts[entity.id] = parts
                scope.launch {
                    dbMutex.withLock {
                        runCatching {
                            withContext(NonCancellable) {
                                dao.clearParts(entity.id)
                                dao.insertParts(parts)
                            }
                        }
                    }
                }
            }

            override fun onProgress(progress: LiveProgress) {
                _live.update { it + (entity.id to progress) }
            }

            override fun onParts(parts: List<DownloadPartEntity>) {
                latestParts[entity.id] = parts
                if (settled) return
                scope.launch {
                    dbMutex.withLock {
                        runCatching {
                            dao.insertParts(parts)
                            val done = parts.sumOf { it.downloaded }
                            dao.updateProgressOnly(
                                id = entity.id,
                                downloaded = done,
                                total = parts.maxOfOrNull { it.end + 1 } ?: entity.totalBytes,
                            )
                        }
                    }
                }
            }
        }

        try {
            val result = engine.run(
                entity = entity,
                savedParts = saved,
                config = EngineConfig(
                    connections = config.connectionsPerDownload,
                    smartSplit = config.smartSplit,
                    speedLimitBps = config.speedLimitKbps.toLong() * 1024L,
                    retryAttempts = config.retryAttempts,
                    bufferSize = config.bufferSizeKb * 1024,
                    userAgent = config.userAgent,
                ),
                callbacks = callbacks,
            )

            withContext(NonCancellable) {
                runCatching {
                    dao.markCompleted(entity.id, result.location, System.currentTimeMillis())
                    dao.insertParts(result.parts)
                }
            }
            settled = true
            notifier.notifyCompleted(
                fileName = entity.fileName,
                size = result.totalBytes,
                sound = config.sound,
                vibrate = config.vibrate,
            )
        } catch (cancelled: CancellationException) {
            val parts = latestParts[entity.id]
            withContext(NonCancellable) {
                runCatching {
                    if (parts != null) dbMutex.withLock { dao.insertParts(parts) }
                }
            }
            throw cancelled
        } catch (error: Exception) {
            val parts = latestParts[entity.id]
            withContext(NonCancellable) {
                runCatching {
                    if (parts != null) dbMutex.withLock { dao.insertParts(parts) }
                    dao.updateStatus(
                        entity.id,
                        DownloadStatus.FAILED,
                        ErrorCodes.from(error),
                    )
                }
            }
        } finally {
            _live.update { it - entity.id }
            latestParts.remove(entity.id)
        }
    }
}
