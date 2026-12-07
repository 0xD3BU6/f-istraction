package dev.fistraction.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "sessions",
    // One session per schedule occurrence. NULLs are distinct, so manual sessions are unaffected.
    indices = [Index(value = ["scheduleId", "occurrenceKey"], unique = true)],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Package names joined with '\n' (package names cannot contain newlines). */
    val packages: String,
    val startedAtEpochMillis: Long,
    val endsAtEpochMillis: Long,
    /** Name of a SessionMode; null for rows created before modes existed (treated as NORMAL). */
    val mode: String? = null,
    val scheduleId: Long? = null,
    val occurrenceKey: String? = null,
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE endsAtEpochMillis > :since ORDER BY endsAtEpochMillis DESC")
    fun observeEndingAfter(since: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startedAtEpochMillis DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    /** Returns -1 when the (scheduleId, occurrenceKey) pair already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: SessionEntity): Long

    @Query("DELETE FROM sessions WHERE scheduleId = :scheduleId AND startedAtEpochMillis > :now")
    suspend fun deleteUpcomingForSchedule(scheduleId: Long, now: Long)
}
