package com.soumit.mine.sync

import androidx.room.withTransaction
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await

/**
 * Mirrors Firestore `users/{uid}` into Room `user_profiles`.
 * Because this is a single document per user, reading it costs at most 1 Firestore read
 * and skips the local write when the server timestamp hasn't changed.
 */
class UserProfileSyncable(
    private val database: AppDatabase
) : SyncableCollection {

    override val key: String = KEY

    private val usersCollection = Firebase.firestore.collection("users")

    override suspend fun sync(uid: String, lastSyncedAtMillis: Long): SyncResult {
        val snapshot = usersCollection.document(uid).get().await()

        if (!snapshot.exists()) {
            database.withTransaction {
                database.userProfileDao().deleteByUid(uid)
            }
            return SyncResult(
                syncedCount = 0,
                deletedCount = 1,
                newCursorMillis = lastSyncedAtMillis
            )
        }

        val isDeleted = snapshot.getBoolean(FIELD_IS_DELETED) == true
        val usernameUpdatedAt = snapshot.getTimestamp(FIELD_USERNAME_UPDATED_AT)?.toDate()?.time
        val avatarUpdatedAt = snapshot.getTimestamp(FIELD_AVATAR_UPDATED_AT)?.toDate()?.time
        val serverUpdatedAt = snapshot.getTimestamp(FIELD_UPDATED_AT)?.toDate()?.time
            ?: maxOf(usernameUpdatedAt ?: 0L, avatarUpdatedAt ?: 0L)

        // Skip redundant local write if server timestamp hasn't advanced
        if (lastSyncedAtMillis > 0L && serverUpdatedAt > 0L && serverUpdatedAt <= lastSyncedAtMillis) {
            return SyncResult(
                syncedCount = 0,
                deletedCount = 0,
                newCursorMillis = lastSyncedAtMillis
            )
        }

        val newCursor = maxOf(lastSyncedAtMillis, serverUpdatedAt)

        database.withTransaction {
            if (isDeleted) {
                database.userProfileDao().deleteByUid(uid)
            } else {
                database.userProfileDao().upsert(
                    UserProfileEntity(
                        uid = uid,
                        username = snapshot.getString(FIELD_USERNAME),
                        usernameUpdatedAtMillis = usernameUpdatedAt,
                        avatarBase64 = snapshot.getString(FIELD_AVATAR_BASE64),
                        avatarUpdatedAtMillis = avatarUpdatedAt,
                        updatedAtMillis = serverUpdatedAt
                    )
                )
            }
        }

        return SyncResult(
            syncedCount = if (isDeleted) 0 else 1,
            deletedCount = if (isDeleted) 1 else 0,
            newCursorMillis = newCursor
        )
    }

    companion object {
        const val KEY = "user_profile"

        private const val FIELD_USERNAME = "username"
        private const val FIELD_USERNAME_UPDATED_AT = "usernameUpdatedAt"
        private const val FIELD_AVATAR_BASE64 = "avatarBase64"
        private const val FIELD_AVATAR_UPDATED_AT = "avatarUpdatedAt"
        private const val FIELD_UPDATED_AT = "updatedAt"
        private const val FIELD_IS_DELETED = "isDeleted"
    }
}
