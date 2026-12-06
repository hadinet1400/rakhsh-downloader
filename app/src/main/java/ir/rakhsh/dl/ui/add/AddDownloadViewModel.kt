package ir.rakhsh.dl.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.data.model.Category
import ir.rakhsh.dl.data.model.DownloadRequest
import ir.rakhsh.dl.engine.ErrorCodes
import ir.rakhsh.dl.util.categoryFor
import ir.rakhsh.dl.util.fileNameFromUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the server told us about a link before the user commits to it. */
data class LinkInspection(
    val inspecting: Boolean = false,
    val fileName: String? = null,
    val sizeBytes: Long = -1L,
    val mimeType: String? = null,
    val resumeSupported: Boolean = false,
    val errorCode: String? = null,
) {
    val hasResult: Boolean
        get() = !inspecting && errorCode == null && (sizeBytes > 0 || fileName != null)
}

/** What we know about a link the user just typed. */
data class LinkCheck(
    val duplicate: Boolean = false,
    val existingName: String? = null,
)

class AddDownloadViewModel(private val container: AppContainer) : ViewModel() {

    private val _inspection = MutableStateFlow(LinkInspection())
    val inspection: StateFlow<LinkInspection> = _inspection.asStateFlow()

    private val _duplicate = MutableStateFlow(false)
    val duplicate: StateFlow<Boolean> = _duplicate.asStateFlow()

    private var job: Job? = null

    /** Probes the link the same way the engine will, so the form shows real values. */
    fun inspect(raw: String) {
        val url = raw.trim()
        job?.cancel()

        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _inspection.value = LinkInspection()
            _duplicate.value = false
            return
        }

        job = viewModelScope.launch {
            _inspection.value = LinkInspection(inspecting = true)
            _duplicate.value = runCatching { container.dao.countByUrl(url) > 0 }.getOrDefault(false)
            val settings = container.settings.settings.first()
            val result = runCatching { container.probe.probe(url, settings.userAgent) }
            _inspection.value = result.fold(
                onSuccess = { probed ->
                    LinkInspection(
                        inspecting = false,
                        fileName = probed.fileName ?: fileNameFromUrl(url),
                        sizeBytes = probed.length,
                        mimeType = probed.mimeType,
                        resumeSupported = probed.ranges,
                    )
                },
                onFailure = { error ->
                    LinkInspection(
                        inspecting = false,
                        fileName = fileNameFromUrl(url),
                        errorCode = ErrorCodes.from(error),
                    )
                },
            )
        }
    }

    fun submit(url: String, name: String?, category: Category, priority: Boolean) {
        val trimmed = url.trim()
        viewModelScope.launch {
            container.manager.enqueue(
                DownloadRequest(
                    url = trimmed,
                    fileName = name?.trim()?.takeIf { it.isNotEmpty() },
                    category = category,
                    priority = if (priority) 1 else 0,
                ),
            )
        }
    }

    /** The best category guess we can make before the server answers. */
    fun guessCategory(name: String?): Category =
        name?.let { categoryFor(it) } ?: Category.OTHER
}
