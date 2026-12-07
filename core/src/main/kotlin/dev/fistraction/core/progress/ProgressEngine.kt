package dev.fistraction.core.progress

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

data class XpBreakdown(val sessions: Long, val quests: Long, val achievements: Long) {
    val total: Long get() = sessions + quests + achievements
}

/** Everything the progress screens show, computed in one pass from stored facts. */
data class ProgressSnapshot(
    val calculator: ProgressCalculator,
    val xp: XpBreakdown,
    val level: LevelInfo,
    val streak: StreakInfo,
    val goalMinutes: Int,
    val today: DayStats,
    val weekVerified: Duration,
    val lifetimeVerified: Duration,
    val completedSessions: Int,
    val quests: List<QuestProgress>,
    val claims: List<QuestClaim>,
    val achievements: List<AchievementStatus>,
    /** Achievements whose condition is met but are not stored yet; the caller persists them. */
    val newlyUnlocked: List<AchievementDefinition>,
) {
    val goalFraction: Float
        get() = if (goalMinutes <= 0) 0f else (today.verifiedMinutes.toFloat() / goalMinutes).coerceIn(0f, 1f)
}

object ProgressEngine {
    fun compute(
        log: ActivityLog,
        claims: List<QuestClaim>,
        unlocked: Map<String, Instant>,
        goalMinutes: Int,
        now: Instant,
        zone: ZoneId,
    ): ProgressSnapshot {
        val calc = ProgressCalculator(log, now, zone)
        val sessionXp = calc.outcomes.sumOf { XpRules.sessionXp(it).toLong() }
        val questXp = claims.sumOf { it.xp.toLong() }
        val streak = calc.streak(goalMinutes)
        val completed = calc.outcomes.count { it.completed }
        val bestDay = calc.bestDay(calc.firstDay, calc.today)?.verified ?: Duration.ZERO

        // Pass 1: achievements that don't depend on level (these may award XP).
        val levelFree = AchievementCatalog.all.filter { !it.levelBased }
        val facts0 = AchievementFacts(completed, streak.longest, level = 0, bestDayMinutes = bestDay.toMinutes())
        val unlockedIds = unlocked.keys.toMutableSet()
        levelFree.filter { it.condition(facts0) }.forEach { unlockedIds += it.id }
        val achievementXp = AchievementCatalog.all.filter { it.id in unlockedIds }.sumOf { it.xp.toLong() }

        val xp = XpBreakdown(sessionXp, questXp, achievementXp)
        val level = Leveling.info(xp.total)

        // Pass 2: level-based achievements (no XP, so the level above stays correct).
        val facts = facts0.copy(level = level.level)
        AchievementCatalog.all.filter { it.levelBased && it.condition(facts) }.forEach { unlockedIds += it.id }

        val statuses = AchievementCatalog.all.map { def ->
            AchievementStatus(def, unlocked[def.id] ?: if (def.id in unlockedIds) now else null)
        }
        val newly = AchievementCatalog.all.filter { it.id in unlockedIds && it.id !in unlocked }

        return ProgressSnapshot(
            calculator = calc,
            xp = xp,
            level = level,
            streak = streak,
            goalMinutes = goalMinutes,
            today = calc.dayStats(calc.today),
            weekVerified = calc.verifiedIn(calc.range(calc.weekStart(calc.today), calc.today)),
            lifetimeVerified = calc.verifiedIn(calc.range(calc.firstDay, calc.today)),
            completedSessions = completed,
            quests = QuestEvaluator.evaluate(calc, claims, goalMinutes),
            claims = claims.sortedByDescending { it.claimedAt },
            achievements = statuses,
            newlyUnlocked = newly,
        )
    }
}
