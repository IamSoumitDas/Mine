package com.soumit.mine.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Coordinates one-way (Firestore → Room) delta sync across all registered
 * [SyncableCollection]s.
 */
class DeltaSyncEngine(
    private val database: AppDatabase,
    private val collections: List<SyncableCollection>
) {
    private val metadataDao = database.syncMetadataDao()
    private val syncMutex = Mutex()

    /**
     * Runs delta sync for all registered collections.
     *
     * @param forceFullSync When `true`, resets cursors to 0 and ignores throttling.
     * @param minIntervalMillis Skips collections synced more recently than this (unless [forceFullSync]).
     */
    suspend fun syncAll(
        uid: String,
        forceFullSync: Boolean = false,
        minIntervalMillis: Long = DEFAULT_MIN_INTERVAL_MS
    ): Boolean = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext false

        syncMutex.withLock {
            if (forceFullSync) {
                metadataDao.resetCursorsForUser(uid)
            }

            var allSucceeded = true
            val now = System.currentTimeMillis()

            for (collection in collections) {
                val existing = metadataDao.get(collection.key, uid)
                val lastRun = existing?.lastRunAtMillis ?: 0L

                if (!forceFullSync && (now - lastRun) < minIntervalMillis) {
                    continue
                }

                val startCursor = if (forceFullSync) 0L else (existing?.lastSyncedAtMillis ?: 0L)

                metadataDao.upsert(
                    (existing ?: SyncMetadataEntity(collectionKey = collection.key, uid = uid))
                        .copy(
                            lastRunAtMillis = now,
                            status = SyncStatus.SYNCING,
                            lastError = null
                        )
                )

                runCatching {
                    collection.sync(uid = uid, lastSyncedAtMillis = startCursor)
                }.onSuccess { result ->
                    metadataDao.upsert(
                        SyncMetadataEntity(
                            collectionKey = collection.key,
                            uid = uid,
                            lastSyncedAtMillis = result.newCursorMillis,
                            lastRunAtMillis = System.currentTimeMillis(),
                            status = SyncStatus.IDLE,
                            lastError = null
                        )
                    )
                }.onFailure { error ->
                    allSucceeded = false
                    metadataDao.upsert(
                        SyncMetadataEntity(
                            collectionKey = collection.key,
                            uid = uid,
                            lastSyncedAtMillis = startCursor,
                            lastRunAtMillis = System.currentTimeMillis(),
                            status = SyncStatus.ERROR,
                            lastError = error.message ?: error::class.simpleName
                        )
                    )
                }
            }

            allSucceeded
        }
    }

    /**
     * Clears all cached Room tables (e.g. on sign-out).
     */
    suspend fun clearAllLocalData() = withContext(Dispatchers.IO) {
        database.clearAllTables()
    }

    companion object {
        private val DEFAULT_MIN_INTERVAL_MS = TimeUnit.MINUTES.toMillis(2)

        @Volatile
        private var INSTANCE: DeltaSyncEngine? = null

        /**
         * Returns the shared [DeltaSyncEngine] instance.
         * Register future main-app [SyncableCollection]s here.
         */
        fun getInstance(context: Context): DeltaSyncEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val db = AppDatabase.getInstance(context.applicationContext)
                    DeltaSyncEngine(
                        database = db,
                        collections = listOf(
                            UserProfileSyncable(db)
                            // Add future SyncableCollection implementations here
                        )
                    ).also { INSTANCE = it }
                }
            }
        }
    }
}
