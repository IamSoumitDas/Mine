package com.soumit.mine.sync

import androidx.room.withTransaction
import com.google.firebase.Timestamp
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Mirrors Firestore `users/{uid}/recurring_events` into Room `recurring_events`
 * using delta sync on `updatedAt`.
 */
class RecurringEventsSyncable(
    private val database: AppDatabase
) : SyncableCollection {

    override val key: String = KEY

    private val usersCollection = Firebase.firestore.collection("users")

    override suspend fun sync(uid: String, lastSyncedAtMillis: Long): SyncResult {
        val eventsRef = usersCollection.document(uid).collection(COLLECTION_NAME)
        val query = if (lastSyncedAtMillis > 0L) {
            eventsRef.whereGreaterThan(FIELD_UPDATED_AT, Timestamp(Date(lastSyncedAtMillis)))
        } else {
            eventsRef
        }

        val snapshot = query.get().await()
        if (snapshot.isEmpty) {
            return SyncResult(
                syncedCount = 0,
                deletedCount = 0,
                newCursorMillis = lastSyncedAtMillis
            )
        }

        var syncedCount = 0
        var deletedCount = 0
        var newCursor = lastSyncedAtMillis
        val toUpsert = mutableListOf<RecurringEventEntity>()
        val toDelete = mutableListOf<String>()

        for (doc in snapshot.documents) {
            val updatedAt = doc.getTimestamp(FIELD_UPDATED_AT)?.toDate()?.time ?: 0L
            if (updatedAt > newCursor) {
                newCursor = updatedAt
            }

            val isDeleted = doc.getBoolean(FIELD_IS_DELETED) == true
            if (isDeleted) {
                toDelete.add(doc.id)
                deletedCount++
            } else {
                val name = doc.getString(FIELD_NAME)?.trim().orEmpty()
                val intervalValue = (doc.getLong(FIELD_INTERVAL_VALUE) ?: 1L).toInt().coerceAtLeast(1)
                val intervalUnit = doc.getString(FIELD_INTERVAL_UNIT) ?: RepeatUnit.DAY.name
                val createdAt = doc.getTimestamp(FIELD_CREATED_AT)?.toDate()?.time ?: updatedAt
                val lastCompletedAt = doc.getTimestamp(FIELD_LAST_COMPLETED_AT)?.toDate()?.time

                if (name.isNotEmpty()) {
                    toUpsert.add(
                        RecurringEventEntity(
                            id = doc.id,
                            uid = uid,
                            name = name,
                            intervalValue = intervalValue,
                            intervalUnit = intervalUnit,
                            createdAtMillis = createdAt,
                            updatedAtMillis = updatedAt,
                            lastCompletedAtMillis = lastCompletedAt,
                            isDeleted = false
                        )
                    )
                    syncedCount++
                }
            }
        }

        database.withTransaction {
            val dao = database.recurringEventDao()
            if (toUpsert.isNotEmpty()) {
                dao.upsertAll(toUpsert)
            }
            for (id in toDelete) {
                dao.deleteById(id)
            }
        }

        return SyncResult(
            syncedCount = syncedCount,
            deletedCount = deletedCount,
            newCursorMillis = newCursor
        )
    }

    companion object {
        const val KEY = "recurring_events"
        const val COLLECTION_NAME = "recurring_events"

        const val FIELD_NAME = "name"
        const val FIELD_INTERVAL_VALUE = "intervalValue"
        const val FIELD_INTERVAL_UNIT = "intervalUnit"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_LAST_COMPLETED_AT = "lastCompletedAt"
        const val FIELD_IS_DELETED = "isDeleted"
    }
}
