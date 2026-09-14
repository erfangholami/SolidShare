package com.erfangholami.solidshare.presentation.main

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.datamodule.DataModuleRegistry
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.data.repo.notifications.NotificationsBadgeState
import com.erfangholami.solidshare.data.repo.notifications.NotificationsBadgeStore
import com.erfangholami.solidshare.data.repo.outbox.ModuleOutbox
import com.erfangholami.solidshare.data.repo.outbox.OutboxQueue
import com.erfangholami.solidshare.data.repo.outbox.OutboxRepository
import com.erfangholami.solidshare.data.repo.outbox.OutboxTrigger
import com.erfangholami.solidshare.domain.error.AppError
import com.erfangholami.solidshare.domain.error.AppOperation
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.error.rethrowIfCancellation
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.PublicProfile
import com.erfangholami.solidshare.presentation.sharing.HomeModuleCard
import com.erfangholami.solidshare.presentation.sharing.HomeQuickAction
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.sharing.SharedEntityUi
import com.erfangholami.solidshare.util.NetworkMonitor
import com.erfangholami.solidshare.util.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@Immutable
data class HomeSyncStatus(
    val isOnline: Boolean = true,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
) {
    val isQuiet: Boolean
        get() = isOnline && pendingCount == 0 && failedCount == 0
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val fileRepository: FileRepository,
    private val outboxRepository: OutboxRepository,
    private val outboxTrigger: OutboxTrigger,
    private val moduleOutbox: ModuleOutbox,
    private val dataModules: DataModuleRegistry,
    private val badgeStore: NotificationsBadgeStore,
    private val entityRegistry: SharedEntityRegistry,
    private val stringProvider: StringProvider,
    private val errors: ErrorPresenter,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    sealed interface Event {
        data class OpenFile(val file: File, val mimeType: String) : Event
        data class Message(val text: String, val offerFiles: Boolean = false) : Event
    }

    private val webIdFlow: Flow<String> = authRepository.activeWebIdFlow
        .filterNotNull()
        .distinctUntilChanged()

    val profile: StateFlow<PublicProfile?> = authRepository.activeProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val cards: List<HomeModuleCard> = entityRegistry.homeCards()

    val quickActions: List<HomeQuickAction> = entityRegistry.homeQuickActions()

    val inbox: StateFlow<NotificationsBadgeState> = badgeStore.state

    val recentlyOpened: StateFlow<List<ContainerItem>> = webIdFlow
        .flatMapLatest { webId -> fileRepository.observeRecentlyOpened(webId, RECENT_LIMIT) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyChanged: StateFlow<List<ContainerItem>> = webIdFlow
        .flatMapLatest { webId -> fileRepository.observeRecentlyModified(webId, RECENT_LIMIT) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncStatus: StateFlow<HomeSyncStatus> = combine(
        networkMonitor.isOnline,
        webIdFlow.flatMapLatest { webId -> fileRepository.observePendingUris(webId) },
        webIdFlow.flatMapLatest { webId -> fileRepository.observeErrorUris(webId) },
        webIdFlow.flatMapLatest { webId -> modulePendingCount(webId) },
    ) { online, pending, errored, modulePending ->
        HomeSyncStatus(
            isOnline = online,
            pendingCount = pending.size + modulePending,
            failedCount = errored.size,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HomeSyncStatus(isOnline = networkMonitor.currentlyOnline()),
    )

    private val _events = MutableSharedFlow<Event>()
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private val _isOpening = MutableStateFlow(false)
    val isOpening: StateFlow<Boolean> = _isOpening.asStateFlow()

    fun entityUiFor(typeIri: String?): SharedEntityUi? = entityRegistry.forType(typeIri)

    fun refreshInbox() = badgeStore.refresh()

    fun retrySync() {
        outboxTrigger.requestDrain(OutboxQueue.FILES)
        outboxTrigger.requestDrain(OutboxQueue.DATA_MODULES)
    }

    fun openFile(item: ContainerItem) {
        if (item.isContainer || _isOpening.value) return
        viewModelScope.launch {
            _isOpening.value = true
            try {
                val webId = authRepository.getActiveWebId() ?: run {
                    _events.emit(
                        Event.Message(
                            errors.present(AppError.NoActiveAccount, AppOperation.OPEN_FILE).summary,
                        ),
                    )
                    return@launch
                }
                val downloaded = fileRepository.downloadFile(webId, item.identifier)
                runCatching { fileRepository.recordOpened(webId, item.identifier) }
                _events.emit(Event.OpenFile(File(downloaded.path), downloaded.mimeType))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _events.emit(
                    Event.Message(
                        errors.message(e, AppOperation.OPEN_FILE, item.name, item.identifier),
                    ),
                )
            } finally {
                _isOpening.value = false
            }
        }
    }

    fun upload(fileUri: Uri, fileName: String, mimeType: String) {
        viewModelScope.launch {
            val webId = authRepository.getActiveWebId() ?: return@launch
            val root = rootContainer(webId) ?: run {
                _events.emit(
                    Event.Message(
                        errors.present(AppError.NoPodStorage(), AppOperation.UPLOAD_FILE).summary,
                    ),
                )
                return@launch
            }
            runCatching {
                outboxRepository.enqueueUpload(webId, root, fileUri, fileName, mimeType)
            }.onSuccess {
                _events.emit(
                    Event.Message(
                        stringProvider.getString(R.string.home_upload_queued),
                        offerFiles = true,
                    ),
                )
            }.onFailure { e ->
                e.rethrowIfCancellation()
                _events.emit(
                    Event.Message(errors.message(e, AppOperation.UPLOAD_FILE, fileName, root)),
                )
            }
        }
    }

    fun createFolder(folderName: String) {
        viewModelScope.launch {
            val webId = authRepository.getActiveWebId() ?: return@launch
            val root = rootContainer(webId) ?: run {
                _events.emit(
                    Event.Message(
                        errors.present(AppError.NoPodStorage(), AppOperation.CREATE_FOLDER).summary,
                    ),
                )
                return@launch
            }
            runCatching {
                outboxRepository.enqueueCreateFolder(webId, root, folderName)
            }.onSuccess {
                _events.emit(
                    Event.Message(
                        stringProvider.getString(R.string.home_folder_queued),
                        offerFiles = true,
                    ),
                )
            }.onFailure { e ->
                e.rethrowIfCancellation()
                _events.emit(
                    Event.Message(errors.message(e, AppOperation.CREATE_FOLDER, folderName, root)),
                )
            }
        }
    }

    suspend fun rootFolderNames(): Set<String> {
        val webId = authRepository.getActiveWebId() ?: return emptySet()
        val root = rootContainer(webId) ?: return emptySet()
        return runCatching { fileRepository.getCachedContainer(webId, root) }
            .getOrDefault(emptyList())
            .map { item -> runCatching { Uri.decode(item.name) }.getOrDefault(item.name) }
            .toSet()
    }

    private fun modulePendingCount(webId: String): Flow<Int> {
        val counts = dataModules.all().map { module ->
            moduleOutbox.observePendingCount(module.moduleId, webId)
        }
        return if (counts.isEmpty()) flowOf(0) else combine(counts) { values -> values.sum() }
    }

    private suspend fun rootContainer(webId: String): String? =
        runCatching { authRepository.getStorages(webId).firstOrNull() }.getOrNull()

    private companion object {
        const val RECENT_LIMIT = 5
    }
}
