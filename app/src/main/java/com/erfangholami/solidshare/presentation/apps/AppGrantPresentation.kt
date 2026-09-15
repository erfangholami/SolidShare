package com.erfangholami.solidshare.presentation.apps

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.sharing.displayNameForUri

@Composable
internal fun labelFor(level: AccessLevel): String = stringResource(
    when (level) {
        AccessLevel.VIEW -> R.string.app_access_level_view
        AccessLevel.ADD -> R.string.app_access_level_add
        AccessLevel.EDIT -> R.string.app_access_level_edit
        AccessLevel.FULL -> R.string.app_access_level_full
    },
)

@Composable
internal fun descriptionFor(level: AccessLevel): String = stringResource(
    when (level) {
        AccessLevel.VIEW -> R.string.app_access_level_view_detail
        AccessLevel.ADD -> R.string.app_access_level_add_detail
        AccessLevel.EDIT -> R.string.app_access_level_edit_detail
        AccessLevel.FULL -> R.string.app_access_level_full_detail
    },
)

internal fun iconFor(level: AccessLevel): ImageVector = when (level) {
    AccessLevel.VIEW -> Icons.Filled.Visibility
    AccessLevel.ADD -> Icons.Filled.PlaylistAdd
    AccessLevel.EDIT -> Icons.Filled.Edit
    AccessLevel.FULL -> Icons.Filled.AdminPanelSettings
}

/**
 * A target as the user reads it. A module is named by whichever feature owns it, through the
 * registry, so this file never knows that "contacts" is Contacts.
 */
@Composable
internal fun labelFor(target: GrantTarget, registry: SharedEntityRegistry?): String = when (target) {
    GrantTarget.Pod -> stringResource(R.string.app_access_target_pod)
    is GrantTarget.Resource -> displayNameForUri(target.uri)
    is GrantTarget.Module -> registry?.forModule(target.id)
        ?.let { stringResource(it.collectionLabelRes) }
        ?: target.id
}

@Composable
internal fun iconFor(target: GrantTarget, registry: SharedEntityRegistry?): ImageVector = when (target) {
    GrantTarget.Pod -> Icons.Outlined.Storage
    is GrantTarget.Resource -> Icons.Filled.Folder
    is GrantTarget.Module -> registry?.forModule(target.id)?.icon ?: Icons.Outlined.Storage
}

/** One line for a row: what the grant reaches, without repeating the level. */
@Composable
internal fun scopeSummary(grant: AppGrant, registry: SharedEntityRegistry?): String {
    val targets = grant.entries.map { it.target }.distinct()
    if (targets.any { it is GrantTarget.Pod }) return stringResource(R.string.app_access_target_pod)

    val folders = targets.count { it is GrantTarget.Resource }
    val modules = targets.filterIsInstance<GrantTarget.Module>()
    val parts = buildList {
        if (folders == 1) {
            add(labelFor(targets.first { it is GrantTarget.Resource }, registry))
        } else if (folders > 1) {
            add(pluralStringResource(R.plurals.app_access_folder_count, folders, folders))
        }
        modules.forEach { add(labelFor(it, registry)) }
    }
    return parts.joinToString(separator = stringResource(R.string.list_separator))
        .ifBlank { stringResource(R.string.app_access_target_none) }
}

@Composable
internal fun LevelChip(
    level: AccessLevel,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text(labelFor(level), style = MaterialTheme.typography.labelSmall) },
        leadingIcon = {
            Icon(
                imageVector = iconFor(level),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
        shape = CircleShape,
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = containerColor,
            disabledLabelColor = contentColor,
            disabledLeadingIconContentColor = contentColor,
        ),
        border = null,
        modifier = Modifier.height(28.dp),
    )
}
