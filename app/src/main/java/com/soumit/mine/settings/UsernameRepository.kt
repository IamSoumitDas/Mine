package com.soumit.mine.settings

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class UsernameRepository {

    private val db = Firebase.firestore
    private val usersCollection = db.collection("users")
    private val usernamesCollection = db.collection("usernames")

    suspend fun getUsername(uid: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            usersCollection.document(uid).get().await().getString(FIELD_USERNAME)
        }.getOrNull()
    }

    suspend fun isUsernameAvailable(raw: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = normalize(raw)
            val error = validate(normalized)
            if (error != null) throw IllegalArgumentException(error)
            !usernamesCollection.document(normalized).get().await().exists()
        }
    }

    /**
     * Generates up to [count] available usernames based on [email] or [displayName].
     */
    suspend fun suggestAvailableUsernames(
        displayName: String?,
        email: String?,
        count: Int = 3
    ): List<String> = withContext(Dispatchers.IO) {
        val rawBase = email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: displayName?.takeIf { it.isNotBlank() }
            ?: "user"

        val base = rawBase.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .take(14)
            .let { if (it.length < 3) "user$it" else it }

        val candidates = linkedSetOf(
            "${base}_${Random.nextInt(10, 99)}",
            "${base}.${Random.nextInt(10, 99)}",
            "${base}${Random.nextInt(100, 999)}",
            "${base}_${Random.nextInt(100, 999)}",
            "${base}${Random.nextInt(10, 99)}"
        ).filter { validate(it) == null }

        val available = mutableListOf<String>()
        for (candidate in candidates) {
            if (available.size >= count) break
            if (isUsernameAvailable(candidate).getOrDefault(false)) {
                available.add(candidate)
            }
        }
        available
    }

    /**
     * Generates a single available username based on [displayName] or [email].
     */
    suspend fun suggestAvailableUsername(
        displayName: String?,
        email: String?
    ): String = suggestAvailableUsernames(displayName, email, count = 1).firstOrNull()
        ?: "user_${Random.nextInt(1000, 9999)}"

    suspend fun claimUsername(uid: String, raw: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = normalize(raw)
            val error = validate(normalized)
            if (error != null) throw IllegalArgumentException(error)

            db.runTransaction { transaction ->
                val userRef = usersCollection.document(uid)
                val newRef = usernamesCollection.document(normalized)

                val userSnap = transaction.get(userRef)
                val oldUsername = userSnap.getString(FIELD_USERNAME)
                val lastChanged: Timestamp? = userSnap.getTimestamp(FIELD_USERNAME_UPDATED_AT)

                if (oldUsername == normalized) {
                    return@runTransaction normalized
                }

                // Enforce cooldown only when changing an existing username
                if (!oldUsername.isNullOrBlank() && lastChanged != null) {
                    val elapsedMs = System.currentTimeMillis() - lastChanged.toDate().time
                    val cooldownMs = TimeUnit.DAYS.toMillis(COOLDOWN_DAYS)
                    if (elapsedMs < cooldownMs) {
                        val daysLeft = TimeUnit.MILLISECONDS.toDays(cooldownMs - elapsedMs) + 1
                        throw IllegalStateException(
                            "You can change your username again in $daysLeft day${if (daysLeft == 1L) "" else "s"}"
                        )
                    }
                }

                val newSnap = transaction.get(newRef)
                if (newSnap.exists()) {
                    val owner = newSnap.getString(FIELD_UID)
                    if (owner != uid) {
                        throw IllegalStateException("@$normalized is already taken")
                    }
                }

                if (!oldUsername.isNullOrBlank()) {
                    transaction.delete(usernamesCollection.document(oldUsername))
                }

                transaction.set(newRef, mapOf(FIELD_UID to uid))
                transaction.set(
                    userRef,
                    mapOf(
                        FIELD_USERNAME to normalized,
                        FIELD_USERNAME_UPDATED_AT to FieldValue.serverTimestamp(),
                        FIELD_UPDATED_AT to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )

                normalized
            }.await()
        }
    }

    companion object {
        private const val FIELD_USERNAME = "username"
        private const val FIELD_USERNAME_UPDATED_AT = "usernameUpdatedAt"
        private const val FIELD_UPDATED_AT = "updatedAt"
        private const val FIELD_UID = "uid"
        private const val COOLDOWN_DAYS = 14L

        private val USERNAME_REGEX = Regex("^[a-z0-9_.]{3,20}$")
        private val RESERVED_NAMES = setOf("admin", "administrator", "mine", "support", "system", "root")

        fun normalize(raw: String): String = raw.trim().removePrefix("@").lowercase()

        /**
         * Returns an error message if invalid, or null if valid.
         */
        fun validate(raw: String): String? {
            val value = normalize(raw)
            if (value.isEmpty()) return "Username cannot be empty"
            if (value.length < 3) return "Must be at least 3 characters"
            if (value.length > 20) return "Must be 20 characters or fewer"
            if (!USERNAME_REGEX.matches(value)) return "Use only letters, numbers, _ and ."
            if (value.startsWith('.') || value.endsWith('.')) return "Cannot start or end with a dot"
            if (value in RESERVED_NAMES) return "This username is reserved"
            return null
        }
    }
}
