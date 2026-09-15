package com.erfangholami.solidshare.presentation.apps

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.data.repo.apps.AppGrantRepository
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import com.erfangholami.solidshare.presentation.navigation.AppAccessRoute
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppAccessViewModel @Inject constructor(
    application: Application,
    private val authRepository: AuthRepository,
    private val appGrantRepository: AppGrantRepository,
    private val errors: ErrorPresenter,
    val entityRegistry: SharedEntityRegistry,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    data class UiState(
        val item: AppAccessItem? = null,
        val isLoading: Boolean = true,
        val isSaving: Boolean = false,
        val revoked: Boolean = false,
        val error: UiError? = null,
    )

    private val packageName: String = savedStateHandle.toRoute<AppAccessRoute>().packageName

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        observeGrant()
    }

    private fun observeGrant() {
        viewModelScope.launch {
            val webId = authRepository.getActiveWebId()
            if (webId == null) {
                _uiState.value = _uiState.value.copy(isLoading = false)
                return@launch
            }
            val packageManager = getApplication<Application>().packageManager
            appGrantRepository.observeGrants(webId).collect { grants ->
                val grant = grants.firstOrNull { it.packageName == packageName }
                _uiState.value = _uiState.value.copy(
                    item = grant?.toItem(packageManager),
                    isLoading = false,
                    revoked = _uiState.value.revoked || (grant == null && _uiState.value.item != null),
                )
            }
        }
    }

    fun selectLevel(level: AccessLevel) {
        val current = _uiState.value.item ?: return
        write(level, current.grant.entries.map { it.target })
    }

    fun removeTarget(target: GrantTarget) {
        val current = _uiState.value.item ?: return
        val remaining = current.grant.entries.map { it.target } - target
        if (remaining.isEmpty()) {
            revoke()
        } else {
            write(current.level, remaining)
        }
    }

    fun addResourceTarget(uri: String) {
        val current = _uiState.value.item ?: return
        val trimmed = uri.trim()
        if (trimmed.isBlank() || !trimmed.startsWith("http")) return
        val targets = current.grant.entries.map { it.target } + GrantTarget.Resource(trimmed)
        write(current.level, targets)
    }

    fun revoke() {
        val webId = _uiState.value.item?.grant?.webId ?: return
        _uiState.value = _uiState.value.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                appGrantRepository.revoke(packageName, webId)
                _uiState.value = _uiState.value.copy(isSaving = false, revoked = true)
            } catch (e: Throwable) {
                e.rethrowIfCancellation()
                fail(e, AppOperation.REVOKE_APP_ACCESS)
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private fun write(level: AccessLevel, targets: List<GrantTarget>) {
        val current = _uiState.value.item ?: return
        _uiState.value = _uiState.value.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                appGrantRepository.grant(
                    packageName = packageName,
                    webId = current.grant.webId,
                    appLabel = current.grant.appLabel,
                    level = level,
                    targets = targets,
                )
                _uiState.value = _uiState.value.copy(isSaving = false)
            } catch (e: Throwable) {
                e.rethrowIfCancellation()
                fail(e, AppOperation.CHANGE_APP_ACCESS)
            }
        }
    }

    private fun fail(throwable: Throwable, operation: AppOperation) {
        _uiState.value = _uiState.value.copy(
            isSaving = false,
            error = errors.present(throwable, operation, allowRetry = false),
        )
    }
}
