package com.soumit.mine.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

class AvatarRepository(private val context: Context) {

    private val usersCollection = Firebase.firestore.collection("users")

    private fun cacheFile(uid: String): File = File(context.filesDir, "avatar_$uid.webp")

    suspend fun loadCachedAvatar(uid: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = cacheFile(uid)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    suspend fun syncAvatarFromFirestore(uid: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = usersCollection.document(uid).get().await()
            val base64 = snapshot.getString(FIELD_AVATAR_BASE64)
            if (base64.isNullOrBlank()) {
                val file = cacheFile(uid)
                if (file.exists()) file.delete()
                return@withContext null
            }
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            cacheFile(uid).writeBytes(bytes)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    suspend fun uploadAvatar(uid: String, uri: Uri): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val original = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: throw IllegalStateException("Unable to read selected image")

            val compressedBytes = compressAvatar(original)
            val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)

            // Write local cache immediately for instant UX & offline support
            cacheFile(uid).writeBytes(compressedBytes)

            usersCollection.document(uid)
                .set(
                    mapOf(
                        FIELD_AVATAR_BASE64 to base64,
                        FIELD_AVATAR_UPDATED_AT to FieldValue.serverTimestamp(),
                        FIELD_UPDATED_AT to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()

            BitmapFactory.decodeByteArray(compressedBytes, 0, compressedBytes.size)
                ?: throw IllegalStateException("Failed to decode compressed avatar")
        }
    }

    suspend fun removeAvatar(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = cacheFile(uid)
            if (file.exists()) file.delete()

            usersCollection.document(uid)
                .set(
                    mapOf(
                        FIELD_AVATAR_BASE64 to FieldValue.delete(),
                        FIELD_AVATAR_UPDATED_AT to FieldValue.serverTimestamp(),
                        FIELD_UPDATED_AT to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Unit
        }
    }

    private fun compressAvatar(source: Bitmap): ByteArray {
        val cropSize = min(source.width, source.height)
        val x = (source.width - cropSize) / 2
        val y = (source.height - cropSize) / 2
        val square = Bitmap.createBitmap(source, x, y, cropSize, cropSize)

        var bytes = encodeWebp(Bitmap.createScaledBitmap(square, 256, 256, true), 80)
        if (bytes.size > MAX_BYTES) {
            bytes = encodeWebp(Bitmap.createScaledBitmap(square, 256, 256, true), 60)
        }
        if (bytes.size > MAX_BYTES) {
            bytes = encodeWebp(Bitmap.createScaledBitmap(square, 192, 192, true), 60)
        }
        return bytes
    }

    private fun encodeWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(format, quality, out)
            out.toByteArray()
        }
    }

    companion object {
        private const val FIELD_AVATAR_BASE64 = "avatarBase64"
        private const val FIELD_AVATAR_UPDATED_AT = "avatarUpdatedAt"
        private const val FIELD_UPDATED_AT = "updatedAt"
        private const val MAX_BYTES = 60 * 1024 // ~80 KB base64
    }
}
