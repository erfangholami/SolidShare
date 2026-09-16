package com.erfangholami.solidshare.presentation

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erfangholami.solidshare.presentation.navigation.NavGraphRegistry
import com.erfangholami.solidshare.presentation.navigation.NavGraphContributor
import com.erfangholami.solidshare.presentation.sharing.ReceiverPickerRegistry
import com.erfangholami.solidshare.presentation.sharing.ScanRouter
import com.erfangholami.solidshare.presentation.sharing.ReceiverPickerContributor
import com.erfangholami.solidshare.presentation.navigation.SaveToPodRoute
import com.erfangholami.solidshare.presentation.upload.IncomingFile
import com.erfangholami.solidshare.presentation.upload.IncomingFileHolder
import com.erfangholami.solidshare.data.repo.settings.SettingsRepository
import com.erfangholami.solidshare.data.repo.sharing.SharingRepository
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.model.ParsedShareLink
import com.erfangholami.solidshare.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    receiverPickers: ReceiverPickerRegistry,
    navGraphs: NavGraphRegistry,
    val errorPresenter: ErrorPresenter,
    private val sharingRepository: SharingRepository,
    private val scanRouter: ScanRouter,
    private val incomingFiles: IncomingFileHolder,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val receiverPicker: ReceiverPickerContributor? = receiverPickers.preferred()

    val moduleGraphs: Set<NavGraphContributor> = navGraphs.all()

    val themeMode: StateFlow<ThemeMode> = settingsRepository.getSettingPreferences()
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    private val _pendingShareLink = MutableStateFlow<ParsedShareLink?>(null)
    val pendingShareLink: StateFlow<ParsedShareLink?> = _pendingShareLink.asStateFlow()

    private val _pendingModuleRoute = MutableStateFlow<Any?>(null)
    val pendingModuleRoute: StateFlow<Any?> = _pendingModuleRoute.asStateFlow()

    fun handleDeepLink(intent: Intent?) {
        val raw = intent?.data?.toString() ?: return
        parseRawLink(raw)
    }

    private fun parseRawLink(raw: String) {
        sharingRepository.parseDeepLink(raw)?.let {
            _pendingShareLink.value = it
            return
        }
        scanRouter.route(raw)?.let {
            _pendingModuleRoute.value = it
        }
    }

    /**
     * Offers [bytes] to the data modules — a pass file becomes a ticket rather than a plain
     * upload. Returns whether one claimed it, so the caller can fall back to saving the file to
     * the pod instead.
     */
    fun handleIncomingFile(bytes: ByteArray, fileName: String? = null): Boolean {
        val route = scanRouter.routeContent(bytes, fileName) ?: return false
        _pendingModuleRoute.value = route
        return true
    }

    /** Asks the user where on their pod to put files another app shared with Solid Share. */
    fun offerUpload(files: List<IncomingFile>) {
        if (files.isEmpty()) return
        incomingFiles.stash(files)
        _pendingModuleRoute.value = SaveToPodRoute
    }

    fun consumePendingShareLink() {
        _pendingShareLink.value = null
    }

    fun consumePendingModuleRoute() {
        _pendingModuleRoute.value = null
    }
}
