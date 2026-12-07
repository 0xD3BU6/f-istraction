package dev.fistraction.core.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * A recurring blocking window, e.g. "weekdays 09:00 for 3 hours". Occurrences are turned
 * into ordinary [FocusSession] rows ahead of time, so enforcement only ever looks at sessions.
 * A window may cross midnight.
 */
data class RecurringSchedule(
    val id: Long,
    val name: String,
    val packages: Set<String>,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val days: Set<DayOfWeek>,
    val mode: SessionMode = SessionMode.NORMAL,
    val enabled: Boolean = true,
) {
    val startTime: LocalTime get() = LocalTime.of(startMinuteOfDay / 60, startMinuteOfDay % 60)
}

data class Occurrence(val key: String, val start: Instant, val end: Instant)

object ScheduleExpander {
    /** Occurrences that start in [from, to). The key is the local start date, unique per schedule. */
    fun occurrences(schedule: RecurringSchedule, from: Instant, to: Instant, zone: ZoneId): List<Occurrence> {
        if (!schedule.enabled || schedule.days.isEmpty() || schedule.durationMinutes <= 0) return emptyList()
        val result = mutableListOf<Occurrence>()
        // Start one day early so a window that began yesterday evening is not missed.
        var date: LocalDate = from.atZone(zone).toLocalDate().minusDays(1)
        val last = to.atZone(zone).toLocalDate()
        while (!date.isAfter(last)) {
            if (date.dayOfWeek in schedule.days) {
                val start = date.atTime(schedule.startTime).atZone(zone).toInstant()
                if (!start.isBefore(from) && start.isBefore(to)) {
                    result += Occurrence(date.toString(), start, start.plus(Duration.ofMinutes(schedule.durationMinutes.toLong())))
                }
            }
            date = date.plusDays(1)
        }
        return result
    }
}

interface ScheduleRepository {
    fun observeAll(): Flow<List<RecurringSchedule>>
    suspend fun insert(schedule: RecurringSchedule): Long
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun delete(id: Long)
}

/**
 * Keeps the next [horizon] of scheduled occurrences materialised as sessions. Safe to call
 * often: inserts are idempotent per (schedule, occurrence date).
 */
class ScheduleManager(
    private val schedules: ScheduleRepository,
    private val sessions: SessionRepository,
    private val clock: () -> Instant,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val horizon: Duration = Duration.ofHours(36),
) {
    fun observe(): Flow<List<RecurringSchedule>> = schedules.observeAll()

    suspend fun materialize() {
        val now = clock()
        for (s in schedules.observeAll().first()) {
            if (s.packages.isEmpty()) continue
            // Occurrences already in progress are included so a schedule created mid-window applies now.
            val from = now.minus(Duration.ofMinutes(s.durationMinutes.toLong()))
            for (o in ScheduleExpander.occurrences(s, from, now.plus(horizon), zone())) {
                if (!o.end.isAfter(now)) continue
                sessions.insert(s.packages, o.start, o.end, s.mode, s.id, o.key)
            }
        }
    }

    suspend fun create(schedule: RecurringSchedule): Long {
        val id = schedules.insert(schedule.copy(id = 0))
        materialize()
        return id
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        schedules.setEnabled(id, enabled)
        if (enabled) materialize() else sessions.deleteUpcomingForSchedule(id, clock())
    }

    /** Deletes the schedule and its occurrences that have not started. A running occurrence keeps running. */
    suspend fun delete(id: Long) {
        sessions.deleteUpcomingForSchedule(id, clock())
        schedules.delete(id)
    }
}
