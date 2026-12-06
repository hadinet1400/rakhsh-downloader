package app.rakhsh.downloader.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rakhsh.downloader.AppContainer
import app.rakhsh.downloader.data.model.Category
import app.rakhsh.downloader.data.model.DownloadItem
import app.rakhsh.downloader.data.model.DownloadRequest
import app.rakhsh.downloader.data.model.DownloadStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DownloadFilter { ALL, ACTIVE, PAUSED, DONE, FAILED }

data class DownloadsUiState(
    val items: List<DownloadItem> = emptyList(),
    val filter: DownloadFilter = DownloadFilter.ALL,
    val query: String = "",
    val activeCount: Int = 0,
    val totalSpeed: Long = 0,
    val pausedAll: Boolean = false,
    val loading: Boolean = true,
)

class DownloadsViewModel(private val container: AppContainer) : ViewModel() {

    private val filter = MutableStateFlow(DownloadFilter.ALL)
    private val query = MutableStateFlow("")

    val state: StateFlow<DownloadsUiState> = combine(
        container.dao.observeAll(),
        container.manager.live,
        filter,
        query,
        container.manager.pausedAll,
    ) { rows, live, currentFilter, currentQuery, pausedAll ->
        val all = rows.map { DownloadItem.from(it, live[it.id]) }
        val visible = all.filter { matchesFilter(it, currentFilter) && matchesQuery(it, currentQuery) }
        DownloadsUiState(
            items = visible,
            filter = currentFilter,
            query = currentQuery,
            activeCount = all.count { it.status.isActive || it.status == DownloadStatus.QUEUED },
            totalSpeed = all.filter { it.status.isActive }.sumOf { it.speedBps },
            pausedAll = pausedAll,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun setFilter(value: DownloadFilter) {
        filter.value = value
    }

    fun setQuery(value: String) {
        query.value = value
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

    fun delete(id: Long) = viewModelScope.launch { container.manager.delete(id, deleteFile = false) }

    fun deleteWithFile(id: Long) = viewModelScope.launch { container.manager.delete(id, deleteFile = true) }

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
}
