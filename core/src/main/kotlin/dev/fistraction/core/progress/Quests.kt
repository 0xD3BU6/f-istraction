package dev.fistraction.core.progress

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

enum class QuestPeriod { DAILY, WEEKLY, SPECIAL }

/** What a quest measures. All metrics use the shared definitions in [ProgressCalculator]. */
enum class QuestMetric {
    /** Minutes of anti-distraction time in the period. */
    VERIFIED_MINUTES,

    /** Completed sessions ending in the period. */
    COMPLETED_SESSIONS,

    /** Planned length in minutes of the longest completed session. */
    LONGEST_COMPLETED_MINUTES,

    /** Minutes of anti-distraction time before noon (daily). */
    MORNING_VERIFIED_MINUTES,

    /** Completed sessions of 60+ minutes with no attempts to open a blocked app. */
    CLEAN_HOUR_SESSIONS,

    /** Completed sessions of 90+ minutes. */
    LONG_SESSIONS,

    /** Days in the period on which the daily goal was met. */
    GOAL_DAYS,

    /** Most anti-distraction minutes in a single day. */
    BEST_DAY_MINUTES,

    /** Longest streak ever, in days. */
    LONGEST_STREAK,

    /** 1 if this week beats every earlier week (with at least one earlier week recorded). */
    WEEKLY_RECORD,
}

data class QuestDefinition(
    val id: String,
    val period: QuestPeriod,
    val title: String,
    val objective: String,
    val xp: Int,
    val metric: QuestMetric,
    val target: Int,
    /** Icon key resolved by the UI. */
    val icon: String,
    val unit: String = "",
)

enum class QuestState { IN_PROGRESS, COMPLETED, CLAIMED }

data class QuestProgress(
    val definition: QuestDefinition,
    val periodKey: String,
    val current: Int,
    val state: QuestState,
) {
    val fraction: Float get() = (current.toFloat() / definition.target).coerceIn(0f, 1f)
}

data class QuestClaim(val questId: String, val periodKey: String, val xp: Int, val claimedAt: Instant)

/** Editable quest content. Changing a title, target or reward here changes the app. */
object QuestCatalog {
    val all: List<QuestDefinition> = listOf(
        QuestDefinition("stay_off_social", QuestPeriod.DAILY, "Stay Off Social Media",
            "Complete a 3-hour session today", 200, QuestMetric.LONGEST_COMPLETED_MINUTES, 180, "shield", "min"),
        QuestDefinition("morning_focus", QuestPeriod.DAILY, "Morning Focus",
            "2 hours of anti-distraction time before noon", 150, QuestMetric.MORNING_VERIFIED_MINUTES, 120, "sun", "min"),
        QuestDefinition("deep_work", QuestPeriod.DAILY, "Deep Work Session",
            "2 hours of anti-distraction time today", 300, QuestMetric.VERIFIED_MINUTES, 120, "brain", "min"),
        QuestDefinition("first_step", QuestPeriod.DAILY, "First Step",
            "Complete one focus session", 50, QuestMetric.COMPLETED_SESSIONS, 1, "flag"),
        QuestDefinition("keep_distance", QuestPeriod.DAILY, "Keep Your Distance",
            "Complete a 1-hour session without trying to open a blocked app", 100, QuestMetric.CLEAN_HOUR_SESSIONS, 1, "hand"),

        QuestDefinition("week_streak", QuestPeriod.WEEKLY, "7 Day Streak",
            "Meet your daily goal on all 7 days this week", 500, QuestMetric.GOAL_DAYS, 7, "flame", "days"),
        QuestDefinition("digital_minimalist", QuestPeriod.WEEKLY, "Digital Minimalist",
            "20 hours of anti-distraction time this week", 700, QuestMetric.VERIFIED_MINUTES, 1200, "leaf", "min"),
        QuestDefinition("consistent_hunter", QuestPeriod.WEEKLY, "Consistent Hunter",
            "Complete 10 focus sessions this week", 400, QuestMetric.COMPLETED_SESSIONS, 10, "target"),
        QuestDefinition("focus_marathon", QuestPeriod.WEEKLY, "Focus Marathon",
            "Complete 5 sessions of 90 minutes or more", 450, QuestMetric.LONG_SESSIONS, 5, "run"),

        QuestDefinition("digital_detox", QuestPeriod.SPECIAL, "Digital Detox",
            "12 hours of anti-distraction time in one day", 1000, QuestMetric.BEST_DAY_MINUTES, 720, "moon", "min"),
        QuestDefinition("long_run", QuestPeriod.SPECIAL, "The Long Run",
            "5 hours of anti-distraction time in one day", 500, QuestMetric.BEST_DAY_MINUTES, 300, "road", "min"),
        QuestDefinition("unstoppable", QuestPeriod.SPECIAL, "Unstoppable",
            "Reach a 30-day streak", 2500, QuestMetric.LONGEST_STREAK, 30, "bolt", "days"),
        QuestDefinition("reclaim_time", QuestPeriod.SPECIAL, "Reclaim Your Time",
            "Beat your best week of anti-distraction time", 600, QuestMetric.WEEKLY_RECORD, 1, "trophy"),
    )
}

object QuestEvaluator {
    fun periodKey(period: QuestPeriod, calc: ProgressCalculator): String = when (period) {
        QuestPeriod.DAILY -> "D${calc.today}"
        QuestPeriod.WEEKLY -> "W${calc.weekStart(calc.today)}"
        QuestPeriod.SPECIAL -> "S"
    }

    fun evaluate(
        calc: ProgressCalculator,
        claims: Collection<QuestClaim>,
        goalMinutes: Int,
        catalog: List<QuestDefinition> = QuestCatalog.all,
    ): List<QuestProgress> {
        val claimed = claims.mapTo(mutableSetOf()) { it.questId to it.periodKey }
        return catalog.map { q ->
            val key = periodKey(q.period, calc)
            val current = measure(q, calc, goalMinutes).coerceAtMost(q.target)
            val state = when {
                (q.id to key) in claimed -> QuestState.CLAIMED
                current >= q.target -> QuestState.COMPLETED
                else -> QuestState.IN_PROGRESS
            }
            QuestProgress(q, key, current, state)
        }
    }

    private fun measure(q: QuestDefinition, calc: ProgressCalculator, goalMinutes: Int): Int {
        val (from, to) = when (q.period) {
            QuestPeriod.DAILY -> calc.today to calc.today
            QuestPeriod.WEEKLY -> calc.weekStart(calc.today) to calc.today
            QuestPeriod.SPECIAL -> calc.firstDay to calc.today
        }
        val range = calc.range(from, to)
        val completed = calc.outcomesEndingIn(range).filter { it.completed }
        return when (q.metric) {
            QuestMetric.VERIFIED_MINUTES -> calc.verifiedIn(range).toMinutes().toInt()
            QuestMetric.COMPLETED_SESSIONS -> completed.size
            QuestMetric.LONGEST_COMPLETED_MINUTES -> (completed.maxOfOrNull { it.session.planned } ?: Duration.ZERO).toMinutes().toInt()
            QuestMetric.MORNING_VERIFIED_MINUTES -> calc.dayStats(calc.today).morningVerified.toMinutes().toInt()
            QuestMetric.CLEAN_HOUR_SESSIONS -> completed.count { it.attempts == 0 && it.session.planned >= Duration.ofMinutes(60) }
            QuestMetric.LONG_SESSIONS -> completed.count { it.session.planned >= Duration.ofMinutes(90) }
            QuestMetric.GOAL_DAYS -> calc.days(from, to).count { goalMinutes > 0 && it.verifiedMinutes >= goalMinutes }
            QuestMetric.BEST_DAY_MINUTES -> (calc.bestDay(from, to)?.verified ?: Duration.ZERO).toMinutes().toInt()
            QuestMetric.LONGEST_STREAK -> calc.streak(goalMinutes).longest
            QuestMetric.WEEKLY_RECORD -> if (isWeeklyRecord(calc)) 1 else 0
        }
    }

    private fun isWeeklyRecord(calc: ProgressCalculator): Boolean {
        val thisWeek = calc.weekStart(calc.today)
        val current = calc.verifiedIn(calc.range(thisWeek, calc.today))
        if (current < Duration.ofHours(1)) return false
        var w: LocalDate = calc.weekStart(calc.firstDay)
        var best = Duration.ZERO
        var anyEarlier = false
        while (w.isBefore(thisWeek)) {
            val v = calc.verifiedIn(calc.range(w, w.plusDays(6)))
            if (v > Duration.ZERO) anyEarlier = true
            best = maxOf(best, v)
            w = w.plusWeeks(1)
        }
        return anyEarlier && current > best
    }
}
