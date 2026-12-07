package dev.fistraction.core.session

import dev.fistraction.core.enforce.FakeSessions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset

private class FakeSchedules : ScheduleRepository {
    val rows = MutableStateFlow<List<RecurringSchedule>>(emptyList())
    override fun observeAll(): Flow<List<RecurringSchedule>> = rows
    override suspend fun insert(schedule: RecurringSchedule): Long {
        val id = rows.value.size + 1L
        rows.value = rows.value + schedule.copy(id = id)
        return id
    }
    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        rows.value = rows.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
    }
    override suspend fun delete(id: Long) { rows.value = rows.value.filterNot { it.id == id } }
}

class ScheduleTest {
    private val zone = ZoneOffset.UTC
    private val monday9 = Instant.parse("2026-01-05T09:00:00Z")
    private val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

    @Test fun `expands only selected days and handles overnight windows`() {
        val night = RecurringSchedule(1, "Night", setOf("a"), 23 * 60, 8 * 60, setOf(DayOfWeek.SUNDAY))
        val occ = ScheduleExpander.occurrences(night, Instant.parse("2026-01-03T00:00:00Z"), Instant.parse("2026-01-10T00:00:00Z"), zone)
        assertEquals(listOf("2026-01-04"), occ.map { it.key })
        assertEquals(Instant.parse("2026-01-05T07:00:00Z"), occ.single().end)
    }

    @Test fun `materialize is idempotent and includes an occurrence already in progress`() = runTest {
        val now = monday9.plusSeconds(1800)
        val sessions = FakeSessions()
        val mgr = ScheduleManager(FakeSchedules(), sessions, { now }, { zone })
        mgr.create(RecurringSchedule(0, "Work", setOf("insta"), 9 * 60, 180, weekdays))
        mgr.materialize()
        mgr.materialize()
        assertEquals(2, sessions.rows.value.size) // today (running) and tomorrow, within 36 h
        assertTrue(sessions.rows.value.any { it.isActive(now) })
    }

    @Test fun `deleting a schedule removes upcoming occurrences but keeps the running one`() = runTest {
        val now = monday9.plusSeconds(1800)
        val sessions = FakeSessions()
        val mgr = ScheduleManager(FakeSchedules(), sessions, { now }, { zone })
        val id = mgr.create(RecurringSchedule(0, "Work", setOf("insta"), 9 * 60, 180, weekdays))
        mgr.delete(id)
        assertEquals(1, sessions.rows.value.size)
        assertTrue(sessions.rows.value.single().isActive(now))
    }
}
