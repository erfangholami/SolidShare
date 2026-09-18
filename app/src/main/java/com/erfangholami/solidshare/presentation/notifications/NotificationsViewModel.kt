package com.erfangholami.solidshare.presentation.notifications

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.data.repo.notifications.NotificationsBadgeStore
import com.erfangholami.solidshare.data.repo.notifications.NotificationsRepository
import com.erfangholami.solidshare.data.repo.settings.SettingsRepository
import com.erfangholami.solidshare.data.repo.sharing.SharingRepository
import com.erfangholami.solidshare.domain.error.AppError
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.UiError
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import com.erfangholami.solidshare.domain.model.AccessGrantDirection
import com.erfangholami.solidshare.domain.model.NotificationItem
import com.erfangholami.solidshare.domain.model.NotificationKind
import com.erfangholami.solidshare.domain.model.ShareMode
import com.erfangholami.solidshare.domain.model.ShareRequest
import com.erfangholami.solidshare.presentation.navigation.NotificationsRoute
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.sharing.SharedEntityUi
import com.erfangholami.solidshare.presentation.sharing.displayNameForUri
import com.erfangholami.solidshare.presentation.sharing.isContainerUri
import com.erfangholami.solidshare.presentation.sharing.shareModeLabelRes
import com.erfangholami.solidshare.util.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import javax.inject.Inject

@Keep
enum class NotificationTab { ALL, UNREAD, REQUESTS }

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val stringProvider: StringProvider,
    private val authRepository: AuthRepository,
    private val notificationsRepository: NotificationsRepository,
    private val sharingRepository: SharingRepository,
    private val settingsRepository: SettingsRepository,
    private val fileRepository: FileRepository,
    private val badgeStore: NotificationsBadgeStore,
    private val entityRegistry: SharedEntityRegistry,
    private val errors: ErrorPresenter,
) : ViewModel() {

    data class Row(
        val item: NotificationItem,
        val alreadyGranted: Boolean,
        val isUnread: Boolean = false,
    )

    @Immutable
    data class UiState(
        val rows: List<Row> = emptyList(),
        val selectedTab: NotificationTab = NotificationTab.ALL,
        val pendingUris: Set<String> = emptySet(),
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val isOpening: Boolean = false,
        val infoMessage: String? = null,
        val error: UiError? = null,
    )

    sealed interface OpenEvent {
        data class OpenFile(val file: File, val mimeType: String) : OpenEvent
        data class BrowseContainer(val containerUrl: String, val ownerWebId: String) : OpenEvent
        data class OpenEntity(val route: Any) : OpenEvent
    }

    fun entityUiFor(typeIri: String?): SharedEntityUi? = entityRegistry.forType(typeIri)

    private val initialTab: NotificationTab = savedStateHandle.toRoute<NotificationsRoute>().tab

    private val _uiState = MutableStateFlow(UiState(selectedTab = initialTab))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _openEvent = MutableSharedFlow<OpenEvent>()
    val openEvent: SharedFlow<OpenEvent> = _openEvent.asSharedFlow()

    private var currentWebId: String? = null
    private var loadJob: Job? = null
    private val ensuredInboxes = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            authRepository.activeWebIdFlow
                .filterNotNull()
                .distinctUntilChanged()
                .collect { webId ->
                    val isSwitch = currentWebId != null && currentWebId != webId
                    currentWebId = webId
                    if (isSwitch) _uiState.value = UiState(selectedTab = initialTab)
                    load(webId, isRefresh = false)
                }
        }
    }

    fun refresh() {
        val webId = currentWebId ?: return
        load(webId, isRefresh = true)
    }

    fun selectTab(tab: NotificationTab) {
        _uiState.value = _uiState.value.copy(selectedTab = tab)
    }

    fun openResource(item: NotificationItem) {
        if (_uiState.value.isOpening) return
        val webId = currentWebId ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isOpening = true)
            try {
                val entityUi = entityRegistry.forType(item.resourceType)
                if (entityUi != null) {
                    fileRepository.probeAccess(webId, item.resourceUri)
                    _openEvent.emit(
                        OpenEvent.OpenEntity(
                            entityUi.receivedShareRoute(item.resourceUri, item.counterpartWebId),
                        ),
                    )
                } else if (isContainerUri(item.resourceUri)) {
                    fileRepository.probeAccess(webId, item.resourceUri)
                    _openEvent.emit(
                        OpenEvent.BrowseContainer(item.resourceUri, item.counterpartWebId),
                    )
                } else {
                    val downloaded = fileRepository.downloadFile(webId, item.resourceUri)
                    _openEvent.emit(OpenEvent.OpenFile(File(downloaded.path), downloaded.mimeType))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = errors.present(
                        e,
                        AppOperation.OPEN_SHARED_ITEM,
                        subject = displayNameForUri(item.resourceUri),
                        origin = item.resourceUri,
                        allowRetry = false,
                    ),
                )
            } finally {
                _uiState.value = _uiState.value.copy(isOpening = false)
            }
        }
    }

    private fun load(webId: String, isRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = !isRefresh,
                isRefreshing = isRefresh,
                error = null,
            )
            try {
                ensureInbox(webId)
                val items = notificationsRepository.listFeed(webId)
                val lastSeen = settingsRepository.getNotificationsLastSeen(webId).first()
                val grantedRequestKeys = sharingRepository.getAccessGrants(webId)
                    .filter { it.direction == AccessGrantDirection.GIVEN }
                    .map { requestKey(it.counterpartWebId, it.resourceUri) }
                    .toSet()
                val rows = items.map { item ->
                    Row(
                        item = item,
                        alreadyGranted = item.kind == NotificationKind.ACCESS_REQUEST &&
                                requestKey(
                                    item.counterpartWebId,
                                    item.resourceUri
                                ) in grantedRequestKeys,
                        isUnread = isUnread(item.publishedAt, lastSeen),
                    )
                }.sortedByDescending { it.actionNeeded() }
                _uiState.value = _uiState.value.copy(
                    rows = rows,
                    isLoading = false,
                    isRefreshing = false,
                )
                markSeen(webId, items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isRefreshing = false,
                    error = errors.present(e, AppOperation.LOAD_NOTIFICATIONS, allowRetry = false),
                )
            }
        }
    }

    fun accept(item: NotificationItem) {
        val webId = currentWebId ?: return
        val request = item.toShareRequest() ?: return
        viewModelScope.launch {
            markPending(item.id, true)
            try {
                sharingRepository.acceptShareRequest(webId, request)
                removeFromInboxAndState(webId, item.id)
                _uiState.value = _uiState.value.copy(
                    infoMessage = stringProvider.getString(
                        R.string.notif_granted_access,
                        stringProvider.getString(shareModeLabelRes(request.requestedMode)),
                    ),
                )
                load(webId, isRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = errors.present(
                        e,
                        AppOperation.ANSWER_ACCESS_REQUEST,
                        subject = item.counterpartWebId,
                        origin = item.resourceUri,
                        allowRetry = false,
                    ),
                )
            } finally {
                markPending(item.id, false)
            }
        }
    }

    fun reject(item: NotificationItem, reason: String?) {
        val webId = currentWebId ?: return
        val request = item.toShareRequest() ?: return
        viewModelScope.launch {
            markPending(item.id, true)
            try {
                sharingRepository.rejectShareRequest(webId, request, reason)
                removeFromInboxAndState(webId, item.id)
                _uiState.value =
                    _uiState.value.copy(infoMessage = stringProvider.getString(R.string.notif_request_rejected))
                load(webId, isRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = errors.present(
                        e,
                        AppOperation.ANSWER_ACCESS_REQUEST,
                        subject = item.counterpartWebId,
                        origin = item.resourceUri,
                        allowRetry = false,
                    ),
                )
            } finally {
                markPending(item.id, false)
            }
        }
    }

    fun dismiss(item: NotificationItem) {
        val webId = currentWebId ?: return
        viewModelScope.launch {
            markPending(item.id, true)
            try {
                notificationsRepository.deleteNotification(webId, item.id)
                _uiState.value = _uiState.value.copy(
                    rows = _uiState.value.rows.filterNot { it.item.id == item.id },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = errors.present(e, AppOperation.DELETE_NOTIFICATION, allowRetry = false),
                )
            } finally {
                markPending(item.id, false)
            }
        }
    }

    private suspend fun removeFromInboxAndState(webId: String, id: String) {
        runCatching { notificationsRepository.deleteNotification(webId, id) }
        _uiState.value = _uiState.value.copy(
            rows = _uiState.value.rows.filterNot { it.item.id == id },
        )
    }

    private suspend fun ensureInbox(webId: String) {
        if (webId in ensuredInboxes) return
        runCatching { notificationsRepository.ensureInbox(webId) }
            .onSuccess { ensuredInboxes.add(webId) }
            .onFailure { e ->
                e.rethrowIfCancellation()
                _uiState.value = _uiState.value.copy(
                    error = errors.present(e, AppOperation.LOAD_NOTIFICATIONS, allowRetry = false),
                )
            }
    }

    private suspend fun markSeen(webId: String, items: List<NotificationItem>) {
        try {
            badgeStore.markSeen(webId, items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                error = errors.present(e, AppOperation.LOAD_NOTIFICATIONS, allowRetry = false),
            )
        }
    }

    fun showNotice(message: String) {
        _uiState.value = _uiState.value.copy(infoMessage = message)
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(infoMessage = null)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private fun markPending(id: String, pending: Boolean) {
        val current = _uiState.value.pendingUris
        _uiState.value = _uiState.value.copy(
            pendingUris = if (pending) current + id else current - id,
        )
    }

    private fun Row.actionNeeded(): Boolean =
        item.kind == NotificationKind.ACCESS_REQUEST && !alreadyGranted

    private fun NotificationItem.toShareRequest(): ShareRequest? {
        val uri = requestUri ?: return null
        return ShareRequest(
            requestUri = uri,
            requesterWebId = counterpartWebId,
            resourceUri = resourceUri,
            requestedMode = mode ?: ShareMode.READ,
            summary = summary,
            publishedAt = publishedAt,
        )
    }

    private fun requestKey(counterpartWebId: String, resourceUri: String): String =
        "$counterpartWebId|$resourceUri"

    private fun isUnread(publishedAt: String?, lastSeenIso: String?): Boolean {
        val published = parseInstantOrNull(publishedAt)
        val lastSeen = parseInstantOrNull(lastSeenIso)
        return when {
            published == null -> lastSeen == null
            lastSeen == null -> true
            else -> published.isAfter(lastSeen)
        }
    }

    private fun parseInstantOrNull(iso: String?): Instant? =
        iso?.let { runCatching { Instant.parse(it) }.getOrNull() }
}
