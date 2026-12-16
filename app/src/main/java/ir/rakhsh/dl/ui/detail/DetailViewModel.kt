package ir.rakhsh.dl.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.data.db.DownloadEntity
import ir.rakhsh.dl.data.db.DownloadPartEntity
import ir.rakhsh.dl.data.model.LiveProgress
import ir.rakhsh.dl.util.Checksum
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** State of the optional integrity check for a finished file. */
sealed interface ChecksumState {
    data object Idle : ChecksumState
    data object Running : ChecksumState
    data class Done(val md5: String?, val sha256: String?) : ChecksumState
}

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

    private val _checksum = MutableStateFlow<ChecksumState>(ChecksumState.Idle)
    val checksum: StateFlow<ChecksumState> = _checksum.asStateFlow()

    fun pause() = viewModelScope.launch { container.manager.pause(id) }

    fun resume() = viewModelScope.launch { container.manager.resume(id) }

    fun retry() = viewModelScope.launch { container.manager.retry(id) }

    fun cancel() = viewModelScope.launch { container.manager.cancel(id) }

    /** Flips the per-download "Wi-Fi only" / "charging only" waits. */
    fun setWaitFlags(wifiOnly: Boolean, chargeOnly: Boolean) = viewModelScope.launch {
        container.manager.setWaitFlags(id, wifiOnly, chargeOnly)
    }

    /** Saves the per-download server profile; the next connection uses it. */
    fun saveProfile(userAgent: String?, referer: String?, cookies: String?) =
        viewModelScope.launch {
            container.dao.updateProfile(
                id = id,
                userAgent = userAgent?.takeIf { it.isNotBlank() },
                referer = referer?.takeIf { it.isNotBlank() },
                cookies = cookies?.takeIf { it.isNotBlank() },
            )
        }

    fun delete(deleteFile: Boolean) = viewModelScope.launch {
        container.manager.delete(id, deleteFile)
    }

    /** Computes both digests once, on demand; a large file is read only when the user asks. */
    fun computeChecksum() {
        if (_checksum.value is ChecksumState.Running) return
        val location = entity.value?.localPath ?: return
        _checksum.value = ChecksumState.Running
        viewModelScope.launch {
            val md5 = Checksum.md5(container.context, location)
            val sha256 = Checksum.sha256(container.context, location)
            _checksum.value = ChecksumState.Done(md5, sha256)
        }
    }
}
