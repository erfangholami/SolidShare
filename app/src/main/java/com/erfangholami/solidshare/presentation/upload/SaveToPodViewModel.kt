package com.erfangholami.solidshare.presentation.upload

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.data.repo.outbox.OutboxRepository
import com.erfangholami.solidshare.domain.error.AppError
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.PublicProfile
import com.erfangholami.solidshare.presentation.sharing.displayNameForUri
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SaveToPodViewModel @Inject constructor(
    private val holder: IncomingFileHolder,
    private val authRepository: AuthRepository,
    private val fileRepository: FileRepository,
    private val outboxRepository: OutboxRepository,
    private val errors: ErrorPresenter,
) : ViewModel() {

    @Immutable
    data class UiState(
        val files: List<IncomingFile> = emptyList(),
        val webId: String? = null,
        val trail: List<String> = emptyList(),
        val folders: List<ContainerItem> = emptyList(),
        val isLoading: Boolean = true,
        val isSaving: Boolean = false,
        val error: UiError? = null,
    ) {
        val container: String? get() = trail.lastOrNull()
        val canGoUp: Boolean get() = trail.size > 1
        val folderName: String? get() = container?.let { displayNameForUri(it) }
    }

    private val _state = MutableStateFlow(UiState(files = holder.peek()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _saved = MutableStateFlow<Int?>(null)

    /** The number of files queued, emitted once the sheet may close. */
    val saved: StateFlow<Int?> = _saved.asStateFlow()

    val accounts: StateFlow<List<PublicProfile>> = authRepository.loggedInProfilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { start(authRepository.getActiveWebId()) }
    }

    fun selectAccount(webId: String) {
        if (webId == _state.value.webId) return
        viewModelScope.launch {
            runCatching { authRepository.setActiveWebId(webId) }
            start(webId)
        }
    }

    private suspend fun start(webId: String?) {
        if (webId == null) {
            _state.value = _state.value.copy(
                isLoading = false,
                error = errors.present(AppError.NoActiveAccount, AppOperation.UPLOAD_FILE),
            )
            return
        }
        val root = runCatching { authRepository.getStorages(webId).firstOrNull() }.getOrNull()
        if (root == null) {
            _state.value = _state.value.copy(
                webId = webId,
                isLoading = false,
                error = errors.present(AppError.NoPodStorage(), AppOperation.UPLOAD_FILE),
            )
            return
        }
        _state.value = _state.value.copy(webId = webId, trail = listOf(root), error = null)
        loadFolder(webId, root)
    }

    fun open(folder: ContainerItem) {
        val webId = _state.value.webId ?: return
        _state.value = _state.value.copy(trail = _state.value.trail + folder.identifier)
        viewModelScope.launch { loadFolder(webId, folder.identifier) }
    }

    fun up() {
        val state = _state.value
        val webId = state.webId ?: return
        if (!state.canGoUp) return
        val trail = state.trail.dropLast(1)
        _state.value = state.copy(trail = trail)
        viewModelScope.launch { loadFolder(webId, trail.last()) }
    }

    fun createFolder(name: String) {
        val state = _state.value
        val webId = state.webId ?: return
        val container = state.container ?: return
        viewModelScope.launch {
            runCatching { outboxRepository.enqueueCreateFolder(webId, container, name) }
                .onFailure { fail(it, AppOperation.CREATE_FOLDER, name) }
            loadFolder(webId, container, refresh = false)
        }
    }

    /** The names already in the chosen folder, so the create-folder dialog can refuse a clash. */
    fun existingNames(): Set<String> = _state.value.folders.map { it.name }.toSet()

    fun save() {
        val state = _state.value
        val webId = state.webId ?: return
        val container = state.container ?: return
        if (state.isSaving || state.files.isEmpty()) return
        _state.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            val taken = runCatching { fileRepository.getCachedContainer(webId, container) }
                .getOrDefault(emptyList())
                .map { it.name }
                .toMutableSet()
            var queued = 0
            for (file in state.files) {
                val name = uniqueName(file.name, taken)
                val enqueued = runCatching {
                    outboxRepository.enqueueUpload(webId, container, file.uri, name, file.mimeType)
                }.onFailure { fail(it, AppOperation.UPLOAD_FILE, file.name) }
                if (enqueued.isSuccess) {
                    taken += name
                    queued++
                }
            }
            _state.value = _state.value.copy(isSaving = false)
            if (queued > 0) {
                holder.clear()
                _saved.value = queued
            }
        }
    }

    fun dismiss() {
        holder.clear()
    }

    private suspend fun loadFolder(webId: String, container: String, refresh: Boolean = true) {
        _state.value = _state.value.copy(isLoading = true)
        val cached = runCatching { fileRepository.getCachedContainer(webId, container) }
            .getOrDefault(emptyList())
        if (cached.isNotEmpty()) publish(container, cached, loading = refresh)
        if (refresh) {
            runCatching { fileRepository.refreshContainer(webId, container) }
            val fresh = runCatching { fileRepository.getCachedContainer(webId, container) }
                .getOrDefault(cached)
            publish(container, fresh, loading = false)
        } else {
            publish(container, cached, loading = false)
        }
    }

    private fun publish(container: String, items: List<ContainerItem>, loading: Boolean) {
        if (_state.value.container != container) return
        _state.value = _state.value.copy(
            folders = items.filter { it.isContainer },
            isLoading = loading,
        )
    }

    private fun fail(throwable: Throwable, operation: AppOperation, subject: String) {
        throwable.rethrowIfCancellation()
        _state.value = _state.value.copy(
            error = errors.present(throwable, operation, subject, allowRetry = false),
        )
    }

}

/**
 * A name no resource in the target folder already uses. An upload is a `PUT`, so reusing a name
 * would replace the file that has it — sharing two photos from a gallery in one go, which often
 * hands over the same name twice, must not end with one of them gone.
 *
 * The number goes before the extension, and only a dot with something before it counts as one, so
 * `.gitignore` is numbered as a whole name rather than as an empty one with a long suffix.
 */
internal fun uniqueName(name: String, taken: Set<String>): String {
    if (name !in taken) return name
    val dot = name.lastIndexOf('.').takeIf { it > 0 }
    val base = if (dot == null) name else name.substring(0, dot)
    val extension = if (dot == null) null else name.substring(dot + 1).takeIf { it.isNotEmpty() }
    var index = 1
    while (true) {
        val candidate = listOfNotNull("$base ($index)", extension).joinToString(".")
        if (candidate !in taken) return candidate
        index++
    }
}
