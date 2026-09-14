package com.erfangholami.solidshare.data.local.cache

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentOpenDao {

    @Upsert
    suspend fun upsert(row: RecentOpenEntity)

    @Query(
        "SELECT r.* FROM cached_resource r " +
            "INNER JOIN recent_open o ON o.webId = r.webId AND o.identifier = r.identifier " +
            "WHERE r.webId = :webId AND r.isContainer = 0 AND r.syncState != 'PENDING_DELETE' " +
            "ORDER BY o.openedAt DESC LIMIT :limit",
    )
    fun observeRecentlyOpened(webId: String, limit: Int): Flow<List<CachedResourceEntity>>

    @Query(
        "DELETE FROM recent_open WHERE webId = :webId AND identifier NOT IN " +
            "(SELECT identifier FROM recent_open WHERE webId = :webId " +
            "ORDER BY openedAt DESC LIMIT :keep)",
    )
    suspend fun trim(webId: String, keep: Int)

    @Query("DELETE FROM recent_open WHERE webId = :webId")
    suspend fun purgeForWebId(webId: String)
}
