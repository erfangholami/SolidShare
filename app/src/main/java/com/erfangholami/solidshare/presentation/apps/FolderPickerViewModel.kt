package com.erfangholami.solidshare.presentation.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Browsing an account's pod for one container to grant.
 *
 * Only containers are listed: a grant on a folder covers its whole subtree, and picking a single
 * file is what the pasted-address field is for.
 */
@HiltViewModel
class FolderPickerViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val fileRepository: FileRepository,
    private val errors: ErrorPresenter,
) : ViewModel() {

    data class UiState(
        val webId: String? = null,
        val current: String? = null,
        val roots: List<String> = emptyList(),
        val folders: List<String> = emptyList(),
        val isLoading: Boolean = false,
        val error: UiError? = null,
    ) {
        /** The path from the storage root to [current], for the breadcrumb. */
        val trail: List<String>
            get() {
                val here = current ?: return emptyList()
                val root = roots.firstOrNull { here.startsWith(it) } ?: return listOf(here)
                val rest = here.removePrefix(root).trim('/')
                if (rest.isEmpty()) return listOf(root)
                return rest.split('/').runningFold(root) { acc, segment -> "$acc$segment/" }
            }

        val canGoUp: Boolean get() = trail.size > 1
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun start(webId: String) {
        if (_uiState.value.webId == webId) return
        val roots = authRepository.getStorages(webId)
        _uiState.value = UiState(webId = webId, roots = roots)
        roots.firstOrNull()?.let(::open)
    }

    fun open(containerUrl: String) {
        val webId = _uiState.value.webId ?: return
        loadJob?.cancel()
        _uiState.value = _uiState.value.copy(current = containerUrl, isLoading = true, error = null)
        loadJob = viewModelScope.launch {
            try {
                val folders = fileRepository.getContainerContents(webId, containerUrl)
                    .filter { it.isContainer }
                    .map { it.identifier }
                    .sortedBy { it.lowercase() }
                _uiState.value = _uiState.value.copy(folders = folders, isLoading = false)
            } catch (e: Throwable) {
                e.rethrowIfCancellation()
                _uiState.value = _uiState.value.copy(
                    folders = emptyList(),
                    isLoading = false,
                    error = errors.present(e, AppOperation.OPEN_FOLDER, allowRetry = false),
                )
            }
        }
    }

    fun goUp() {
        val trail = _uiState.value.trail
        if (trail.size > 1) open(trail[trail.size - 2])
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
