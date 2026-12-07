package dev.fistraction.core.session

import dev.fistraction.core.attempts.EscalationConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant

/** How strict a session's block screen is. */
enum class SessionMode {
    /** The user's escalation settings, unchanged. */
    NORMAL,

    /** Every attempt after the first goes straight to the distraction-free screen, with a longer wait. */
    STRICT,

    /** Normal blocking. Finishing with zero attempts to open a blocked app doubles the session's XP. */
    CHALLENGE;

    fun escalation(base: EscalationConfig): EscalationConfig = when (this) {
        NORMAL, CHALLENGE -> base
        STRICT -> base.copy(
            enabled = true,
            prominentFrom = 2,
            distractionFreeFrom = 2,
            waitSeconds = maxOf(base.waitSeconds, 20),
        )
    }
}

/**
 * A blocking session. The package set is a snapshot taken when the session is created, so
 * editing the block list later does not weaken a session that is already running.
 */
data class FocusSession(
    val id: Long,
    val packages: Set<String>,
    val startedAt: Instant,
    val endsAt: Instant,
    val mode: SessionMode = SessionMode.NORMAL,
    /** Set when the session was created from a recurring schedule. */
    val scheduleId: Long? = null,
) {
    fun isActive(now: Instant): Boolean = !now.isBefore(startedAt) && now.isBefore(endsAt)

    fun isUpcoming(now: Instant): Boolean = now.isBefore(startedAt)

    fun hasEnded(now: Instant): Boolean = !now.isBefore(endsAt)

    fun remaining(now: Instant): Duration =
        if (now.isBefore(endsAt)) Duration.between(now, endsAt) else Duration.ZERO

    val planned: Duration get() = Duration.between(startedAt, endsAt)
}

interface SessionRepository {
    /** Sessions that end after [since], newest end first. Includes upcoming sessions. */
    fun observeEndingAfter(since: Instant): Flow<List<FocusSession>>

    /** Every stored session, used for history and statistics. */
    fun observeAll(): Flow<List<FocusSession>>

    /**
     * Inserts a session. Returns the new id, or `null` if a session for the same
     * ([scheduleId], [occurrenceKey]) already exists.
     */
    suspend fun insert(
        packages: Set<String>,
        startedAt: Instant,
        endsAt: Instant,
        mode: SessionMode = SessionMode.NORMAL,
        scheduleId: Long? = null,
        occurrenceKey: String? = null,
    ): Long?

    /** Removes sessions of [scheduleId] that have not started yet (used when a schedule is deleted). */
    suspend fun deleteUpcomingForSchedule(scheduleId: Long, now: Instant)
}

sealed interface StartResult {
    data class Started(val session: FocusSession) : StartResult
    data object NoApps : StartResult
    data class InvalidDuration(val min: Duration, val max: Duration) : StartResult
    data object InvalidStart : StartResult
}

/**
 * Starts sessions. Remaining time is always derived from persisted timestamps, never from an
 * in-memory countdown, so it survives process death and reboot.
 *
 * Sessions cannot be ended early from inside the app by design. Ended sessions are kept as
 * history for statistics.
 */
class SessionManager(
    private val repository: SessionRepository,
    private val clock: () -> Instant,
) {
    /** Active and upcoming sessions. Activity is a function of time, so callers combine this with a ticker. */
    fun observeCandidates(): Flow<List<FocusSession>> = repository.observeEndingAfter(clock())

    fun observeHistory(): Flow<List<FocusSession>> = repository.observeAll()

    /**
     * Starts a session now, or at [startAt] for a one-off scheduled session.
     */
    suspend fun startCountdown(
        packages: Set<String>,
        duration: Duration,
        mode: SessionMode = SessionMode.NORMAL,
        startAt: Instant? = null,
    ): StartResult {
        if (packages.isEmpty()) return StartResult.NoApps
        if (duration < MIN_DURATION || duration > MAX_DURATION) {
            return StartResult.InvalidDuration(MIN_DURATION, MAX_DURATION)
        }
        val now = clock()
        val start = startAt ?: now
        if (start.isBefore(now.minusSeconds(60)) || start.isAfter(now.plus(MAX_SCHEDULE_AHEAD))) {
            return StartResult.InvalidStart
        }
        val begin = if (start.isBefore(now)) now else start
        val end = begin.plus(duration)
        val id = repository.insert(packages, begin, end, mode) ?: return StartResult.InvalidStart
        return StartResult.Started(FocusSession(id, packages, begin, end, mode))
    }

    suspend fun activeNow(): List<FocusSession> {
        val now = clock()
        return repository.observeEndingAfter(now).first().filter { it.isActive(now) }
    }

    companion object {
        val MIN_DURATION: Duration = Duration.ofMinutes(1)
        val MAX_DURATION: Duration = Duration.ofHours(24)
        val MAX_SCHEDULE_AHEAD: Duration = Duration.ofDays(7)
    }
}
