package com.erfangholami.solidshare.presentation.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.erfangholami.androidsolidservices.host.authorize.CallerIdentity
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.presentation.components.AccountRow
import com.erfangholami.solidshare.presentation.components.AddAccountRow
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.components.SheetActionRow
import com.erfangholami.solidshare.presentation.components.UiErrorBanner
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.sharing.SheetRadioRow
import com.erfangholami.solidshare.presentation.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppAuthorizeScreen(
    caller: CallerIdentity,
    state: AppAuthorizeViewModel.UiState,
    registry: SharedEntityRegistry?,
    onSelectAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onSelectLevel: (AccessLevel) -> Unit,
    onRemoveTarget: (GrantTarget) -> Unit,
    onAddTarget: (String) -> Unit,
    onAllow: () -> Unit,
    onCancel: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickingFolder by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            CallerHeader(caller = caller, reason = state.reason, onCancel = onCancel)

            state.error?.let { error ->
                UiErrorBanner(
                    error = error,
                    onDismiss = onDismissError,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SectionLabel(stringResource(R.string.app_authorize_account_section))
                    state.accounts.forEach { profile ->
                        AccountRow(
                            profile = profile,
                            isActive = profile.webId == state.selectedWebId,
                            onClick = { onSelectAccount(profile.webId) },
                            checkedDescriptionRes = R.string.app_authorize_account_selected,
                        )
                    }
                    AddAccountRow(onClick = onAddAccount)

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SectionLabel(stringResource(R.string.app_authorize_level_section))
                    AccessLevel.entries.forEach { level ->
                        SheetRadioRow(
                            icon = iconFor(level),
                            label = labelFor(level),
                            description = descriptionFor(level),
                            selected = level == state.level,
                            onClick = { onSelectLevel(level) },
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SectionLabel(stringResource(R.string.app_authorize_where_section))
                    if (state.targets.isEmpty()) {
                        Text(
                            text = stringResource(R.string.app_authorize_no_targets),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    state.targets.forEach { target ->
                        TargetRow(
                            target = target,
                            registry = registry,
                            onRemove = { onRemoveTarget(target) }.takeIf { state.targets.size > 1 },
                        )
                    }
                    if (state.selectedWebId != null) {
                        SheetActionRow(
                            icon = Icons.Filled.Add,
                            label = stringResource(R.string.app_access_add_folder),
                            enabled = !state.isSaving,
                            onClick = { pickingFolder = true },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Spacer(Modifier.width(8.dp))
                Button(onClick = onAllow, enabled = state.canGrant) {
                    Text(stringResource(R.string.app_authorize_allow))
                }
            }
        }
    }

    val webId = state.selectedWebId
    if (pickingFolder && webId != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pickingFolder = false },
            sheetState = sheetState,
        ) {
            FolderPicker(
                webId = webId,
                onPick = { folder ->
                    pickingFolder = false
                    onAddTarget(folder)
                },
                onDismiss = { pickingFolder = false },
            )
        }
    }
}

@Composable
private fun CallerHeader(
    caller: CallerIdentity,
    reason: String?,
    onCancel: () -> Unit,
) {
    Column(modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(caller)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = caller.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.app_authorize_wants_access),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
            }
        }
        if (!reason.isNullOrBlank()) {
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp, end = 12.dp),
            )
        }
    }
}

@Composable
private fun AppIcon(caller: CallerIdentity) {
    val icon = caller.icon
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = remember(icon) { icon?.let { runCatching { it.toBitmap() }.getOrNull() } }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
        } else {
            Icon(
                Icons.Filled.Android,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TargetRow(
    target: GrantTarget,
    registry: SharedEntityRegistry?,
    onRemove: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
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
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.app_access_remove_target),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
    )
}

@Preview(showBackground = true, widthDp = 380, heightDp = 780, name = "Consent · folder scope")
@Composable
private fun AppAuthorizeScreenPreview() {
    AppTheme {
        AppAuthorizeScreen(
            caller = CallerIdentity("com.example.notes", "Notes", null),
            state = AppAuthorizeViewModel.UiState(
                accounts = PreviewSamples.profiles("alice", "ben"),
                selectedWebId = PreviewSamples.profiles("alice", "ben").first().webId,
                level = AccessLevel.EDIT,
                targets = listOf(
                    GrantTarget.Resource("https://alice.pod.example/notes/"),
                    GrantTarget.Module("contacts"),
                ),
                reason = "Your notes are kept in your pod under notes/.",
                isLoading = false,
            ),
            registry = null,
            onSelectAccount = {},
            onAddAccount = {},
            onSelectLevel = {},
            onRemoveTarget = {},
            onAddTarget = {},
            onAllow = {},
            onCancel = {},
            onDismissError = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 380, heightDp = 780, name = "Consent · whole pod")
@Composable
private fun AppAuthorizeScreenWholePodPreview() {
    AppTheme {
        AppAuthorizeScreen(
            caller = CallerIdentity("com.example.backup", "Pod Backup", null),
            state = AppAuthorizeViewModel.UiState(
                accounts = PreviewSamples.profiles("alice"),
                selectedWebId = PreviewSamples.profiles("alice").first().webId,
                level = AccessLevel.FULL,
                targets = listOf(GrantTarget.Pod),
                isLoading = false,
            ),
            registry = null,
            onSelectAccount = {},
            onAddAccount = {},
            onSelectLevel = {},
            onRemoveTarget = {},
            onAddTarget = {},
            onAllow = {},
            onCancel = {},
            onDismissError = {},
        )
    }
}
