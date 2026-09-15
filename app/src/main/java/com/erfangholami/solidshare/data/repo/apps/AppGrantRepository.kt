package com.erfangholami.solidshare.data.repo.apps

import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import kotlinx.coroutines.flow.Flow

interface AppGrantRepository {

    fun observeGrants(webId: String): Flow<List<AppGrant>>

    suspend fun getGrant(packageName: String, webId: String): AppGrant?

    suspend fun grant(
        packageName: String,
        webId: String,
        appLabel: String,
        level: AccessLevel,
        targets: List<GrantTarget>,
    ): AppGrant

    suspend fun revoke(packageName: String, webId: String)

    suspend fun revokeAll(webId: String)
}
