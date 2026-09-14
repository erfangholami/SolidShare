package com.erfangholami.solidshare.data.local.cache

import androidx.room.Entity

@Entity(
    tableName = "recent_open",
    primaryKeys = ["webId", "identifier"],
)
data class RecentOpenEntity(
    val webId: String,
    val identifier: String,
    val openedAt: Long,
)
