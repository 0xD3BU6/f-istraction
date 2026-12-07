package dev.fistraction.core.progress

import dev.fistraction.core.session.FocusSession
import dev.fistraction.core.session.SessionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private val zone: ZoneId = ZoneOffset.UTC
private fun at(date: String, time: String): Instant = Instant.parse("${date}T${time}:00Z")
private fun s(id: Long, start: Instant, minutes: Long, mode: SessionMode = SessionMode.NORMAL) =
    FocusSession(id, setOf("insta"), start, start.plus(Duration.ofMinutes(minutes)), mode)

class IntervalsTest {
    @Test fun `union merges overlaps and intersect keeps common parts`() {
        val a = Intervals.union(listOf(Interval(at("2026-01-01", "10:00"), at("2026-01-01", "11:00")), Interval(at("2026-01-01", "10:30"), at("2026-01-01", "12:00"))))
        assertEquals(listOf(Interval(at("2026-01-01", "10:00"), at("2026-01-01", "12:00"))), a)
        val b = listOf(Interval(at("2026-01-01", "11:00"), at("2026-01-01", "13:00")))
        assertEquals(Duration.ofHours(1), Intervals.intersect(a, b).single().duration)
    }
}

class ProgressCalculatorTest {
    private val day = "2026-01-05" // a Monday

    @Test fun `only covered session time counts as anti-distraction time`() {
        val session = s(1, at(day, "09:00"), 120)
        val coverage = listOf(Interval(at(day, "08:00"), at(day, "10:00"))) // blocker died at 10:00
        val calc = ProgressCalculator(ActivityLog(listOf(session), coverage, emptyList()), at(day, "12:00"), zone)
        val stats = calc.dayStats(LocalDate.parse(day))
        assertEquals(Duration.ofHours(2), stats.protectedTime)
        assertEquals(Duration.ofHours(1), stats.verified)
        val o = calc.outcomes.single()
        assertTrue(o.ended)
        assertFalse("50% verified is not completed", o.completed)
    }

    @Test fun `a fully covered session is completed and counted on the day it ends`() {
        val session = s(1, at(day, "23:00"), 120)
        val coverage = listOf(Interval(at(day, "22:00"), at("2026-01-06", "02:00")))
        val calc = ProgressCalculator(ActivityLog(listOf(session), coverage, emptyList()), at("2026-01-06", "03:00"), zone)
        assertEquals(Duration.ofHours(1), calc.dayStats(LocalDate.parse(day)).verified)
        assertEquals(0, calc.dayStats(LocalDate.parse(day)).completedSessions)
        assertEquals(1, calc.dayStats(LocalDate.parse("2026-01-06")).completedSessions)
    }

    @Test fun `running sessions only count up to now`() {
        val session = s(1, at(day, "10:00"), 60)
        val coverage = listOf(Interval(at(day, "10:00"), at(day, "11:00")))
        val calc = ProgressCalculator(ActivityLog(listOf(session), coverage, emptyList()), at(day, "10:20"), zone)
        assertEquals(Duration.ofMinutes(20), calc.dayStats(LocalDate.parse(day)).verified)
        assertFalse(calc.outcomes.single().ended)
    }

    @Test fun `streak counts goal days and today only once met`() {
        val sessions = (0L..2L).map { i -> s(i + 1, at(day, "09:00").plus(Duration.ofDays(i)), 60) }
        val coverage = listOf(Interval(at(day, "00:00"), at("2026-01-09", "00:00")))
        val log = ActivityLog(sessions, coverage, emptyList())
        // Day 3 (Jan 7) at 09:30: today's goal (60) not met yet, streak runs to yesterday = 2.
        assertEquals(StreakInfo(2, 2), ProgressCalculator(log, at("2026-01-07", "09:30"), zone).streak(60))
        assertEquals(StreakInfo(3, 3), ProgressCalculator(log, at("2026-01-07", "12:00"), zone).streak(60))
    }
}

class LevelingTest {
    @Test fun `xp curve matches the design`() {
        assertEquals(1, Leveling.info(0).level)
        assertEquals(2, Leveling.info(100).level)
        val l12 = Leveling.info(Leveling.totalFor(12) + 842)
        assertEquals(12, l12.level)
        assertEquals(842, l12.xpIntoLevel)
        assertEquals(1200, l12.xpForNext)
        assertEquals("Focus Hunter", l12.title)
        assertEquals(100, Leveling.info(Long.MAX_VALUE / 2).level)
    }

    @Test fun `session xp, completion bonus and perfect challenge`() {
        val session = s(1, at("2026-01-05", "09:00"), 60, SessionMode.CHALLENGE)
        val o = SessionOutcome(session, Duration.ofMinutes(60), attempts = 0, ended = true, completed = true)
        assertEquals((30 + 50) * 2, XpRules.sessionXp(o))
        assertEquals(30 + 50, XpRules.sessionXp(o.copy(attempts = 1)))
        assertEquals(15, XpRules.sessionXp(o.copy(verified = Duration.ofMinutes(35), completed = false)))
    }
}

class QuestAndAchievementTest {
    private val day = "2026-01-05"

    @Test fun `quests complete, claims are once per period, achievements unlock`() {
        val session = s(1, at(day, "08:00"), 180)
        val coverage = listOf(Interval(at(day, "07:00"), at(day, "12:00")))
        val log = ActivityLog(listOf(session), coverage, emptyList())
        val now = at(day, "12:00")
        val snap = ProgressEngine.compute(log, emptyList(), emptyMap(), goalMinutes = 60, now = now, zone = zone)
        val byId = snap.quests.associateBy { it.definition.id }
        assertEquals(QuestState.COMPLETED, byId.getValue("stay_off_social").state)
        assertEquals(QuestState.COMPLETED, byId.getValue("first_step").state)
        assertEquals(QuestState.COMPLETED, byId.getValue("morning_focus").state) // 4h before noon
        assertEquals(QuestState.COMPLETED, byId.getValue("keep_distance").state)
        assertEquals(QuestState.IN_PROGRESS, byId.getValue("digital_minimalist").state)
        assertEquals(listOf("first_step"), snap.newlyUnlocked.map { it.id })

        val claim = QuestClaim("first_step", byId.getValue("first_step").periodKey, 50, now)
        val after = ProgressEngine.compute(log, listOf(claim), mapOf("first_step" to now), 60, now, zone)
        assertEquals(QuestState.CLAIMED, after.quests.first { it.definition.id == "first_step" }.state)
        assertEquals(snap.xp.total + 50, after.xp.total)
        assertTrue(after.newlyUnlocked.isEmpty())

        // Next day the daily quest is available again.
        val tomorrow = ProgressEngine.compute(log, listOf(claim), mapOf("first_step" to now), 60, at("2026-01-06", "10:00"), zone)
        assertEquals(QuestState.IN_PROGRESS, tomorrow.quests.first { it.definition.id == "first_step" }.state)
    }
}
