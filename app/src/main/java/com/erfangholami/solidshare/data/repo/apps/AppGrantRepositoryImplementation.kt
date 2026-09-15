package com.erfangholami.solidshare.data.repo.apps

import com.erfangholami.androidsolidservices.host.grant.AppGrantStore
import com.erfangholami.androidsolidservices.host.grant.grantsFor
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant
import com.erfangholami.androidsolidservices.shared.model.grant.GrantEntry
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.data.repo.datamodule.DataModuleLifecycle
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppGrantRepositoryImplementation @Inject constructor(
    private val store: AppGrantStore,
) : AppGrantRepository, DataModuleLifecycle {

    override fun observeGrants(webId: String): Flow<List<AppGrant>> = store.grantsFor(webId)

    override suspend fun getGrant(packageName: String, webId: String): AppGrant? =
        store.get(packageName, webId)

    override suspend fun grant(
        packageName: String,
        webId: String,
        appLabel: String,
        level: AccessLevel,
        targets: List<GrantTarget>,
    ): AppGrant {
        val grant = AppGrant(
            packageName = packageName,
            webId = webId,
            appLabel = appLabel,
            entries = targets.distinct().map { GrantEntry(it, level) },
            grantedAt = Instant.now().toString(),
        )
        store.put(grant)
        return grant
    }

    override suspend fun revoke(packageName: String, webId: String) {
        store.revoke(packageName, webId)
    }

    override suspend fun revokeAll(webId: String) {
        store.revokeAll(webId)
    }

    override val moduleId: String = MODULE_ID

    override suspend fun drain(webId: String): Boolean = true

    override suspend fun clearCache(webId: String) {
        store.revokeAll(webId)
    }

    private companion object {
        const val MODULE_ID = "apps"
    }
}
