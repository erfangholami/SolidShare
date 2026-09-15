package com.erfangholami.solidshare.presentation.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.presentation.components.EmptyState
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.components.RowDivider
import com.erfangholami.solidshare.presentation.components.SheetActionRow
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.util.formatRelativeTime

@Composable
fun AppAccessList(
    apps: List<AppAccessItem>,
    registry: SharedEntityRegistry?,
    onOpen: (String) -> Unit,
    onMore: (AppAccessItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (apps.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.Apps,
            title = stringResource(R.string.app_access_empty_title),
            subtitle = stringResource(R.string.app_access_empty_message),
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        items(apps, key = { it.packageName }) { item ->
            AppAccessRow(
                item = item,
                registry = registry,
                onClick = { onOpen(item.packageName) },
                onMore = { onMore(item) },
            )
            RowDivider()
        }
    }
}

@Composable
private fun AppAccessRow(
    item: AppAccessItem,
    registry: SharedEntityRegistry?,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppTile(item)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LevelChip(item.level)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = scopeSummary(item.grant, registry),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val granted = formatRelativeTime(item.grant.grantedAt)
            Text(
                text = if (item.isInstalled) {
                    granted?.let { stringResource(R.string.app_access_granted_at, it) }.orEmpty()
                } else {
                    stringResource(R.string.app_access_not_installed)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (item.isInstalled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onMore) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.more_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun AppTile(item: AppAccessItem, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val bitmap = remember(item.icon) { item.icon?.let { runCatching { it.toBitmap() }.getOrNull() } }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(size * 0.7f),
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

@Preview(showBackground = true, widthDp = 400, name = "Apps · with grants")
@Composable
private fun AppAccessListPreview() {
    AppTheme {
        Surface {
            AppAccessList(
                apps = listOf(
                    PreviewSamples.appAccessItem(
                        packageName = "com.example.notes",
                        label = "Notes",
                        level = AccessLevel.EDIT,
                        targets = listOf(GrantTarget.Resource("https://alice.pod.example/notes/")),
                    ),
                    PreviewSamples.appAccessItem(
                        packageName = "com.example.backup",
                        label = "Pod Backup",
                        level = AccessLevel.FULL,
                        targets = listOf(GrantTarget.Pod),
                    ),
                    PreviewSamples.appAccessItem(
                        packageName = "com.example.gone",
                        label = "com.example.gone",
                        level = AccessLevel.VIEW,
                        targets = listOf(GrantTarget.Module("contacts")),
                        isInstalled = false,
                    ),
                ),
                registry = null,
                onOpen = {},
                onMore = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 400, name = "Apps · empty")
@Composable
private fun AppAccessListEmptyPreview() {
    AppTheme {
        Surface {
            AppAccessList(apps = emptyList(), registry = null, onOpen = {}, onMore = {})
        }
    }
}

@Composable
fun AppAccessSheet(
    item: AppAccessItem,
    onManage: () -> Unit,
    onRevoke: () -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTile(item)
            Spacer(Modifier.width(16.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RowDivider()
        SheetActionRow(
            icon = Icons.Filled.Tune,
            label = stringResource(R.string.app_access_manage),
            onClick = onManage,
        )
        SheetActionRow(
            icon = Icons.Outlined.Delete,
            label = stringResource(R.string.app_access_revoke),
            tint = MaterialTheme.colorScheme.error,
            onClick = onRevoke,
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "App actions sheet")
@Composable
private fun AppAccessSheetPreview() {
    AppTheme {
        Surface {
            AppAccessSheet(
                item = PreviewSamples.appAccessItem(label = "Notes"),
                onManage = {},
                onRevoke = {},
            )
        }
    }
}
