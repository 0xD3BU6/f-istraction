package dev.fistraction.data

import dev.fistraction.core.session.FocusSession
import dev.fistraction.core.session.SessionMode
import dev.fistraction.core.session.SessionRepository
import dev.fistraction.data.db.SessionDao
import dev.fistraction.data.db.SessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant

class RoomSessionRepository(private val dao: SessionDao) : SessionRepository {

    override fun observeEndingAfter(since: Instant): Flow<List<FocusSession>> =
        dao.observeEndingAfter(since.toEpochMilli())
            .map { rows -> rows.map { it.toModel() } }
            .distinctUntilChanged()

    override fun observeAll(): Flow<List<FocusSession>> =
        dao.observeAll().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override suspend fun insert(
        packages: Set<String>,
        startedAt: Instant,
        endsAt: Instant,
        mode: SessionMode,
        scheduleId: Long?,
        occurrenceKey: String?,
    ): Long? {
        val id = dao.insert(
            SessionEntity(
                packages = packages.sorted().joinToString("\n"),
                startedAtEpochMillis = startedAt.toEpochMilli(),
                endsAtEpochMillis = endsAt.toEpochMilli(),
                mode = mode.name,
                scheduleId = scheduleId,
                occurrenceKey = occurrenceKey,
            ),
        )
        return id.takeIf { it > 0 }
    }

    override suspend fun deleteUpcomingForSchedule(scheduleId: Long, now: Instant) =
        dao.deleteUpcomingForSchedule(scheduleId, now.toEpochMilli())
}

internal fun SessionEntity.toModel() = FocusSession(
    id = id,
    packages = packages.split('\n').filterTo(mutableSetOf()) { it.isNotBlank() },
    startedAt = Instant.ofEpochMilli(startedAtEpochMillis),
    endsAt = Instant.ofEpochMilli(endsAtEpochMillis),
    mode = SessionMode.entries.find { it.name == mode } ?: SessionMode.NORMAL,
    scheduleId = scheduleId,
)
