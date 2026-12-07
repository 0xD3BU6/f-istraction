package dev.fistraction.core.progress

import dev.fistraction.core.session.FocusSession
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Half-open time interval [start, end). */
data class Interval(val start: Instant, val end: Instant) {
    val duration: Duration get() = if (end.isAfter(start)) Duration.between(start, end) else Duration.ZERO

    fun intersect(other: Interval): Interval? {
        val s = maxOf(start, other.start)
        val e = minOf(end, other.end)
        return if (e.isAfter(s)) Interval(s, e) else null
    }
}

object Intervals {
    /** Sorted, non-overlapping union. */
    fun union(items: Iterable<Interval>): List<Interval> {
        val sorted = items.filter { it.end.isAfter(it.start) }.sortedBy { it.start }
        val out = mutableListOf<Interval>()
        for (i in sorted) {
            val last = out.lastOrNull()
            if (last != null && !i.start.isAfter(last.end)) {
                out[out.lastIndex] = Interval(last.start, maxOf(last.end, i.end))
            } else {
                out += i
            }
        }
        return out
    }

    /** Intersection of two sorted unions. */
    fun intersect(a: List<Interval>, b: List<Interval>): List<Interval> {
        val out = mutableListOf<Interval>()
        var i = 0
        var j = 0
        while (i < a.size && j < b.size) {
            a[i].intersect(b[j])?.let { out += it }
            if (a[i].end.isBefore(b[j].end)) i++ else j++
        }
        return out
    }

    fun totalWithin(union: List<Interval>, range: Interval): Duration =
        union.fold(Duration.ZERO) { acc, i -> acc + (i.intersect(range)?.duration ?: Duration.ZERO) }
}

data class AttemptEvent(val sessionId: Long, val packageName: String, val at: Instant)

/**
 * Everything the progress layer needs, read from local storage.
 *
 * [coverage] are periods during which the blocker service was confirmed running. Time inside a
 * session only counts as anti-distraction time when it is also covered, so a killed or
 * switched-off blocker never earns credit.
 */
data class ActivityLog(
    val sessions: List<FocusSession>,
    val coverage: List<Interval>,
    val attempts: List<AttemptEvent>,
)

data class SessionOutcome(
    val session: FocusSession,
    /** Covered time inside the session, up to now. */
    val verified: Duration,
    val attempts: Int,
    val ended: Boolean,
    /** Ended with at least [COMPLETION_RATIO] of its planned time verified. */
    val completed: Boolean,
) {
    val interrupted: Boolean get() = ended && !completed

    companion object {
        const val COMPLETION_RATIO = 0.8
    }
}

data class DayStats(
    val date: LocalDate,
    /** Time a session was scheduled to protect, whether or not the blocker ran. */
    val protectedTime: Duration,
    /** Anti-distraction time: protected time while the blocker was confirmed running. */
    val verified: Duration,
    val completedSessions: Int,
    val attempts: Int,
    val longestCompleted: Duration,
    val morningVerified: Duration,
    val cleanHourSessions: Int,
    val longSessions: Int,
) {
    val verifiedMinutes: Long get() = verified.toMinutes()
}

data class StreakInfo(val current: Int, val longest: Int)
