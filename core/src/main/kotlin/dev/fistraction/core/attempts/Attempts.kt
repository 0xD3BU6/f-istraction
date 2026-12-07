package dev.fistraction.core.attempts

import java.time.Duration
import java.time.Instant

enum class EscalationLevel { REMINDER, PROMINENT, DISTRACTION_FREE }

/**
 * Escalation thresholds, counted per app per session. Defaults follow the brief:
 * attempt 1 reminder, attempts 2–3 prominent, attempt 4+ distraction-free.
 *
 * [waitSeconds] delays the "Go to home screen" button on the distraction-free screen. It is
 * capped so the friction never becomes a trap; calls and other allowed apps dismiss the
 * screen immediately regardless.
 */
data class EscalationConfig(
    val enabled: Boolean = true,
    val prominentFrom: Int = 2,
    val distractionFreeFrom: Int = 4,
    val waitSeconds: Int = 10,
) {
    fun normalized(): EscalationConfig {
        val prominent = prominentFrom.coerceIn(2, MAX_THRESHOLD)
        return copy(
            prominentFrom = prominent,
            distractionFreeFrom = distractionFreeFrom.coerceIn(prominent, MAX_THRESHOLD),
            waitSeconds = waitSeconds.coerceIn(0, MAX_WAIT_SECONDS),
        )
    }

    fun levelFor(attempt: Int): EscalationLevel {
        val c = normalized()
        return when {
            !c.enabled -> EscalationLevel.REMINDER
            attempt >= c.distractionFreeFrom -> EscalationLevel.DISTRACTION_FREE
            attempt >= c.prominentFrom -> EscalationLevel.PROMINENT
            else -> EscalationLevel.REMINDER
        }
    }

    companion object {
        const val MAX_THRESHOLD = 20
        const val MAX_WAIT_SECONDS = 30
    }
}

data class AttemptRecord(
    val sessionId: Long,
    val packageName: String,
    val count: Int,
    val lastAttemptAt: Instant,
)

data class AttemptOutcome(val record: AttemptRecord, val counted: Boolean)

/**
 * In-memory attempt counter so the enforcement hot path never waits on disk. Callers seed
 * it from storage and persist records whose outcome is `counted`.
 *
 * One launch can emit several window events (splash, main activity, dialogs), so events
 * for the same app within [debounce] of the last counted attempt are folded into it.
 * Counters are keyed by session id, so they reset naturally when a session ends.
 */
class AttemptTracker(private val debounce: Duration = Duration.ofSeconds(3)) {
    private val records = mutableMapOf<Pair<Long, String>, AttemptRecord>()

    fun seed(stored: Collection<AttemptRecord>) {
        for (r in stored) {
            val key = r.sessionId to r.packageName
            val existing = records[key]
            if (existing == null || r.count > existing.count) records[key] = r
        }
    }

    /** Drops counters for sessions that are no longer relevant. */
    fun retainSessions(sessionIds: Set<Long>) {
        records.keys.retainAll { it.first in sessionIds }
    }

    fun record(sessionId: Long, packageName: String, now: Instant): AttemptOutcome {
        val key = sessionId to packageName
        val existing = records[key]
        if (existing != null && Duration.between(existing.lastAttemptAt, now) < debounce) {
            return AttemptOutcome(existing, counted = false)
        }
        val updated = AttemptRecord(sessionId, packageName, (existing?.count ?: 0) + 1, now)
        records[key] = updated
        return AttemptOutcome(updated, counted = true)
    }
}

interface AttemptRepository {
    suspend fun forSessions(sessionIds: Set<Long>): List<AttemptRecord>
    suspend fun upsert(record: AttemptRecord)
}

interface EscalationSettings {
    val config: kotlinx.coroutines.flow.Flow<EscalationConfig>
    suspend fun update(transform: (EscalationConfig) -> EscalationConfig)
}
