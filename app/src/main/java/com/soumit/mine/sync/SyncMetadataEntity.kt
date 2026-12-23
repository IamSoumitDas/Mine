package com.soumit.mine.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

object SyncStatus {
    const val IDLE = "IDLE"
    const val SYNCING = "SYNCING"
    const val ERROR = "ERROR"
}

/**
 * Tracks the server-side delta sync cursor per (collectionKey, uid).
 * Always advance [lastSyncedAtMillis] using the server's `updatedAt` timestamp
 * inside the same Room transaction that applies the downloaded deltas.
 */
@Entity(
    tableName = "sync_metadata",
    primaryKeys = ["collectionKey", "uid"]
)
data class SyncMetadataEntity(
    val collectionKey: String,
    val uid: String,
    val lastSyncedAtMillis: Long = 0L,
    val lastRunAtMillis: Long = 0L,
    val status: String = SyncStatus.IDLE,
    val lastError: String? = null
)

@Dao
interface SyncMetadataDao {

    @Query("SELECT * FROM sync_metadata WHERE collectionKey = :collectionKey AND uid = :uid LIMIT 1")
    suspend fun get(collectionKey: String, uid: String): SyncMetadataEntity?

    @Query("SELECT * FROM sync_metadata WHERE uid = :uid")
    fun observeAllForUser(uid: String): Flow<List<SyncMetadataEntity>>

    @Upsert
    suspend fun upsert(metadata: SyncMetadataEntity)

    @Query("UPDATE sync_metadata SET lastSyncedAtMillis = 0, lastError = NULL WHERE uid = :uid")
    suspend fun resetCursorsForUser(uid: String)

    @Query("DELETE FROM sync_metadata WHERE uid = :uid")
    suspend fun deleteForUser(uid: String)
}
