package com.erfangholami.solidshare.presentation.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.data.repo.notifications.NotificationsBadgeState
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.GivenShare
import com.erfangholami.solidshare.domain.model.PublicProfile
import com.erfangholami.solidshare.domain.model.ReceivedShare
import com.erfangholami.solidshare.domain.model.ShareMode
import com.erfangholami.solidshare.presentation.components.BlockingProgressOverlay
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.components.ProfileAvatar
import com.erfangholami.solidshare.presentation.container.CreateNewFolderDialog
import com.erfangholami.solidshare.presentation.navigation.ContactsRoute
import com.erfangholami.solidshare.presentation.navigation.FileViewerRoute
import com.erfangholami.solidshare.presentation.navigation.MainNavItem
import com.erfangholami.solidshare.presentation.navigation.ManageSharingRoute
import com.erfangholami.solidshare.presentation.navigation.NotificationsRoute
import com.erfangholami.solidshare.presentation.navigation.WalletRoute
import com.erfangholami.solidshare.presentation.notifications.NotificationTab
import com.erfangholami.solidshare.presentation.notifications.TopBarNotificationBell
import com.erfangholami.solidshare.presentation.sharing.HomeModuleCard
import com.erfangholami.solidshare.presentation.sharing.HomeQuickAction
import com.erfangholami.solidshare.presentation.sharing.SharedEntityUi
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.presentation.util.openDownloadedFile
import com.erfangholami.solidshare.presentation.viewer.previewKindFor
import com.erfangholami.solidshare.util.getPickedFileName
import com.erfangholami.solidshare.util.getVisualMediaType
import kotlinx.coroutines.launch

@Immutable
data class HomeState(
    val profile: PublicProfile? = null,
    val sync: HomeSyncStatus = HomeSyncStatus(),
    val inbox: NotificationsBadgeState = NotificationsBadgeState(),
    val quickActions: List<HomeQuickAction> = emptyList(),
    val recentlyOpened: List<ContainerItem> = emptyList(),
    val recentlyChanged: List<ContainerItem> = emptyList(),
    val given: List<GivenShare> = emptyList(),
    val received: List<ReceivedShare> = emptyList(),
    val cards: List<HomeModuleCard> = emptyList(),
    val isOpening: Boolean = false,
)

@Immutable
class HomeActions(
    val onOpen: (Any) -> Unit = {},
    val onOpenTab: (Any) -> Unit = {},
    val onUpload: () -> Unit = {},
    val onNewFolder: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onOpenNotifications: (NotificationTab) -> Unit = {},
    val onOpenFile: (ContainerItem) -> Unit = {},
    val onOpenFileFolder: (ContainerItem) -> Unit = {},
    val onOpenReceived: (ReceivedShare) -> Unit = {},
    val onManageGiven: (resourceUri: String, resourceType: String?) -> Unit = { _, _ -> },
    val onRetrySync: () -> Unit = {},
    val entityUiFor: (String?) -> SharedEntityUi? = { null },
)

@Composable
fun Home(
    viewModel: HomeViewModel,
    shareViewModel: ShareViewModel,
    onOpen: (Any) -> Unit,
    onOpenTab: (Any) -> Unit,
    onScan: () -> Unit,
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val sync by viewModel.syncStatus.collectAsStateWithLifecycle()
    val inbox by viewModel.inbox.collectAsStateWithLifecycle()
    val recentlyOpened by viewModel.recentlyOpened.collectAsStateWithLifecycle()
    val recentlyChanged by viewModel.recentlyChanged.collectAsStateWithLifecycle()
    val isOpening by viewModel.isOpening.collectAsStateWithLifecycle()
    val shareState by shareViewModel.uiState.collectAsStateWithLifecycle()
    val isOpeningShare by shareViewModel.isOpening.collectAsStateWithLifecycle()
    val lostAccessShare by shareViewModel.lostAccessShare.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val openWithChooser = stringResource(R.string.open_with_chooser)
    val noAppMsg = stringResource(R.string.no_app_to_open)
    val viewFilesLabel = stringResource(R.string.home_view_files)

    var showCreateFolderDialog by rememberSaveable { mutableStateOf(false) }
    var existingNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var awaitingShareOpen by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            viewModel.upload(uri, getPickedFileName(context, uri), getVisualMediaType(context, uri))
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshInbox()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeViewModel.Event.OpenFile -> {
                    if (!context.openDownloadedFile(event.file, event.mimeType, openWithChooser)) {
                        scope.launch { snackbarHostState.showSnackbar(noAppMsg) }
                    }
                }

                is HomeViewModel.Event.Message -> scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = event.text,
                        actionLabel = if (event.offerFiles) viewFilesLabel else null,
                    )
                    if (result == SnackbarResult.ActionPerformed) onOpenTab(MainNavItem.Directory)
                }
            }
        }
    }

    HandleShareOpenEvents(
        viewModel = shareViewModel,
        onNavigate = onOpen,
        onNoApp = { scope.launch { snackbarHostState.showSnackbar(noAppMsg) } },
    )

    LaunchedEffect(lostAccessShare) {
        if (lostAccessShare != null) onOpenTab(MainNavItem.Share)
    }

    LaunchedEffect(shareState.error) {
        val error = shareState.error ?: return@LaunchedEffect
        if (!awaitingShareOpen) return@LaunchedEffect
        awaitingShareOpen = false
        shareViewModel.clearError()
        snackbarHostState.showSnackbar(error.summary)
    }

    LaunchedEffect(isOpeningShare) {
        if (!isOpeningShare) awaitingShareOpen = false
    }

    HomeContent(
        state = HomeState(
            profile = profile,
            sync = sync,
            inbox = inbox,
            quickActions = viewModel.quickActions,
            recentlyOpened = recentlyOpened,
            recentlyChanged = recentlyChanged,
            given = shareState.given,
            received = shareState.received,
            cards = viewModel.cards,
            isOpening = isOpening || isOpeningShare,
        ),
        actions = HomeActions(
            onOpen = onOpen,
            onOpenTab = onOpenTab,
            onUpload = { filePickerLauncher.launch("*/*") },
            onNewFolder = {
                scope.launch {
                    existingNames = viewModel.rootFolderNames()
                    showCreateFolderDialog = true
                }
            },
            onScan = onScan,
            onOpenNotifications = { tab -> onOpen(NotificationsRoute(tab)) },
            onOpenFile = { item ->
                if (previewKindFor(item) != null) {
                    onOpen(FileViewerRoute(item))
                } else {
                    viewModel.openFile(item)
                }
            },
            onOpenFileFolder = { item -> shareViewModel.openInContainer(item.identifier) },
            onOpenReceived = { share ->
                awaitingShareOpen = true
                shareViewModel.openReceivedShare(share)
            },
            onManageGiven = { resourceUri, resourceType ->
                onOpen(
                    viewModel.entityUiFor(resourceType)?.manageShareRoute(resourceUri)
                        ?: ManageSharingRoute(resourceUri = resourceUri, canManage = true),
                )
            },
            onRetrySync = viewModel::retrySync,
            entityUiFor = viewModel::entityUiFor,
        ),
        snackbarHostState = snackbarHostState,
    )

    if (showCreateFolderDialog) {
        CreateNewFolderDialog(
            existingNames = existingNames,
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { folderName ->
                showCreateFolderDialog = false
                viewModel.createFolder(folderName)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeState,
    actions: HomeActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.logo),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.home_hub_caption),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    TopBarNotificationBell(
                        onClick = { actions.onOpenNotifications(NotificationTab.ALL) },
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                windowInsets = WindowInsets(0),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                HomeGreeting(state.profile)
                if (!state.sync.isQuiet) {
                    Spacer(Modifier.height(16.dp))
                    SyncStatusStrip(sync = state.sync, onRetry = actions.onRetrySync)
                }
                Spacer(Modifier.height(20.dp))
                QuickActionsRow(items = quickActionItems(state.quickActions, actions))
                Spacer(Modifier.height(20.dp))
                InboxRow(inbox = state.inbox, onOpen = actions.onOpenNotifications)
                Spacer(Modifier.height(12.dp))
                RecentFilesCard(
                    opened = state.recentlyOpened,
                    changed = state.recentlyChanged,
                    onOpenFile = actions.onOpenFile,
                    onOpenFolder = actions.onOpenFileFolder,
                    onSeeAll = { actions.onOpenTab(MainNavItem.Directory) },
                )
                state.cards.forEach { card ->
                    Spacer(Modifier.height(12.dp))
                    HomeHubCard(card = card, onOpen = actions.onOpen)
                }
                Spacer(Modifier.height(12.dp))
                SharingCard(
                    given = state.given,
                    received = state.received,
                    entityUiFor = actions.entityUiFor,
                    onOpenReceived = actions.onOpenReceived,
                    onManageGiven = actions.onManageGiven,
                    onSeeAll = { actions.onOpenTab(MainNavItem.Share) },
                )
                Spacer(Modifier.height(24.dp))
            }
            if (state.isOpening) {
                BlockingProgressOverlay(label = stringResource(R.string.opening))
            }
        }
    }
}

@Composable
private fun quickActionItems(
    moduleActions: List<HomeQuickAction>,
    actions: HomeActions,
): List<QuickActionItem> {
    val items = mutableListOf(
        QuickActionItem(
            icon = Icons.Outlined.UploadFile,
            label = stringResource(R.string.home_action_upload),
            onClick = actions.onUpload,
        ),
        QuickActionItem(
            icon = Icons.Outlined.CreateNewFolder,
            label = stringResource(R.string.home_action_new_folder),
            onClick = actions.onNewFolder,
        ),
        QuickActionItem(
            icon = Icons.Outlined.QrCodeScanner,
            label = stringResource(R.string.home_action_scan),
            onClick = actions.onScan,
        ),
    )
    for (action in moduleActions) {
        items += QuickActionItem(
            icon = action.icon,
            label = stringResource(action.labelRes),
            onClick = { actions.onOpen(action.route) },
        )
    }
    return items
}

@Composable
private fun HomeGreeting(profile: PublicProfile?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val displayName = profile?.givenName?.takeIf { it.isNotBlank() }
                ?: profile?.name?.takeIf { it.isNotBlank() }
            Text(
                text = if (displayName != null) {
                    stringResource(R.string.home_greeting, displayName)
                } else {
                    stringResource(R.string.home_welcome)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        ProfileAvatar(
            webId = profile?.webId,
            displayName = profile?.name,
            size = 48.dp,
        )
    }
}

private fun previewHomeCards(): List<HomeModuleCard> = listOf(
    HomeModuleCard(
        order = 1,
        icon = Icons.Filled.Contacts,
        titleRes = R.string.home_card_contacts_title,
        subtitleRes = R.string.home_card_contacts_subtitle,
        route = ContactsRoute,
    ),
    HomeModuleCard(
        order = 2,
        icon = Icons.Filled.AccountBalanceWallet,
        titleRes = R.string.home_card_wallet_title,
        subtitleRes = R.string.home_card_wallet_subtitle,
        route = WalletRoute(),
    ),
)

private fun previewHomeState(): HomeState = HomeState(
    profile = PreviewSamples.profile(),
    sync = HomeSyncStatus(isOnline = true, pendingCount = 2),
    inbox = NotificationsBadgeState(unreadCount = 2, requestCount = 1),
    recentlyOpened = listOf(PreviewSamples.file()),
    given = listOf(PreviewSamples.givenShare(name = "ben", mode = ShareMode.READ)),
    received = listOf(PreviewSamples.receivedShare(name = "owner", mode = ShareMode.WRITE)),
    cards = previewHomeCards(),
)

@Preview(showBackground = true, widthDp = 360, heightDp = 1400)
@Composable
private fun HomePreview() {
    AppTheme {
        HomeContent(state = previewHomeState(), actions = HomeActions())
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 1400, name = "Home Dark")
@Composable
private fun HomeDarkPreview() {
    AppTheme(isDarkTheme = true) {
        HomeContent(state = previewHomeState(), actions = HomeActions())
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 1000, name = "Home · fresh account")
@Composable
private fun HomeEmptyPreview() {
    AppTheme {
        HomeContent(
            state = HomeState(profile = PreviewSamples.profile(), cards = previewHomeCards()),
            actions = HomeActions(),
        )
    }
}
