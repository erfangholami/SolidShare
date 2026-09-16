package com.erfangholami.solidshare.presentation

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.erfangholami.solidshare.domain.error.LocalErrorPresenter
import com.erfangholami.solidshare.presentation.sharing.LocalReceiverPicker
import com.erfangholami.solidshare.domain.model.ThemeMode
import com.erfangholami.solidshare.presentation.navigation.AppNavHost
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.presentation.upload.IncomingFile
import com.erfangholami.solidshare.util.MIME_TYPE_OCTET_STREAM
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var openNotifications by mutableStateOf(false)
    private var openContacts by mutableStateOf(false)
    private var openAddAccount by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        viewModel.handleDeepLink(intent)
        handleIncomingContent(intent)
        if (intent?.getBooleanExtra(EXTRA_OPEN_NOTIFICATIONS, false) == true) {
            openNotifications = true
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_CONTACTS, false) == true) {
            openContacts = true
        }
        if (intent?.getBooleanExtra(EXTRA_ADD_ACCOUNT, false) == true) {
            openAddAccount = true
        }
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val pendingShareLink by viewModel.pendingShareLink.collectAsStateWithLifecycle()
            val pendingModuleRoute by viewModel.pendingModuleRoute.collectAsStateWithLifecycle()
            val isDarkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            AppTheme(isDarkTheme = isDarkTheme) {
                CompositionLocalProvider(
                    LocalReceiverPicker provides viewModel.receiverPicker,
                    LocalErrorPresenter provides viewModel.errorPresenter,
                ) {
                    AppNavHost(
                        openNotifications = openNotifications,
                        onOpenNotificationsHandled = { openNotifications = false },
                        openContacts = openContacts,
                        onOpenContactsHandled = { openContacts = false },
                        openAddAccount = openAddAccount,
                        onAddAccountHandled = { openAddAccount = false },
                        pendingShareLink = pendingShareLink,
                        onShareLinkHandled = { viewModel.consumePendingShareLink() },
                        pendingModuleRoute = pendingModuleRoute,
                        onModuleRouteHandled = { viewModel.consumePendingModuleRoute() },
                        moduleGraphs = viewModel.moduleGraphs,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.handleDeepLink(intent)
        handleIncomingContent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NOTIFICATIONS, false)) {
            openNotifications = true
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_CONTACTS, false)) {
            openContacts = true
        }
        if (intent.getBooleanExtra(EXTRA_ADD_ACCOUNT, false)) {
            openAddAccount = true
        }
    }

    /**
     * Anything another app hands over: a pass file becomes a ticket, everything else is offered
     * to the pod. Only a small single file is read here, because that read exists solely to let a
     * data module recognise its own format — the upload itself streams from the URI later, so a
     * large video never passes through memory.
     */
    private fun handleIncomingContent(intent: Intent?) {
        intent ?: return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            return
        }
        val uris = incomingUris(intent)
        if (uris.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            val files = uris.mapNotNull { describe(it) }
            if (files.isEmpty()) return@launch
            val probe = files.singleOrNull()
                ?.takeIf { it.sizeBytes == null || it.sizeBytes <= MAX_MODULE_PROBE_BYTES }
            val bytes = probe?.let { file ->
                runCatching {
                    contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
                }.getOrNull()?.takeIf { it.size <= MAX_MODULE_PROBE_BYTES }
            }
            withContext(Dispatchers.Main) {
                val claimed = bytes != null && viewModel.handleIncomingFile(bytes, probe.name)
                if (!claimed) viewModel.offerUpload(files)
            }
        }
    }

    private fun incomingUris(intent: Intent): List<Uri> = when (intent.action) {
        Intent.ACTION_VIEW ->
            listOfNotNull(intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" })

        Intent.ACTION_SEND ->
            listOfNotNull(
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java),
            )

        Intent.ACTION_SEND_MULTIPLE ->
            IntentCompat.getParcelableArrayListExtra(
                intent,
                Intent.EXTRA_STREAM,
                Uri::class.java,
            ).orEmpty().take(MAX_INCOMING_FILES)

        else -> emptyList()
    }

    /**
     * Reads what the provider will tell us about [uri], or `null` when it will not.
     *
     * Every question asked of a foreign provider can fail — the grant that arrived with the intent
     * may already be gone — so a file that cannot describe itself is dropped rather than offered
     * with invented details.
     */
    private fun describe(uri: Uri): IncomingFile? {
        val name = displayName(uri)?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: return null
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull()
            ?: MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: MIME_TYPE_OCTET_STREAM
        return IncomingFile(uri, name, mimeType, fileSize(uri))
    }

    private fun displayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            val queried = runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
                    }
            }
            if (queried.isFailure) return null
            queried.getOrNull()?.let { return it }
        }
        return uri.lastPathSegment
    }

    private fun fileSize(uri: Uri): Long? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst() && index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
        }
    }.getOrNull()

    companion object {
        const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"
        const val EXTRA_OPEN_CONTACTS = "open_contacts"
        const val EXTRA_ADD_ACCOUNT = "add_account"
        private const val MAX_MODULE_PROBE_BYTES = 8L * 1024 * 1024
        private const val MAX_INCOMING_FILES = 25
    }
}
