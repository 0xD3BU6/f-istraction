package dev.fistraction.core.progress

import java.time.Instant

/** Facts achievements are judged on. */
data class AchievementFacts(
    val completedSessions: Int,
    val longestStreak: Int,
    val level: Int,
    val bestDayMinutes: Long,
)

data class AchievementDefinition(
    val id: String,
    val name: String,
    val description: String,
    val xp: Int,
    val icon: String,
    /** Level-based achievements give no XP, so XP and level can't feed each other. */
    val levelBased: Boolean = false,
    val condition: (AchievementFacts) -> Boolean,
)

data class AchievementStatus(val definition: AchievementDefinition, val unlockedAt: Instant?) {
    val unlocked: Boolean get() = unlockedAt != null
}

object AchievementCatalog {
    val all: List<AchievementDefinition> = listOf(
        AchievementDefinition("first_step", "First Step", "Complete your first focus session", 50, "flag") { it.completedSessions >= 1 },
        AchievementDefinition("eyes_forward", "Eyes Forward", "Complete 5 focus sessions", 100, "eye") { it.completedSessions >= 5 },
        AchievementDefinition("digital_minimalist", "Digital Minimalist", "12 hours of anti-distraction time in one day", 300, "leaf") { it.bestDayMinutes >= 720 },
        AchievementDefinition("relentless", "Relentless", "Reach a 7-day streak", 500, "flame") { it.longestStreak >= 7 },
        AchievementDefinition("shadow_hunter", "Shadow Hunter", "Reach level 20", 0, "moon", levelBased = true) { it.level >= 20 },
        AchievementDefinition("unstoppable", "Unstoppable", "Reach a 30-day streak", 1000, "bolt") { it.longestStreak >= 30 },
        AchievementDefinition("sovereign", "Sovereign", "Reach level 100", 0, "crown", levelBased = true) { it.level >= 100 },
    )
}
