package dev.fistraction.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fistraction.AppContainer
import dev.fistraction.core.apps.InstalledApp
import dev.fistraction.core.attempts.EscalationConfig
import dev.fistraction.core.session.RecurringSchedule
import dev.fistraction.core.session.SessionMode
import dev.fistraction.core.session.StartResult
import dev.fistraction.data.UserPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class NewSessionUiState(
    val loading: Boolean = true,
    val apps: List<InstalledApp> = emptyList(),
    /** Block-list apps the user deselected for this session; everything else is selected. */
    val excluded: Set<String> = emptySet(),
    val escalation: EscalationConfig = EscalationConfig(),
    val prefs: UserPrefs = UserPrefs(),
) {
    val selected: Set<String> get() = apps.mapTo(mutableSetOf()) { it.packageName } - excluded
}

sealed interface StartPlan {
    data object Now : StartPlan
    data class Later(val time: LocalTime) : StartPlan
    data class Repeat(val time: LocalTime, val days: Set<DayOfWeek>) : StartPlan
}

sealed interface StartOutcome {
    data object Started : StartOutcome
    data class Scheduled(val at: Instant) : StartOutcome
    data object Repeating : StartOutcome
    data class Error(val message: String) : StartOutcome
}

class NewSessionViewModel(private val c: AppContainer) : ViewModel() {
    private val excluded = MutableStateFlow<Set<String>>(emptySet())

    val state: StateFlow<NewSessionUiState> = combine(
        c.appSelection.blockedPackages(),
        c.installedApps,
        excluded,
        c.escalationSettings.config,
        c.userPrefs.flow,
    ) { blocked, installed, ex, esc, prefs ->
        NewSessionUiState(
            loading = false,
            apps = installed.filter { it.packageName in blocked }.sortedBy { it.label.lowercase() },
            excluded = ex,
            escalation = esc,
            prefs = prefs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewSessionUiState())

    fun toggle(pkg: String) {
        excluded.value = if (pkg in excluded.value) excluded.value - pkg else excluded.value + pkg
    }

    suspend fun start(minutes: Long, mode: SessionMode, plan: StartPlan): StartOutcome {
        val apps = state.value.selected
        if (apps.isEmpty()) return StartOutcome.Error("Select at least one app.")
        val duration = Duration.ofMinutes(minutes)
        return when (plan) {
            StartPlan.Now -> toOutcome(c.sessionManager.startCountdown(apps, duration, mode)) { StartOutcome.Started }
            is StartPlan.Later -> {
                val at = nextOccurrence(plan.time)
                toOutcome(c.sessionManager.startCountdown(apps, duration, mode, at)) { StartOutcome.Scheduled(at) }
            }
            is StartPlan.Repeat -> {
                if (plan.days.isEmpty()) return StartOutcome.Error("Choose at least one day.")
                if (minutes > 24 * 60) return StartOutcome.Error("A repeating session can last at most 24 hours.")
                c.scheduleManager.create(
                    RecurringSchedule(
                        id = 0,
                        name = "%02d:%02d".format(plan.time.hour, plan.time.minute),
                        packages = apps,
                        startMinuteOfDay = plan.time.hour * 60 + plan.time.minute,
                        durationMinutes = minutes.toInt(),
                        days = plan.days,
                        mode = mode,
                    ),
                )
                StartOutcome.Repeating
            }
        }
    }

    private inline fun toOutcome(r: StartResult, ok: () -> StartOutcome): StartOutcome = when (r) {
        is StartResult.Started -> ok()
        StartResult.NoApps -> StartOutcome.Error("Select at least one app.")
        is StartResult.InvalidDuration -> StartOutcome.Error("Choose between ${r.min.toMinutes()} minute and ${r.max.toHours()} hours.")
        StartResult.InvalidStart -> StartOutcome.Error("That start time isn't valid.")
    }

    /** Today at [time] if still ahead, otherwise tomorrow. */
    private fun nextOccurrence(time: LocalTime): Instant {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone).atTime(time).atZone(zone).toInstant()
        return if (today.isAfter(Instant.now())) today else LocalDate.now(zone).plusDays(1).atTime(time).atZone(zone).toInstant()
    }
}
