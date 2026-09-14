package com.erfangholami.solidshare.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Badge
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.erfangholami.solidshare.R
import com.erfangholami.solidshare.data.repo.notifications.NotificationsBadgeState
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.GivenShare
import com.erfangholami.solidshare.domain.model.ReceivedShare
import com.erfangholami.solidshare.domain.model.ShareMode
import com.erfangholami.solidshare.domain.model.ShareReceiver
import com.erfangholami.solidshare.presentation.components.BadgeAvatar
import com.erfangholami.solidshare.presentation.components.PreviewSamples
import com.erfangholami.solidshare.presentation.components.RowDivider
import com.erfangholami.solidshare.presentation.container.ResourceTypeIcon
import com.erfangholami.solidshare.presentation.container.metaSubtitle
import com.erfangholami.solidshare.presentation.navigation.ContactsRoute
import com.erfangholami.solidshare.presentation.notifications.NotificationTab
import com.erfangholami.solidshare.presentation.sharing.HomeModuleCard
import com.erfangholami.solidshare.presentation.sharing.SharedEntityUi
import com.erfangholami.solidshare.presentation.sharing.displayNameForUri
import com.erfangholami.solidshare.presentation.sharing.resourceTypeForUri
import com.erfangholami.solidshare.presentation.sharing.shortenWebId
import com.erfangholami.solidshare.presentation.theme.AppTheme
import com.erfangholami.solidshare.util.epochMillisOrNull
import com.erfangholami.solidshare.util.formatRelativeTime

private const val MAX_INLINE_ACTIONS = 4
private const val MAX_SHARE_ROWS = 3
private val cardShape = RoundedCornerShape(16.dp)

@Immutable
internal data class QuickActionItem(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
internal fun QuickActionsRow(
    items: List<QuickActionItem>,
    modifier: Modifier = Modifier,
) {
    if (items.size <= MAX_INLINE_ACTIONS) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items.forEach { item ->
                QuickActionTile(item = item, modifier = Modifier.weight(1f))
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items.forEach { item ->
                QuickActionTile(item = item, modifier = Modifier.width(88.dp))
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    item: QuickActionItem,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = item.onClick,
        modifier = modifier,
        shape = cardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SyncStatusStrip(
    sync: HomeSyncStatus,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val failed = sync.failedCount > 0
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (failed) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!sync.isOnline) {
                SyncStatusLine(
                    icon = Icons.Outlined.CloudOff,
                    text = stringResource(R.string.home_sync_offline),
                )
            }
            if (sync.pendingCount > 0) {
                SyncStatusLine(
                    icon = Icons.Outlined.CloudUpload,
                    text = pluralStringResource(
                        R.plurals.home_sync_pending,
                        sync.pendingCount,
                        sync.pendingCount,
                    ),
                )
            }
            if (failed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SyncStatusLine(
                        icon = Icons.Outlined.SyncProblem,
                        text = pluralStringResource(
                            R.plurals.home_sync_failed,
                            sync.failedCount,
                            sync.failedCount,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (sync.isOnline) {
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.home_sync_retry))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusLine(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun InboxRow(
    inbox: NotificationsBadgeState,
    onOpen: (NotificationTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasRequests = inbox.requestCount > 0
    val defaultTab = if (hasRequests && inbox.unreadCount == 0) {
        NotificationTab.REQUESTS
    } else {
        NotificationTab.ALL
    }
    val subtitle = if (inbox.unreadCount == 0 && !hasRequests) {
        stringResource(R.string.home_inbox_caught_up)
    } else {
        listOfNotNull(
            inbox.unreadCount.takeIf { it > 0 }?.let { count ->
                pluralStringResource(R.plurals.home_inbox_unread, count, count)
            },
            inbox.requestCount.takeIf { it > 0 }?.let { count ->
                pluralStringResource(R.plurals.home_inbox_requests, count, count)
            },
        ).joinToString(" · ")
    }
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable { onOpen(defaultTab) },
        shape = cardShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgeAvatar(icon = Icons.Outlined.Notifications, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_inbox_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (inbox.unreadCount > 0) {
                Badge { Text(inbox.unreadCount.toString()) }
                Spacer(Modifier.width(8.dp))
            }
            if (hasRequests) {
                TextButton(onClick = { onOpen(NotificationTab.REQUESTS) }) {
                    Text(stringResource(R.string.home_inbox_review))
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
    }
}

internal enum class RecentFilesMode { OPENED, CHANGED }

@Composable
internal fun RecentFilesCard(
    opened: List<ContainerItem>,
    changed: List<ContainerItem>,
    onOpenFile: (ContainerItem) -> Unit,
    onOpenFolder: (ContainerItem) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chosen by rememberSaveable { mutableStateOf<RecentFilesMode?>(null) }
    val mode = chosen ?: if (opened.isEmpty() && changed.isNotEmpty()) {
        RecentFilesMode.CHANGED
    } else {
        RecentFilesMode.OPENED
    }
    val items = if (mode == RecentFilesMode.OPENED) opened else changed
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
    ) {
        Column(modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)) {
            HomeSectionHeader(
                title = stringResource(R.string.home_recent_files_title),
                actionLabel = stringResource(R.string.home_see_all),
                onAction = onSeeAll,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = mode == RecentFilesMode.OPENED,
                    onClick = { chosen = RecentFilesMode.OPENED },
                    label = { Text(stringResource(R.string.home_recent_opened)) },
                )
                FilterChip(
                    selected = mode == RecentFilesMode.CHANGED,
                    onClick = { chosen = RecentFilesMode.CHANGED },
                    label = { Text(stringResource(R.string.home_recent_changed)) },
                )
            }
            Spacer(Modifier.height(4.dp))
            if (items.isEmpty()) {
                Text(
                    text = stringResource(
                        if (mode == RecentFilesMode.OPENED) {
                            R.string.home_recent_empty_opened
                        } else {
                            R.string.home_recent_empty_changed
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            } else {
                items.forEachIndexed { index, item ->
                    if (index > 0) RowDivider(startIndent = 68.dp)
                    HomeFileRow(
                        item = item,
                        onClick = { onOpenFile(item) },
                        onOpenFolder = { onOpenFolder(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeFileRow(
    item: ContainerItem,
    onClick: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ResourceTypeIcon(type = item.resourceType, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(item.parentContainerName(), item.metaSubtitle())
                .joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onOpenFolder) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = stringResource(R.string.home_open_folder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class GivenGroup(
    val resourceUri: String,
    val shares: List<GivenShare>,
    val newestAt: Long?,
) {
    val resourceType: String? get() = shares.firstNotNullOfOrNull { it.resourceType }
    val resourceName: String? get() = shares.firstNotNullOfOrNull { it.resourceName }
    val strongestMode: ShareMode get() = shares.maxOf { it.mode }
    val isPublic: Boolean get() = shares.any { it.receiver is ShareReceiver.Public }
}

@Composable
internal fun SharingCard(
    given: List<GivenShare>,
    received: List<ReceivedShare>,
    entityUiFor: (String?) -> SharedEntityUi?,
    onOpenReceived: (ReceivedShare) -> Unit,
    onManageGiven: (resourceUri: String, resourceType: String?) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recentReceived = remember(received) {
        received
            .sortedByDescending { epochMillisOrNull(it.addedAt) ?: 0L }
            .take(MAX_SHARE_ROWS)
    }
    val recentGiven = remember(given) {
        given.groupBy { it.resourceUri }
            .map { (uri, shares) ->
                GivenGroup(
                    resourceUri = uri,
                    shares = shares,
                    newestAt = shares.mapNotNull { epochMillisOrNull(it.createdAt) }.maxOrNull(),
                )
            }
            .sortedByDescending { it.newestAt ?: 0L }
            .take(MAX_SHARE_ROWS)
    }
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
    ) {
        Column(modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)) {
            HomeSectionHeader(
                title = stringResource(R.string.home_sharing_title),
                actionLabel = stringResource(R.string.home_see_all),
                onAction = onSeeAll,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            )
            if (recentReceived.isEmpty() && recentGiven.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_sharing_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            if (recentReceived.isNotEmpty()) {
                HomeSubsectionLabel(stringResource(R.string.home_shared_with_you))
                recentReceived.forEachIndexed { index, share ->
                    if (index > 0) RowDivider(startIndent = 68.dp)
                    ReceivedShareRow(
                        share = share,
                        entityUi = entityUiFor(share.resourceType),
                        onClick = { onOpenReceived(share) },
                    )
                }
            }
            if (recentGiven.isNotEmpty()) {
                HomeSubsectionLabel(stringResource(R.string.home_shared_by_you))
                recentGiven.forEachIndexed { index, group ->
                    if (index > 0) RowDivider(startIndent = 68.dp)
                    GivenShareRow(
                        group = group,
                        entityUi = entityUiFor(group.resourceType),
                        onClick = { onManageGiven(group.resourceUri, group.resourceType) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceivedShareRow(
    share: ReceivedShare,
    entityUi: SharedEntityUi?,
    onClick: () -> Unit,
) {
    val addedAt = formatRelativeTime(share.addedAt)
    ShareRow(
        resourceUri = share.resourceUri,
        resourceName = share.resourceName,
        entityUi = entityUi,
        subtitle = listOfNotNull(
            shortenWebId(share.ownerWebId),
            addedAt?.let { stringResource(R.string.added_relative, it) },
        ).joinToString(" · "),
        mode = share.mode,
        onClick = onClick,
    )
}

@Composable
private fun GivenShareRow(
    group: GivenGroup,
    entityUi: SharedEntityUi?,
    onClick: () -> Unit,
) {
    val sharedAt = formatRelativeTime(group.newestAt)
    val audience = if (group.isPublic) {
        stringResource(R.string.receiver_anyone_with_link)
    } else {
        pluralStringResource(R.plurals.home_share_people, group.shares.size, group.shares.size)
    }
    ShareRow(
        resourceUri = group.resourceUri,
        resourceName = group.resourceName,
        entityUi = entityUi,
        subtitle = listOfNotNull(
            audience,
            sharedAt?.let { stringResource(R.string.shared_relative, it) },
        ).joinToString(" · "),
        mode = group.strongestMode,
        onClick = onClick,
    )
}

@Composable
private fun ShareRow(
    resourceUri: String,
    resourceName: String?,
    entityUi: SharedEntityUi?,
    subtitle: String,
    mode: ShareMode,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entityUi != null) {
            BadgeAvatar(icon = entityUi.icon, size = 40.dp)
        } else {
            ResourceTypeIcon(type = resourceTypeForUri(resourceUri), size = 40.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (entityUi != null) {
                    resourceName ?: stringResource(entityUi.kindLabelRes)
                } else {
                    displayNameForUri(resourceUri)
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        ModeChip(mode = mode)
    }
}

@Composable
internal fun HomeHubCard(
    card: HomeModuleCard,
    onOpen: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen(card.route) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = card.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(card.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(card.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        card.content?.let { content -> content(onOpen) }
    }
}

@Composable
internal fun HomeSectionHeader(
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun HomeSubsectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
    )
}

private fun previewQuickActions(): List<QuickActionItem> = listOf(
    QuickActionItem(Icons.Outlined.UploadFile, "Upload") {},
    QuickActionItem(Icons.Outlined.CreateNewFolder, "New folder") {},
    QuickActionItem(Icons.Outlined.QrCodeScanner, "Scan") {},
)

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun QuickActionsRowPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            QuickActionsRow(items = previewQuickActions())
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Sync · offline with pending")
@Composable
private fun SyncStatusStripPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            SyncStatusStrip(
                sync = HomeSyncStatus(isOnline = false, pendingCount = 3),
                onRetry = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Sync · failed")
@Composable
private fun SyncStatusStripFailedPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            SyncStatusStrip(
                sync = HomeSyncStatus(isOnline = true, pendingCount = 1, failedCount = 2),
                onRetry = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Inbox · counts")
@Composable
private fun InboxRowPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            InboxRow(
                inbox = NotificationsBadgeState(unreadCount = 2, requestCount = 1),
                onOpen = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Inbox · caught up")
@Composable
private fun InboxRowEmptyPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            InboxRow(inbox = NotificationsBadgeState(), onOpen = {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RecentFilesCardPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            RecentFilesCard(
                opened = listOf(
                    PreviewSamples.file(),
                    PreviewSamples.file(
                        name = "contract.pdf",
                        identifier = "https://alice.solidcommunity.net/documents/contract.pdf",
                        resourceType = com.erfangholami.solidshare.domain.model.ResourceType.PDF,
                        extension = "pdf",
                        mimeType = "application/pdf",
                        sizeBytes = 538_214L,
                    ),
                ),
                changed = emptyList(),
                onOpenFile = {},
                onOpenFolder = {},
                onSeeAll = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Recent files · empty")
@Composable
private fun RecentFilesCardEmptyPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            RecentFilesCard(
                opened = emptyList(),
                changed = emptyList(),
                onOpenFile = {},
                onOpenFolder = {},
                onSeeAll = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SharingCardPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            SharingCard(
                given = listOf(
                    PreviewSamples.givenShare(name = "ben", mode = ShareMode.READ),
                    PreviewSamples.givenShare(name = "cara", mode = ShareMode.WRITE),
                    PreviewSamples.publicShare(
                        resourceUri = "https://alice.solidcommunity.net/documents/notes.md",
                    ),
                ),
                received = listOf(
                    PreviewSamples.receivedShare(name = "owner", mode = ShareMode.WRITE),
                    PreviewSamples.ticketReceivedShare(),
                ),
                entityUiFor = { null },
                onOpenReceived = {},
                onManageGiven = { _, _ -> },
                onSeeAll = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Sharing · empty")
@Composable
private fun SharingCardEmptyPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            SharingCard(
                given = emptyList(),
                received = emptyList(),
                entityUiFor = { null },
                onOpenReceived = {},
                onManageGiven = { _, _ -> },
                onSeeAll = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun HomeHubCardPreview() {
    AppTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            HomeHubCard(
                card = HomeModuleCard(
                    order = 1,
                    icon = Icons.Filled.Contacts,
                    titleRes = R.string.home_card_contacts_title,
                    subtitleRes = R.string.home_card_contacts_subtitle,
                    route = ContactsRoute,
                ),
                onOpen = {},
            )
        }
    }
}
