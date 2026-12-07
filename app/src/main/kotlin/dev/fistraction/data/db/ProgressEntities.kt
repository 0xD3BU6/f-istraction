package dev.fistraction.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A period during which the blocker service was confirmed running. One row per service
 * connection; its end is pushed forward by a heartbeat while the same process stays alive.
 */
@Entity(tableName = "coverage")
data class CoverageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
)

@Dao
interface CoverageDao {
    @Insert
    suspend fun insert(entity: CoverageEntity): Long

    @Query("UPDATE coverage SET endEpochMillis = :end WHERE id = :id AND endEpochMillis < :end")
    suspend fun extend(id: Long, end: Long)

    @Query("SELECT * FROM coverage ORDER BY startEpochMillis")
    fun observeAll(): Flow<List<CoverageEntity>>
}

/** One row per counted attempt to open a blocked app. */
@Entity(tableName = "attempt_events", indices = [Index("sessionId")])
data class AttemptEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val packageName: String,
    val atEpochMillis: Long,
)

@Dao
interface AttemptEventDao {
    @Insert
    suspend fun insert(entity: AttemptEventEntity)

    @Query("SELECT * FROM attempt_events ORDER BY atEpochMillis")
    fun observeAll(): Flow<List<AttemptEventEntity>>
}

@Entity(tableName = "quest_claims", primaryKeys = ["questId", "periodKey"])
data class QuestClaimEntity(
    val questId: String,
    val periodKey: String,
    val xp: Int,
    val claimedAtEpochMillis: Long,
)

@Entity(tableName = "achievement_unlocks")
data class AchievementUnlockEntity(
    @PrimaryKey val id: String,
    val unlockedAtEpochMillis: Long,
)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM quest_claims")
    fun observeClaims(): Flow<List<QuestClaimEntity>>

    /** Ignored if already claimed, so a reward can only be claimed once. Returns -1 then. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaim(entity: QuestClaimEntity): Long

    @Query("SELECT * FROM achievement_unlocks")
    fun observeUnlocks(): Flow<List<AchievementUnlockEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlocks(entities: List<AchievementUnlockEntity>)
}

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val packages: String,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    /** Bit 0 = Monday … bit 6 = Sunday. */
    val daysMask: Int,
    val mode: String,
    val enabled: Boolean,
)

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY startMinuteOfDay")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Insert
    suspend fun insert(entity: ScheduleEntity): Long

    @Query("UPDATE schedules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun delete(id: Long)
}
