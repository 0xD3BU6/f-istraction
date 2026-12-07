package dev.fistraction.data

import android.content.Context
import android.content.SharedPreferences
import dev.fistraction.core.attempts.AttemptRecord
import dev.fistraction.core.attempts.AttemptRepository
import dev.fistraction.core.attempts.EscalationConfig
import dev.fistraction.core.attempts.EscalationSettings
import dev.fistraction.data.db.AttemptDao
import dev.fistraction.data.db.AttemptEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.time.Instant

class RoomAttemptRepository(private val dao: AttemptDao) : AttemptRepository {
    override suspend fun forSessions(sessionIds: Set<Long>): List<AttemptRecord> =
        if (sessionIds.isEmpty()) emptyList() else dao.forSessions(sessionIds).map {
            AttemptRecord(it.sessionId, it.packageName, it.count, Instant.ofEpochMilli(it.lastAttemptAtEpochMillis))
        }

    override suspend fun upsert(record: AttemptRecord) = dao.upsert(
        AttemptEntity(record.sessionId, record.packageName, record.count, record.lastAttemptAt.toEpochMilli()),
    )

    fun observeTotal(sessionId: Long): Flow<Int> = dao.observeTotal(sessionId)
}

/**
 * Four scalar values do not justify a table or a DataStore dependency. SharedPreferences
 * change listeners give a Flow that the enforcement service observes.
 */
class PrefsEscalationSettings(context: Context) : EscalationSettings {
    private val prefs = context.getSharedPreferences("escalation", Context.MODE_PRIVATE)

    override val config: Flow<EscalationConfig> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    override suspend fun update(transform: (EscalationConfig) -> EscalationConfig) = withContext(Dispatchers.IO) {
        val next = transform(read()).normalized()
        prefs.edit()
            .putBoolean(KEY_ENABLED, next.enabled)
            .putInt(KEY_PROMINENT, next.prominentFrom)
            .putInt(KEY_DISTRACTION_FREE, next.distractionFreeFrom)
            .putInt(KEY_WAIT, next.waitSeconds)
            .apply()
    }

    private fun read(): EscalationConfig {
        val d = EscalationConfig()
        return EscalationConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, d.enabled),
            prominentFrom = prefs.getInt(KEY_PROMINENT, d.prominentFrom),
            distractionFreeFrom = prefs.getInt(KEY_DISTRACTION_FREE, d.distractionFreeFrom),
            waitSeconds = prefs.getInt(KEY_WAIT, d.waitSeconds),
        ).normalized()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_PROMINENT = "prominent_from"
        const val KEY_DISTRACTION_FREE = "distraction_free_from"
        const val KEY_WAIT = "wait_seconds"
    }
}
