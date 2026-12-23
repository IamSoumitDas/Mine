package com.soumit.mine.sync

/**
 * Result of syncing a single collection's deltas from Firestore into Room.
 */
data class SyncResult(
    val syncedCount: Int = 0,
    val deletedCount: Int = 0,
    val newCursorMillis: Long
)

/**
 * Implement this interface for every Firestore collection that mirrors into Room.
 * Register new implementations in [DeltaSyncEngine.createDefault].
 */
interface SyncableCollection {
    /** Unique key stored in `sync_metadata.collectionKey`. */
    val key: String

    /**
     * Fetches documents updated after [lastSyncedAtMillis] from Firestore,
     * applies upserts/deletes to Room inside a transaction, and returns the
     * new server-side cursor timestamp.
     */
    suspend fun sync(uid: String, lastSyncedAtMillis: Long): SyncResult
}
