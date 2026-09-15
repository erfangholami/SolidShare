package com.erfangholami.solidshare.presentation.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erfangholami.androidsolidservices.host.authorize.AuthorizeProtocol
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AccessRequest
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.data.repo.apps.AppGrantRepository
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import com.erfangholami.solidshare.domain.model.PublicProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppAuthorizeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val appGrantRepository: AppGrantRepository,
    private val errors: ErrorPresenter,
) : ViewModel() {

    data class UiState(
        val accounts: List<PublicProfile> = emptyList(),
        val selectedWebId: String? = null,
        val level: AccessLevel = AccessRequest.DEFAULT.level,
        val targets: List<GrantTarget> = emptyList(),
        val reason: String? = null,
        val isLoading: Boolean = true,
        val isSaving: Boolean = false,
        val error: UiError? = null,
    ) {
        val canGrant: Boolean
            get() = selectedWebId != null && targets.isNotEmpty() && !isSaving
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var request: AccessRequest = AccessRequest.DEFAULT
    private var started = false

    fun start(request: AccessRequest) {
        if (started) return
        started = true
        this.request = request
        _uiState.value = _uiState.value.copy(level = request.level, reason = request.reason)
        observeAccounts()
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            authRepository.loggedInProfilesFlow.collect { profiles ->
                val current = _uiState.value
                val selected = current.selectedWebId
                    ?.takeIf { chosen -> profiles.any { it.webId == chosen } }
                    ?: authRepository.getActiveWebId()?.takeIf { chosen -> profiles.any { it.webId == chosen } }
                    ?: profiles.firstOrNull()?.webId

                _uiState.value = current.copy(
                    accounts = profiles,
                    selectedWebId = selected,
                    isLoading = false,
                )
                if (selected != null && selected != current.selectedWebId) resolveTargets(selected)
            }
        }
    }

    fun selectAccount(webId: String) {
        if (_uiState.value.selectedWebId == webId) return
        _uiState.value = _uiState.value.copy(selectedWebId = webId)
        resolveTargets(webId)
    }

    fun selectLevel(level: AccessLevel) {
        _uiState.value = _uiState.value.copy(level = level)
    }

    fun removeTarget(target: GrantTarget) {
        _uiState.value = _uiState.value.copy(targets = _uiState.value.targets - target)
    }

    /** Adds a container the user picked, replacing a whole-pod entry it would be covered by. */
    fun addTarget(containerUri: String) {
        val target = GrantTarget.Resource(containerUri)
        val current = _uiState.value.targets
        if (current.contains(target)) return
        _uiState.value = _uiState.value.copy(targets = current + target)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun grant(packageName: String, appLabel: String, onGranted: (String, AppGrant) -> Unit) {
        val state = _uiState.value
        val webId = state.selectedWebId ?: return
        if (state.targets.isEmpty()) return

        _uiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val grant = appGrantRepository.grant(
                    packageName = packageName,
                    webId = webId,
                    appLabel = appLabel,
                    level = state.level,
                    targets = state.targets,
                )
                onGranted(webId, grant)
            } catch (e: Throwable) {
                e.rethrowIfCancellation()
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    error = errors.present(e, AppOperation.CHANGE_APP_ACCESS, allowRetry = false),
                )
            }
        }
    }

    private fun resolveTargets(webId: String) {
        val storages = authRepository.getStorages(webId)
        _uiState.value = _uiState.value.copy(
            targets = AuthorizeProtocol.entriesFor(request, storages).map { it.target },
        )
    }
}
