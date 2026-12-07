package ir.rakhsh.dl.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.data.db.DownloadEntity
import ir.rakhsh.dl.data.model.Category
import ir.rakhsh.dl.data.model.DownloadItem
import ir.rakhsh.dl.data.model.DownloadRequest
import ir.rakhsh.dl.data.model.DownloadStatus
import ir.rakhsh.dl.data.prefs.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DownloadFilter { ALL, ACTIVE, PAUSED, DONE, FAILED }

private data class QueueState(
    val pausedAll: Boolean,
    val parts: Map<Long, List<ir.rakhsh.dl.data.db.DownloadPartEntity>>,
    val settings: ir.rakhsh.dl.data.prefs.AppSettings,
    val waitingForSchedule: Boolean,
)

private data class ViewFilters(
    val filter: DownloadFilter,
    val query: String,
    val category: Category?,
)

data class DownloadsUiState(
    val items: List<DownloadItem> = emptyList(),
    val filter: DownloadFilter = DownloadFilter.ALL,
    val category: Category? = null,
    val query: String = "",
    val activeCount: Int = 0,
    val totalSpeed: Long = 0,
    val pausedAll: Boolean = false,
    val compact: Boolean = false,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val confirmDelete: Boolean = true,
    val waitingForSchedule: Boolean = false,
    val queuedCount: Int = 0,
    val completedCount: Int = 0,
    val completedBytes: Long = 0,
    val activeProgress: Float = 0f,
    val categoryCounts: Map<Category, Int> = emptyMap(),
    val loading: Boolean = true,
)

class DownloadsViewModel(private val container: AppContainer) : ViewModel() {

    private val filter = MutableStateFlow(DownloadFilter.ALL)
    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<Category?>(null)

    private val _undo = MutableStateFlow<DownloadEntity?>(null)
    val undo: StateFlow<DownloadEntity?> = _undo

    private val rowsAndParts = combine(
        container.dao.observeAll(),
        container.dao.observeActiveParts(),
    ) { rows, parts -> rows to parts.groupBy { it.downloadId } }

    private val viewFilters = combine(filter, query, category) { f, q, c ->
        ViewFilters(f, q, c)
    }

    val state: StateFlow<DownloadsUiState> = combine(
        rowsAndParts,
        container.manager.live,
        viewFilters,
        combine(
            container.manager.pausedAll,
            container.manager.parts,
            container.settings.settings,
            container.manager.waitingForSchedule,
        ) { paused, liveParts, settings, waiting ->
            QueueState(paused, liveParts, settings, waiting)
        },
    ) { rowsAndParts, live, filters, queue ->
        val currentFilter = filters.filter
        val currentQuery = filters.query
        val currentCategory = filters.category
        val (rows, storedParts) = rowsAndParts
        val pausedAll = queue.pausedAll
        val liveParts = queue.parts
        val settings = queue.settings
        val all = rows.map { entity ->
            DownloadItem.from(entity, live[entity.id], liveParts[entity.id] ?: storedParts[entity.id])
        }
        val visible = all
            .filter { matchesFilter(it, currentFilter) && matchesQuery(it, currentQuery) }
            .filter { currentCategory == null || it.category == currentCategory }
            .sortedWith(comparatorFor(settings.sortOrder))

        val completed = all.filter { it.status == DownloadStatus.COMPLETED }
        val active = all.filter { it.status.isActive && it.total > 0 }
        val activeDownloaded = active.sumOf { it.downloaded }
        val activeTotal = active.sumOf { it.total }

        DownloadsUiState(
            items = visible,
            filter = currentFilter,
            category = currentCategory,
            query = currentQuery,
            activeCount = all.count { it.status.isActive || it.status == DownloadStatus.QUEUED },
            totalSpeed = all.filter { it.status.isActive }.sumOf { it.speedBps },
            pausedAll = pausedAll,
            compact = settings.compactList,
            sortOrder = settings.sortOrder,
            confirmDelete = settings.confirmDelete,
            waitingForSchedule = queue.waitingForSchedule,
            queuedCount = all.count { it.status == DownloadStatus.QUEUED },
            completedCount = completed.size,
            completedBytes = completed.sumOf { if (it.total > 0) it.total else it.downloaded },
            activeProgress = if (activeTotal > 0) {
                (activeDownloaded.toFloat() / activeTotal).coerceIn(0f, 1f)
            } else {
                0f
            },
            categoryCounts = all.groupingBy { it.category }.eachCount(),
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun setFilter(value: DownloadFilter) {
        filter.value = value
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setCategory(value: Category?) {
        category.value = if (category.value == value) null else value
    }

    fun setSortOrder(value: SortOrder) = viewModelScope.launch {
        container.settings.setSortOrder(value)
    }

    fun addDownload(url: String, name: String?, category: Category): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return false
        viewModelScope.launch {
            container.manager.enqueue(
                DownloadRequest(
                    url = trimmed,
                    fileName = name?.trim()?.takeIf { it.isNotEmpty() },
                    category = category,
                ),
            )
        }
        return true
    }

    fun pause(id: Long) = viewModelScope.launch { container.manager.pause(id) }

    fun resume(id: Long) = viewModelScope.launch { container.manager.resume(id) }

    fun retry(id: Long) = viewModelScope.launch { container.manager.retry(id) }

    fun cancel(id: Long) = viewModelScope.launch { container.manager.cancel(id) }

    fun delete(id: Long) = viewModelScope.launch {
        _undo.value = container.manager.delete(id, deleteFile = false)
    }

    fun deleteWithFile(id: Long) = viewModelScope.launch {
        container.manager.delete(id, deleteFile = true)
        _undo.value = null
    }

    fun undoDelete() = viewModelScope.launch {
        _undo.value?.let { container.manager.restoreRow(it) }
        _undo.value = null
    }

    fun dismissUndo() {
        _undo.value = null
    }

    fun clearCompleted(deleteFiles: Boolean) = viewModelScope.launch {
        container.manager.clearCompleted(deleteFiles)
    }

    fun deleteAll(deleteFiles: Boolean) = viewModelScope.launch {
        container.manager.deleteAll(deleteFiles)
    }

    fun pauseAll() = viewModelScope.launch { container.manager.pauseAll() }

    fun resumeAll() = viewModelScope.launch { container.manager.resumeAll() }

    private fun matchesFilter(item: DownloadItem, value: DownloadFilter): Boolean = when (value) {
        DownloadFilter.ALL -> true
        DownloadFilter.ACTIVE -> item.status == DownloadStatus.QUEUED ||
            item.status == DownloadStatus.CONNECTING ||
            item.status == DownloadStatus.DOWNLOADING
        DownloadFilter.PAUSED -> item.status == DownloadStatus.PAUSED
        DownloadFilter.DONE -> item.status == DownloadStatus.COMPLETED
        DownloadFilter.FAILED -> item.status == DownloadStatus.FAILED ||
            item.status == DownloadStatus.CANCELED
    }

    private fun matchesQuery(item: DownloadItem, value: String): Boolean {
        if (value.isBlank()) return true
        return item.fileName.contains(value, ignoreCase = true) ||
            item.url.contains(value, ignoreCase = true)
    }

    private fun comparatorFor(order: SortOrder): Comparator<DownloadItem> = when (order) {
        SortOrder.NEWEST -> compareByDescending { it.createdAt }
        SortOrder.OLDEST -> compareBy { it.createdAt }
        SortOrder.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.fileName }
        SortOrder.SIZE -> compareByDescending { it.total }
    }
}
