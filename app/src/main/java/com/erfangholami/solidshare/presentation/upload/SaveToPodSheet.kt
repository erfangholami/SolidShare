package com.erfangholami.solidshare.presentation.upload

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.domain.model.PublicProfile
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.components.ProfileAvatar
import com.erfangholami.solidshare.presentation.components.RowDivider
import com.erfangholami.solidshare.presentation.components.UiErrorBanner
import com.erfangholami.solidshare.presentation.container.CreateNewFolderDialog
import com.erfangholami.solidshare.presentation.sharing.shortenWebId
import com.erfangholami.solidshare.presentation.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToPodSheet(
    navController: NavController,
    viewModel: SaveToPodViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateFolder by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(saved) {
        val count = saved ?: return@LaunchedEffect
        navController.previousBackStackEntry
            ?.savedStateHandle
            ?.set(SAVED_TO_POD_COUNT, count)
        navController.popBackStack()
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.dismiss()
            navController.popBackStack()
        },
        sheetState = sheetState,
    ) {
        SaveToPodContent(
            state = state,
            accounts = accounts,
            onSelectAccount = viewModel::selectAccount,
            onOpenFolder = viewModel::open,
            onUp = viewModel::up,
            onCreateFolder = { showCreateFolder = true },
            onSave = viewModel::save,
        )
    }

    if (showCreateFolder) {
        CreateNewFolderDialog(
            existingNames = viewModel.existingNames(),
            onDismiss = { showCreateFolder = false },
            onCreate = { name ->
                showCreateFolder = false
                viewModel.createFolder(name)
            },
        )
    }
}

const val SAVED_TO_POD_COUNT = "saved_to_pod_count"

@Composable
internal fun SaveToPodContent(
    state: SaveToPodViewModel.UiState,
    accounts: List<PublicProfile>,
    onSelectAccount: (String) -> Unit,
    onOpenFolder: (com.erfangholami.solidshare.domain.model.ContainerItem) -> Unit,
    onUp: () -> Unit,
    onCreateFolder: () -> Unit,
    onSave: () -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            text = stringResource(R.string.save_to_pod_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = state.files.singleOrNull()?.name
                ?: pluralStringResource(
                    R.plurals.save_to_pod_files,
                    state.files.size,
                    state.files.size,
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        state.error?.let { error ->
            Spacer(Modifier.height(12.dp))
            UiErrorBanner(error = error, onDismiss = {})
        }

        Spacer(Modifier.height(12.dp))
        AccountSelector(
            accounts = accounts,
            webId = state.webId,
            onSelect = onSelectAccount,
        )
        RowDivider()
        FolderHeader(
            folderName = state.folderName,
            canGoUp = state.canGoUp,
            isLoading = state.isLoading,
            onUp = onUp,
        )

        Box(modifier = Modifier.heightIn(min = 88.dp, max = 320.dp)) {
            if (state.folders.isEmpty()) {
                Text(
                    text = stringResource(
                        if (state.isLoading) R.string.opening else R.string.save_to_pod_no_folders,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(state.folders, key = { it.identifier }) { folder ->
                        FolderRow(name = folder.name, onClick = { onOpenFolder(folder) })
                    }
                }
            }
        }

        RowDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 20.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onCreateFolder, enabled = state.container != null) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.create_new_folder))
            }
            Button(
                onClick = onSave,
                enabled = state.container != null && !state.isSaving && state.files.isNotEmpty(),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(stringResource(R.string.save_to_pod_here))
                }
            }
        }
    }
}

@Composable
private fun AccountSelector(
    accounts: List<PublicProfile>,
    webId: String?,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val active = accounts.firstOrNull { it.webId == webId }
    val canSwitch = accounts.size > 1

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = canSwitch) { expanded = true }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileAvatar(
                webId = webId,
                displayName = active?.name,
                size = 32.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = active?.name?.takeIf { it.isNotBlank() }
                        ?: webId?.let(::shortenWebId)
                        ?: stringResource(R.string.active_account),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.active_account),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canSwitch) {
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = stringResource(R.string.accounts),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { profile ->
                DropdownMenuItem(
                    text = {
                        Text(
                            profile.name?.takeIf { it.isNotBlank() }
                                ?: shortenWebId(profile.webId),
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(profile.webId)
                    },
                )
            }
        }
    }
}

@Composable
private fun FolderHeader(
    folderName: String?,
    canGoUp: Boolean,
    isLoading: Boolean,
    onUp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = if (canGoUp) 4.dp else 20.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canGoUp) {
            IconButton(onClick = onUp) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
        }
        Text(
            text = folderName ?: stringResource(R.string.save_to_pod_my_pod),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun FolderRow(name: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun previewState(): SaveToPodViewModel.UiState = SaveToPodViewModel.UiState(
    files = listOf(
        IncomingFile(
            uri = android.net.Uri.EMPTY,
            name = "holiday.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 2_400_000,
        ),
    ),
    webId = PreviewSamples.WEB_ID,
    trail = listOf("https://alice.solidcommunity.net/"),
    folders = listOf(
        PreviewSamples.folder(),
        PreviewSamples.folder(
            name = "Photos",
            identifier = "https://alice.solidcommunity.net/photos/",
        ),
    ),
    isLoading = false,
)

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SaveToPodContentPreview() {
    AppTheme {
        SaveToPodContent(
            state = previewState(),
            accounts = PreviewSamples.profiles("alice", "ben"),
            onSelectAccount = {},
            onOpenFolder = {},
            onUp = {},
            onCreateFolder = {},
            onSave = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Save to pod · empty folder")
@Composable
private fun SaveToPodEmptyPreview() {
    AppTheme {
        SaveToPodContent(
            state = previewState().copy(folders = emptyList(), trail = listOf("https://a.pod/", "https://a.pod/Docs/")),
            accounts = PreviewSamples.profiles("alice"),
            onSelectAccount = {},
            onOpenFolder = {},
            onUp = {},
            onCreateFolder = {},
            onSave = {},
        )
    }
}
