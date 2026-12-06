package app.rakhsh.downloader.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rakhsh.downloader.AppContainer
import app.rakhsh.downloader.data.db.DownloadEntity
import app.rakhsh.downloader.data.db.DownloadPartEntity
import app.rakhsh.downloader.data.model.LiveProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailViewModel(
    private val container: AppContainer,
    private val id: Long,
) : ViewModel() {

    val entity: StateFlow<DownloadEntity?> = container.dao.observeById(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val parts: StateFlow<List<DownloadPartEntity>> = container.dao.observeParts(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val live: StateFlow<LiveProgress?> = container.manager.live
        .map { it[id] }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun pause() = viewModelScope.launch { container.manager.pause(id) }

    fun resume() = viewModelScope.launch { container.manager.resume(id) }

    fun retry() = viewModelScope.launch { container.manager.retry(id) }

    fun cancel() = viewModelScope.launch { container.manager.cancel(id) }

    fun delete(deleteFile: Boolean) = viewModelScope.launch {
        container.manager.delete(id, deleteFile)
    }
}
