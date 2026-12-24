package com.soumit.mine.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

enum class RepeatUnit(val singular: String, val plural: String) {
    HOUR("hour", "hours"),
    DAY("day", "days"),
    WEEK("week", "weeks"),
    MONTH("month", "months"),
    YEAR("year", "years");

    fun labelFor(value: Int): String = if (value == 1) singular else plural

    companion object {
        fun fromName(name: String?): RepeatUnit {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DAY
        }
    }
}

@Entity(tableName = "recurring_events")
data class RecurringEventEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val name: String,
    val intervalValue: Int,
    val intervalUnit: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val lastCompletedAtMillis: Long? = null,
    val isDeleted: Boolean = false
) {
    fun repeatUnit(): RepeatUnit = RepeatUnit.fromName(intervalUnit)

    fun formatInterval(): String {
        val unitLabel = repeatUnit().labelFor(intervalValue)
        return if (intervalValue == 1) "Every $unitLabel" else "Every $intervalValue $unitLabel"
    }

    fun formatNextOccurrence(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = createdAtMillis }
        val step = intervalValue.coerceAtLeast(1)
        val field = when (repeatUnit()) {
            RepeatUnit.HOUR -> java.util.Calendar.HOUR_OF_DAY
            RepeatUnit.DAY -> java.util.Calendar.DAY_OF_YEAR
            RepeatUnit.WEEK -> java.util.Calendar.WEEK_OF_YEAR
            RepeatUnit.MONTH -> java.util.Calendar.MONTH
            RepeatUnit.YEAR -> java.util.Calendar.YEAR
        }
        if (cal.timeInMillis <= nowMillis) {
            // Advance at least once past nowMillis
            var guard = 0
            while (cal.timeInMillis <= nowMillis && guard < 10_000) {
                cal.add(field, step)
                guard++
            }
        }
        val pattern = if (repeatUnit() == RepeatUnit.HOUR) "MMM d, h:mm a" else "MMM d"
        return java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(cal.time)
    }
}

@Dao
interface RecurringEventDao {

    @Query(
        "SELECT * FROM recurring_events " +
            "WHERE uid = :uid AND isDeleted = 0 " +
            "ORDER BY createdAtMillis DESC"
    )
    fun observeByUid(uid: String): Flow<List<RecurringEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: RecurringEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<RecurringEventEntity>)

    @Query("DELETE FROM recurring_events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE recurring_events SET isDeleted = 1, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun markDeleted(id: String, updatedAtMillis: Long)
}
