package dev.fistraction.core.progress

import dev.fistraction.core.session.SessionMode
import java.time.Duration

data class LevelInfo(
    val level: Int,
    val totalXp: Long,
    /** XP earned inside the current level. */
    val xpIntoLevel: Long,
    /** XP needed to go from this level to the next; 0 at max level. */
    val xpForNext: Long,
    val title: String,
) {
    val isMax: Boolean get() = level >= Leveling.MAX_LEVEL
    val fraction: Float get() = if (xpForNext <= 0) 1f else (xpIntoLevel.toFloat() / xpForNext).coerceIn(0f, 1f)
}

data class Rank(val fromLevel: Int, val title: String)

object Leveling {
    const val MAX_LEVEL = 100

    /** Easy to edit: the title applies from [Rank.fromLevel] until the next rank. */
    val RANKS = listOf(
        Rank(1, "Novice"),
        Rank(6, "Apprentice"),
        Rank(11, "Focus Hunter"),
        Rank(21, "Disciplined Hunter"),
        Rank(31, "Shadow Hunter"),
        Rank(51, "Elite Hunter"),
        Rank(76, "Sovereign"),
    )

    /** Going from level L to L+1 costs 100·L XP (Lv 12 → 13 needs 1200). */
    fun xpToNext(level: Int): Long = if (level >= MAX_LEVEL) 0 else 100L * level

    /** Total XP needed to reach [level]. */
    fun totalFor(level: Int): Long = 50L * level * (level - 1)

    fun titleFor(level: Int): String = RANKS.last { level >= it.fromLevel }.title

    fun info(totalXp: Long): LevelInfo {
        val xp = totalXp.coerceAtLeast(0)
        var level = 1
        while (level < MAX_LEVEL && totalFor(level + 1) <= xp) level++
        return LevelInfo(
            level = level,
            totalXp = xp,
            xpIntoLevel = xp - totalFor(level),
            xpForNext = xpToNext(level),
            title = titleFor(level),
        )
    }
}

object XpRules {
    /** 5 XP per 10 minutes of anti-distraction time. */
    const val XP_PER_TEN_MINUTES = 5

    fun completionBonus(planned: Duration): Int = when {
        planned >= Duration.ofMinutes(180) -> 100
        planned >= Duration.ofMinutes(60) -> 50
        planned >= Duration.ofMinutes(30) -> 25
        else -> 0
    }

    /**
     * XP for one session. Derived from stored facts every time, so the same session can never
     * be counted twice. Challenge sessions finished with zero blocked attempts earn double.
     */
    fun sessionXp(o: SessionOutcome): Int {
        val base = (o.verified.toMinutes() / 10).toInt() * XP_PER_TEN_MINUTES
        val bonus = if (o.completed) completionBonus(o.session.planned) else 0
        val total = base + bonus
        val perfectChallenge = o.session.mode == SessionMode.CHALLENGE && o.completed && o.attempts == 0
        return if (perfectChallenge) total * 2 else total
    }
}
