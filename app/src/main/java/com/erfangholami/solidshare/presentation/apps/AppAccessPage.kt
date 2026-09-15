package com.erfangholami.solidshare.presentation.apps

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.components.SheetActionRow
import com.erfangholami.solidshare.presentation.components.UiErrorBanner
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.sharing.SheetRadioRow
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.util.formatRelativeTime

@Composable
fun AppAccessPage(
    onBack: () -> Unit,
    viewModel: AppAccessViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.revoked) {
        onBack()
        return
    }

    AppAccessContent(
        state = state,
        registry = viewModel.entityRegistry,
        onBack = onBack,
        onSelectLevel = viewModel::selectLevel,
        onRemoveTarget = viewModel::removeTarget,
        onAddTarget = viewModel::addResourceTarget,
        onRevoke = viewModel::revoke,
        onDismissError = viewModel::clearError,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppAccessContent(
    state: AppAccessViewModel.UiState,
    registry: SharedEntityRegistry?,
    onBack: () -> Unit,
    onSelectLevel: (AccessLevel) -> Unit,
    onRemoveTarget: (GrantTarget) -> Unit,
    onAddTarget: (String) -> Unit,
    onRevoke: () -> Unit,
    onDismissError: () -> Unit,
) {
    var confirmRevoke by remember { mutableStateOf(false) }
    var pickingFolder by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.item?.label ?: stringResource(R.string.app_access_title),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val item = state.item
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                item == null -> Text(
                    text = stringResource(R.string.app_access_gone),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                )

                else -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.error?.let { error ->
                        UiErrorBanner(
                            error = error,
                            onDismiss = onDismissError,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppTile(item, size = 56.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = item.grant.webId,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val granted = formatRelativeTime(item.grant.grantedAt)
                            Text(
                                text = if (!item.isInstalled) {
                                    stringResource(R.string.app_access_not_installed)
                                } else {
                                    granted?.let { stringResource(R.string.app_access_granted_at, it) }.orEmpty()
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.isInstalled) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                        }
                    }

                    HorizontalDivider()

                    SectionHeader(stringResource(R.string.app_authorize_level_section))
                    AccessLevel.entries.forEach { level ->
                        SheetRadioRow(
                            icon = iconFor(level),
                            label = labelFor(level),
                            description = descriptionFor(level),
                            selected = level == item.level,
                            enabled = !state.isSaving,
                            onClick = { onSelectLevel(level) },
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SectionHeader(stringResource(R.string.app_authorize_where_section))
                    item.grant.entries.map { it.target }.distinct().forEach { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = iconFor(target, registry),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = labelFor(target, registry),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = { onRemoveTarget(target) },
                                enabled = !state.isSaving,
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.app_access_remove_target),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    SheetActionRow(
                        icon = Icons.Filled.Add,
                        label = stringResource(R.string.app_access_add_folder),
                        enabled = !state.isSaving,
                        onClick = { pickingFolder = true },
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SheetActionRow(
                        icon = Icons.Outlined.Delete,
                        label = stringResource(R.string.app_access_revoke),
                        enabled = !state.isSaving,
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { confirmRevoke = true },
                    )
                    Spacer(Modifier.padding(vertical = 12.dp))
                }
            }
        }
    }

    if (pickingFolder && state.item != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pickingFolder = false },
            sheetState = sheetState,
        ) {
            FolderPicker(
                webId = state.item.grant.webId,
                onPick = { folder ->
                    pickingFolder = false
                    onAddTarget(folder)
                },
                onDismiss = { pickingFolder = false },
            )
        }
    }

    if (confirmRevoke && state.item != null) {
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.app_access_revoke)) },
            text = { Text(stringResource(R.string.app_access_revoke_confirm, state.item.label)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRevoke = false
                        onRevoke()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.app_access_revoke),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevoke = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Preview(showBackground = true, widthDp = 400, heightDp = 800, name = "Manage app access")
@Composable
private fun AppAccessContentPreview() {
    AppTheme {
        Surface {
            AppAccessContent(
                state = AppAccessViewModel.UiState(
                    item = PreviewSamples.appAccessItem(
                        packageName = "com.example.notes",
                        label = "Notes",
                        level = AccessLevel.EDIT,
                        targets = listOf(
                            GrantTarget.Resource("https://alice.pod.example/notes/"),
                            GrantTarget.Module("contacts"),
                        ),
                    ),
                    isLoading = false,
                ),
                registry = null,
                onBack = {},
                onSelectLevel = {},
                onRemoveTarget = {},
                onAddTarget = {},
                onRevoke = {},
                onDismissError = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 400, name = "Manage · grant gone")
@Composable
private fun AppAccessContentGonePreview() {
    AppTheme {
        Surface {
            AppAccessContent(
                state = AppAccessViewModel.UiState(item = null, isLoading = false),
                registry = null,
                onBack = {},
                onSelectLevel = {},
                onRemoveTarget = {},
                onAddTarget = {},
                onRevoke = {},
                onDismissError = {},
            )
        }
    }
}
