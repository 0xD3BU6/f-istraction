package dev.fistraction.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fistraction.AppContainer
import dev.fistraction.core.apps.InstalledApp
import dev.fistraction.core.progress.ProgressSnapshot
import dev.fistraction.core.progress.QuestProgress
import dev.fistraction.core.session.FocusSession
import dev.fistraction.core.session.RecurringSchedule
import dev.fistraction.data.UserPrefs
import dev.fistraction.platform.monitor.EnforcementStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

data class AppUiState(
    val loading: Boolean = true,
    val now: Instant = Instant.now(),
    val progress: ProgressSnapshot? = null,
    val prefs: UserPrefs = UserPrefs(),
    val enforcement: EnforcementStatus = EnforcementStatus.OFF,
    val active: FocusSession? = null,
    val upcoming: List<FocusSession> = emptyList(),
    val schedules: List<RecurringSchedule> = emptyList(),
    /** Installed apps by package, for labels and icons. */
    val apps: Map<String, InstalledApp> = emptyMap(),
    val blockList: Set<String> = emptySet(),
) {
    fun label(pkg: String): String = apps[pkg]?.label ?: pkg
}

/** Shared state for the main screens. Every value comes from storage or the system, never from samples. */
class AppViewModel(
    private val container: AppContainer,
    enforcement: Flow<EnforcementStatus>,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(Instant.now())
            delay(1_000)
        }
    }

    private val sessions = combine(container.sessionManager.observeCandidates(), ticker) { list, now ->
        Triple(now, list.filter { it.isActive(now) }.maxByOrNull { it.endsAt }, list.filter { it.isUpcoming(now) }.sortedBy { it.startedAt })
    }

    private val static = combine(
        container.installedApps.map { list -> list.associateBy { it.packageName } },
        container.appSelection.blockedPackages(),
        container.scheduleManager.observe(),
        container.userPrefs.flow,
        enforcement,
    ) { apps, blocked, schedules, prefs, status -> Static(apps, blocked, schedules, prefs, status) }

    val state: StateFlow<AppUiState> = combine(container.progress.snapshot, sessions, static) { snap, (now, active, upcoming), st ->
        AppUiState(
            loading = false,
            now = now,
            progress = snap,
            prefs = st.prefs,
            enforcement = st.status,
            active = active,
            upcoming = upcoming,
            schedules = st.schedules,
            apps = st.apps,
            blockList = st.blocked.filterTo(mutableSetOf()) { it in st.apps },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    private data class Static(
        val apps: Map<String, InstalledApp>,
        val blocked: Set<String>,
        val schedules: List<RecurringSchedule>,
        val prefs: UserPrefs,
        val status: EnforcementStatus,
    )

    fun updatePrefs(transform: (UserPrefs) -> UserPrefs) = container.userPrefs.update(transform)

    /** Records that the user has seen [level], so the level-up screen shows once per level. */
    fun acknowledgeLevel(level: Int) = container.userPrefs.update { it.copy(lastSeenLevel = maxOf(it.lastSeenLevel, level)) }

    suspend fun claim(quest: QuestProgress): Int = container.progress.claim(quest)

    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { container.scheduleManager.setEnabled(id, enabled) }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch { container.scheduleManager.delete(id) }
    }

    fun materializeSchedules() {
        viewModelScope.launch { runCatching { container.scheduleManager.materialize() } }
    }
}
