package com.soumit.mine.home

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import com.soumit.mine.sync.AppDatabase
import com.soumit.mine.sync.RecurringEventEntity
import com.soumit.mine.sync.RecurringEventsSyncable
import com.soumit.mine.sync.RepeatUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Manages recurring events with optimistic local writes to Room and
 * mirrored writes to Firestore `users/{uid}/recurring_events/{eventId}`.
 */
class RecurringEventRepository(context: Context) {

    private val database = AppDatabase.getInstance(context.applicationContext)
    private val dao = database.recurringEventDao()
    private val usersCollection = Firebase.firestore.collection("users")

    fun observeEvents(uid: String): Flow<List<RecurringEventEntity>> = dao.observeByUid(uid)

    suspend fun createEvent(
        uid: String,
        name: String,
        intervalValue: Int,
        intervalUnit: RepeatUnit
    ): Result<RecurringEventEntity> = withContext(Dispatchers.IO) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Name cannot be empty"))
        }
        val safeInterval = intervalValue.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()

        val entity = RecurringEventEntity(
            id = id,
            uid = uid,
            name = trimmedName,
            intervalValue = safeInterval,
            intervalUnit = intervalUnit.name,
            createdAtMillis = now,
            updatedAtMillis = now,
            isDeleted = false
        )

        // Optimistic local write
        dao.upsert(entity)

        // Mirror to Firestore
        runCatching {
            val payload = hashMapOf<String, Any>(
                RecurringEventsSyncable.FIELD_NAME to trimmedName,
                RecurringEventsSyncable.FIELD_INTERVAL_VALUE to safeInterval,
                RecurringEventsSyncable.FIELD_INTERVAL_UNIT to intervalUnit.name,
                RecurringEventsSyncable.FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                RecurringEventsSyncable.FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                RecurringEventsSyncable.FIELD_IS_DELETED to false
            )
            usersCollection
                .document(uid)
                .collection(RecurringEventsSyncable.COLLECTION_NAME)
                .document(id)
                .set(payload, SetOptions.merge())
                .await()
            entity
        }
    }

    suspend fun markDone(uid: String, event: RecurringEventEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            dao.upsert(event.copy(lastCompletedAtMillis = now, updatedAtMillis = now))

            runCatching {
                val payload = hashMapOf<String, Any>(
                    RecurringEventsSyncable.FIELD_LAST_COMPLETED_AT to FieldValue.serverTimestamp(),
                    RecurringEventsSyncable.FIELD_UPDATED_AT to FieldValue.serverTimestamp()
                )
                usersCollection
                    .document(uid)
                    .collection(RecurringEventsSyncable.COLLECTION_NAME)
                    .document(event.id)
                    .set(payload, SetOptions.merge())
                    .await()
                Unit
            }
        }

    suspend fun deleteEvent(uid: String, eventId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.markDeleted(eventId, now)

        runCatching {
            val payload = hashMapOf<String, Any>(
                RecurringEventsSyncable.FIELD_IS_DELETED to true,
                RecurringEventsSyncable.FIELD_UPDATED_AT to FieldValue.serverTimestamp()
            )
            usersCollection
                .document(uid)
                .collection(RecurringEventsSyncable.COLLECTION_NAME)
                .document(eventId)
                .set(payload, SetOptions.merge())
                .await()
            Unit
        }
    }
}
