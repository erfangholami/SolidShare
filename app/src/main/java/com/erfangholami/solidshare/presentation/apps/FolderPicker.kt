package com.erfangholami.solidshare.presentation.apps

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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.presentation.components.UiErrorBanner
import com.erfangholami.solidshare.presentation.sharing.displayNameForUri
import com.erfangholami.solidshare.presentation.theme.AppTheme

/**
 * Picks one container from the account's pod.
 *
 * It browses rather than searches, because a person recognises their own folder by where it sits.
 * Only containers are listed; the whole subtree comes with whichever one is chosen.
 */
@Composable
fun FolderPicker(
    webId: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FolderPickerViewModel = hiltViewModel(),
) {
    LaunchedEffect(webId) { viewModel.start(webId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    FolderPickerContent(
        state = state,
        onOpen = viewModel::open,
        onUp = viewModel::goUp,
        onPick = onPick,
        onDismiss = onDismiss,
        onDismissError = viewModel::clearError,
        modifier = modifier,
    )
}

@Composable
internal fun FolderPickerContent(
    state: FolderPickerViewModel.UiState,
    onOpen: (String) -> Unit,
    onUp: () -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(bottom = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 20.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onUp, enabled = state.canGoUp) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.app_access_folder_up),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_access_pick_folder),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                state.current?.let { here ->
                    Text(
                        text = displayNameForUri(here),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        state.error?.let { error ->
            UiErrorBanner(
                error = error,
                onDismiss = onDismissError,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        HorizontalDivider()

        Box(modifier = Modifier.heightIn(min = 160.dp, max = 320.dp)) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                state.folders.isEmpty() -> Text(
                    text = stringResource(R.string.app_access_no_subfolders),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                )

                else -> LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(state.folders, key = { it }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(folder) }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = displayNameForUri(folder),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { state.current?.let(onPick) },
                enabled = state.current != null && !state.isLoading,
            ) {
                Text(stringResource(R.string.app_access_use_this_folder))
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Folder picker")
@Composable
private fun FolderPickerPreview() {
    AppTheme {
        Surface {
            FolderPickerContent(
                state = FolderPickerViewModel.UiState(
                    webId = "https://alice.pod.example/profile/card#me",
                    roots = listOf("https://alice.pod.example/"),
                    current = "https://alice.pod.example/notes/",
                    folders = listOf(
                        "https://alice.pod.example/notes/2026/",
                        "https://alice.pod.example/notes/archive/",
                    ),
                ),
                onOpen = {},
                onUp = {},
                onPick = {},
                onDismiss = {},
                onDismissError = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Folder picker · empty")
@Composable
private fun FolderPickerEmptyPreview() {
    AppTheme {
        Surface {
            FolderPickerContent(
                state = FolderPickerViewModel.UiState(
                    webId = "https://alice.pod.example/profile/card#me",
                    roots = listOf("https://alice.pod.example/"),
                    current = "https://alice.pod.example/notes/",
                ),
                onOpen = {},
                onUp = {},
                onPick = {},
                onDismiss = {},
                onDismissError = {},
            )
        }
    }
}
