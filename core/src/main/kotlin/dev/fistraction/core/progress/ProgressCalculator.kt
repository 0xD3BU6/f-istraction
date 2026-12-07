package dev.fistraction.core.progress

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Derives all statistics from an [ActivityLog]. Pure and deterministic for a given `now`, so
 * the same metric means the same thing on every screen.
 */
class ProgressCalculator(
    log: ActivityLog,
    val now: Instant,
    val zone: ZoneId,
) {
    private val coverage = Intervals.union(log.coverage.mapNotNull { clip(it) })
    private val protected = Intervals.union(log.sessions.mapNotNull { clip(Interval(it.startedAt, it.endsAt)) })
    private val verified = Intervals.intersect(protected, coverage)
    private val attemptsBySession = log.attempts.groupingBy { it.sessionId }.eachCount()
    val attempts: List<AttemptEvent> = log.attempts

    val today: LocalDate = now.atZone(zone).toLocalDate()

    val outcomes: List<SessionOutcome> = log.sessions
        .filter { !it.startedAt.isAfter(now) }
        .map { s ->
            val v = Intervals.totalWithin(coverage, Interval(s.startedAt, minOf(s.endsAt, now)))
            val ended = s.hasEnded(now)
            val planned = s.planned.seconds.coerceAtLeast(1)
            SessionOutcome(
                session = s,
                verified = v,
                attempts = attemptsBySession[s.id] ?: 0,
                ended = ended,
                completed = ended && v.seconds >= planned * SessionOutcome.COMPLETION_RATIO,
            )
        }
        .sortedByDescending { it.session.startedAt }

    /** Earliest day with any session, or today. */
    val firstDay: LocalDate = log.sessions.minOfOrNull { it.startedAt }?.atZone(zone)?.toLocalDate() ?: today

    private fun clip(i: Interval): Interval? = if (i.start.isAfter(now)) null else Interval(i.start, minOf(i.end, now))

    fun dayRange(date: LocalDate): Interval =
        Interval(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())

    fun range(from: LocalDate, toInclusive: LocalDate): Interval =
        Interval(from.atStartOfDay(zone).toInstant(), toInclusive.plusDays(1).atStartOfDay(zone).toInstant())

    fun verifiedIn(range: Interval): Duration = Intervals.totalWithin(verified, range)

    fun protectedIn(range: Interval): Duration = Intervals.totalWithin(protected, range)

    /** Sessions whose end falls in [range]; a session belongs to the day it ends. */
    fun outcomesEndingIn(range: Interval): List<SessionOutcome> =
        outcomes.filter { it.ended && !it.session.endsAt.isBefore(range.start) && it.session.endsAt.isBefore(range.end) }

    fun attemptsIn(range: Interval): List<AttemptEvent> =
        attempts.filter { !it.at.isBefore(range.start) && it.at.isBefore(range.end) }

    fun dayStats(date: LocalDate): DayStats {
        val r = dayRange(date)
        val ended = outcomesEndingIn(r)
        val completed = ended.filter { it.completed }
        val noon = date.atTime(LocalTime.NOON).atZone(zone).toInstant()
        return DayStats(
            date = date,
            protectedTime = protectedIn(r),
            verified = verifiedIn(r),
            completedSessions = completed.size,
            attempts = attemptsIn(r).size,
            longestCompleted = completed.maxOfOrNull { it.session.planned } ?: Duration.ZERO,
            morningVerified = verifiedIn(Interval(r.start, noon)),
            cleanHourSessions = completed.count { it.attempts == 0 && it.session.planned >= Duration.ofMinutes(60) },
            longSessions = completed.count { it.session.planned >= Duration.ofMinutes(90) },
        )
    }

    fun days(from: LocalDate, toInclusive: LocalDate): List<DayStats> {
        val out = mutableListOf<DayStats>()
        var d = from
        while (!d.isAfter(toInclusive)) {
            out += dayStats(d)
            d = d.plusDays(1)
        }
        return out
    }

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * A streak counts consecutive days on which anti-distraction time reached [goalMinutes].
     * Today extends the streak once the goal is met; until then the streak runs to yesterday.
     */
    fun streak(goalMinutes: Int): StreakInfo {
        if (goalMinutes <= 0) return StreakInfo(0, 0)
        val met = days(firstDay, today).associate { it.date to (it.verifiedMinutes >= goalMinutes) }
        var current = 0
        var d = if (met[today] == true) today else today.minusDays(1)
        while (met[d] == true) {
            current++
            d = d.minusDays(1)
        }
        var longest = 0
        var run = 0
        var x = firstDay
        while (!x.isAfter(today)) {
            run = if (met[x] == true) run + 1 else 0
            longest = maxOf(longest, run)
            x = x.plusDays(1)
        }
        return StreakInfo(current, longest)
    }

    /** Best single day of anti-distraction time in the range (inclusive). */
    fun bestDay(from: LocalDate, toInclusive: LocalDate): DayStats? =
        days(from, toInclusive).filter { it.verified > Duration.ZERO }.maxByOrNull { it.verified }
}
