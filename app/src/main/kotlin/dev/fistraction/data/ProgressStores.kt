package dev.fistraction.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.fistraction.core.progress.ActivityLog
import dev.fistraction.core.progress.AttemptEvent
import dev.fistraction.core.progress.Interval
import dev.fistraction.core.progress.QuestClaim
import dev.fistraction.core.session.RecurringSchedule
import dev.fistraction.core.session.ScheduleRepository
import dev.fistraction.core.session.SessionMode
import dev.fistraction.data.db.AttemptEventDao
import dev.fistraction.data.db.AttemptEventEntity
import dev.fistraction.data.db.CoverageDao
import dev.fistraction.data.db.CoverageEntity
import dev.fistraction.data.db.ProgressDao
import dev.fistraction.data.db.QuestClaimEntity
import dev.fistraction.data.db.AchievementUnlockEntity
import dev.fistraction.data.db.ScheduleDao
import dev.fistraction.data.db.ScheduleEntity
import dev.fistraction.data.db.SessionDao
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Instant

/** Records when the blocker service was running. */
class CoverageRecorder(private val dao: CoverageDao) {
    suspend fun open(now: Instant): Long = dao.insert(CoverageEntity(startEpochMillis = now.toEpochMilli(), endEpochMillis = now.toEpochMilli()))
    suspend fun extend(id: Long, now: Instant) = dao.extend(id, now.toEpochMilli())
}

class ActivityStore(
    private val sessions: SessionDao,
    private val coverage: CoverageDao,
    private val attempts: AttemptEventDao,
) {
    fun observeLog(): Flow<ActivityLog> = combine(
        sessions.observeAll().map { rows -> rows.map { it.toModel() } },
        coverage.observeAll().map { rows -> rows.map { Interval(Instant.ofEpochMilli(it.startEpochMillis), Instant.ofEpochMilli(it.endEpochMillis)) } },
        attempts.observeAll().map { rows -> rows.map { AttemptEvent(it.sessionId, it.packageName, Instant.ofEpochMilli(it.atEpochMillis)) } },
    ) { s, c, a -> ActivityLog(s, c, a) }.distinctUntilChanged()

    suspend fun recordAttempt(sessionId: Long, packageName: String, at: Instant) =
        attempts.insert(AttemptEventEntity(sessionId = sessionId, packageName = packageName, atEpochMillis = at.toEpochMilli()))
}

class RewardStore(private val dao: ProgressDao) {
    fun observeClaims(): Flow<List<QuestClaim>> = dao.observeClaims().map { rows ->
        rows.map { QuestClaim(it.questId, it.periodKey, it.xp, Instant.ofEpochMilli(it.claimedAtEpochMillis)) }
    }

    fun observeUnlocks(): Flow<Map<String, Instant>> = dao.observeUnlocks().map { rows ->
        rows.associate { it.id to Instant.ofEpochMilli(it.unlockedAtEpochMillis) }
    }

    /** False if this quest was already claimed for this period. */
    suspend fun claim(questId: String, periodKey: String, xp: Int, now: Instant): Boolean =
        dao.insertClaim(QuestClaimEntity(questId, periodKey, xp, now.toEpochMilli())) > 0

    suspend fun unlock(ids: Collection<String>, now: Instant) =
        dao.insertUnlocks(ids.map { AchievementUnlockEntity(it, now.toEpochMilli()) })
}

class RoomScheduleRepository(private val dao: ScheduleDao) : ScheduleRepository {
    override fun observeAll(): Flow<List<RecurringSchedule>> = dao.observeAll().map { rows ->
        rows.map {
            RecurringSchedule(
                id = it.id,
                name = it.name,
                packages = it.packages.split('\n').filterTo(mutableSetOf()) { p -> p.isNotBlank() },
                startMinuteOfDay = it.startMinuteOfDay,
                durationMinutes = it.durationMinutes,
                days = DayOfWeek.entries.filterTo(mutableSetOf()) { d -> it.daysMask and (1 shl d.ordinal) != 0 },
                mode = SessionMode.entries.find { m -> m.name == it.mode } ?: SessionMode.NORMAL,
                enabled = it.enabled,
            )
        }
    }

    override suspend fun insert(schedule: RecurringSchedule): Long = dao.insert(
        ScheduleEntity(
            name = schedule.name,
            packages = schedule.packages.sorted().joinToString("\n"),
            startMinuteOfDay = schedule.startMinuteOfDay,
            durationMinutes = schedule.durationMinutes,
            daysMask = schedule.days.fold(0) { m, d -> m or (1 shl d.ordinal) },
            mode = schedule.mode.name,
            enabled = schedule.enabled,
        ),
    )

    override suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)
    override suspend fun delete(id: Long) = dao.delete(id)
}

data class UserPrefs(
    val displayName: String = "Hunter",
    val dailyGoalMinutes: Int = 60,
    val defaultDurationMinutes: Int = 60,
    val defaultMode: SessionMode = SessionMode.NORMAL,
    val reduceMotion: Boolean = false,
    val welcomeSeen: Boolean = false,
    /** Highest level the user has been shown; a higher computed level triggers the level-up screen. */
    val lastSeenLevel: Int = 0,
)

class UserPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("user", Context.MODE_PRIVATE)

    val flow: Flow<UserPrefs> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun read(): UserPrefs {
        val d = UserPrefs()
        return UserPrefs(
            displayName = prefs.getString("name", null)?.takeIf { it.isNotBlank() } ?: d.displayName,
            dailyGoalMinutes = prefs.getInt("goal", d.dailyGoalMinutes),
            defaultDurationMinutes = prefs.getInt("duration", d.defaultDurationMinutes),
            defaultMode = SessionMode.entries.find { it.name == prefs.getString("mode", null) } ?: d.defaultMode,
            reduceMotion = prefs.getBoolean("reduce_motion", d.reduceMotion),
            welcomeSeen = prefs.getBoolean("welcome_seen", d.welcomeSeen),
            lastSeenLevel = prefs.getInt("last_level", d.lastSeenLevel),
        )
    }

    fun update(transform: (UserPrefs) -> UserPrefs) {
        val n = transform(read())
        prefs.edit {
            putString("name", n.displayName.trim().take(24))
            putInt("goal", n.dailyGoalMinutes.coerceIn(15, 16 * 60))
            putInt("duration", n.defaultDurationMinutes.coerceIn(1, 24 * 60))
            putString("mode", n.defaultMode.name)
            putBoolean("reduce_motion", n.reduceMotion)
            putBoolean("welcome_seen", n.welcomeSeen)
            putInt("last_level", n.lastSeenLevel)
        }
    }
}
