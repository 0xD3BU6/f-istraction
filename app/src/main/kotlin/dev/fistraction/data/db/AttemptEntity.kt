package dev.fistraction.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Attempt counter per app per session. Rows for ended sessions are deleted with the session. */
@Entity(tableName = "attempts", primaryKeys = ["sessionId", "packageName"])
data class AttemptEntity(
    val sessionId: Long,
    val packageName: String,
    val count: Int,
    val lastAttemptAtEpochMillis: Long,
)

@Dao
interface AttemptDao {
    @Query("SELECT * FROM attempts WHERE sessionId IN (:sessionIds)")
    suspend fun forSessions(sessionIds: Set<Long>): List<AttemptEntity>

    @Query("SELECT COALESCE(SUM(count), 0) FROM attempts WHERE sessionId = :sessionId")
    fun observeTotal(sessionId: Long): Flow<Int>

    @Upsert
    suspend fun upsert(entity: AttemptEntity)

    @Query("DELETE FROM attempts WHERE sessionId NOT IN (SELECT id FROM sessions)")
    suspend fun deleteOrphans()
}
