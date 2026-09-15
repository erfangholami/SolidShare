package com.erfangholami.solidshare.presentation.apps

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.erfangholami.androidsolidservices.host.authorize.CallerIdentity
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant

/**
 * A grant as a row: the stored grant, plus what the package manager still knows about the app
 * that holds it. An app can be uninstalled without the grant going with it, which is why
 * [isInstalled] is part of the row rather than a reason to hide it.
 */
data class AppAccessItem(
    val grant: AppGrant,
    val label: String,
    val icon: Drawable?,
    val isInstalled: Boolean,
) {
    val packageName: String get() = grant.packageName

    val level: AccessLevel
        get() = grant.entries.maxOfOrNull { it.level } ?: AccessLevel.VIEW
}

internal fun AppGrant.toItem(packageManager: PackageManager): AppAccessItem {
    val installed = runCatching { packageManager.getApplicationInfo(packageName, 0) }.isSuccess
    val identity = CallerIdentity.of(packageManager, packageName)
    return AppAccessItem(
        grant = this,
        label = if (installed) identity.label else appLabel.ifBlank { packageName },
        icon = identity.icon,
        isInstalled = installed,
    )
}
