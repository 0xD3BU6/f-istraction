package dev.fistraction.data

import dev.fistraction.core.progress.ProgressEngine
import dev.fistraction.core.progress.ProgressSnapshot
import dev.fistraction.core.progress.QuestProgress
import dev.fistraction.core.progress.QuestState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Single source of the progress snapshot for every screen. Recomputed when stored facts
 * change and every 30 s so running sessions and day boundaries are reflected.
 */
class ProgressRepository(
    private val activity: ActivityStore,
    private val rewards: RewardStore,
    private val prefs: UserPrefsStore,
    private val scope: CoroutineScope,
) {
    private val ticker = flow {
        while (true) {
            emit(Unit)
            delay(30_000)
        }
    }

    val snapshot: SharedFlow<ProgressSnapshot> = combine(
        activity.observeLog(),
        rewards.observeClaims(),
        rewards.observeUnlocks(),
        prefs.flow.map { it.dailyGoalMinutes }.distinctUntilChanged(),
        ticker,
    ) { log, claims, unlocks, goal, _ ->
        ProgressEngine.compute(log, claims, unlocks, goal, Instant.now(), ZoneId.systemDefault())
    }
        .flowOn(Dispatchers.Default)
        .onEach { snap ->
            // Persist unlocks so the unlock date is the day it first happened.
            if (snap.newlyUnlocked.isNotEmpty()) {
                scope.launch(Dispatchers.IO) { rewards.unlock(snap.newlyUnlocked.map { it.id }, Instant.now()) }
            }
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(10_000), replay = 1)

    /** Claims a completed quest. Returns the XP awarded, or 0 if it wasn't claimable. */
    suspend fun claim(quest: QuestProgress): Int {
        if (quest.state != QuestState.COMPLETED) return 0
        val ok = rewards.claim(quest.definition.id, quest.periodKey, quest.definition.xp, Instant.now())
        return if (ok) quest.definition.xp else 0
    }

    fun observeLevel(): Flow<Int> = snapshot.map { it.level.level }.distinctUntilChanged()
}
