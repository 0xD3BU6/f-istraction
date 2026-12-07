package dev.fistraction.ui.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fistraction.core.apps.AppEntry
import dev.fistraction.core.apps.AppSelection
import dev.fistraction.core.apps.AppStatus
import dev.fistraction.core.apps.InstalledApp
import dev.fistraction.core.apps.ProtectionReason
import dev.fistraction.core.apps.SelectionResult
import dev.fistraction.core.session.FocusSession
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

/** Which list a screen edits: the block list, or the user's exemptions. */
enum class AppListMode { BLOCK_LIST, EXEMPTIONS }

enum class AppFilter { ALL, SELECTED, OTHERS }

data class AppListUiState(
    val loading: Boolean = true,
    val query: String = "",
    val filter: AppFilter = AppFilter.ALL,
    val entries: List<AppEntry> = emptyList(),
    val selectedCount: Int = 0,
    val othersCount: Int = 0,
    /** Active sessions at [now], used to show "locked · 2h 10m left". */
    val activeSessions: List<FocusSession> = emptyList(),
    val now: Instant = Instant.now(),
)

class AppListViewModel(
    private val mode: AppListMode,
    private val selection: AppSelection,
    installedApps: Flow<List<InstalledApp>>,
    sessions: Flow<List<FocusSession>>,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(AppFilter.ALL)
    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    private val ticker = flow {
        while (true) {
            emit(Instant.now())
            delay(30_000)
        }
    }

    val state: StateFlow<AppListUiState> =
        combine(selection.catalog(installedApps), query, filter, sessions, ticker) { all, q, f, s, now ->
            val selected = all.filter { isSelected(it) }
            val base = when (f) {
                AppFilter.ALL -> all
                AppFilter.SELECTED -> selected
                AppFilter.OTHERS -> all - selected.toSet()
            }
            val visible = if (q.isBlank()) base else base.filter {
                it.app.label.contains(q, ignoreCase = true) || it.app.packageName.contains(q, ignoreCase = true)
            }
            AppListUiState(
                loading = false,
                query = q,
                filter = f,
                entries = visible,
                selectedCount = selected.size,
                othersCount = all.size - selected.size,
                activeSessions = s.filter { it.isActive(now) },
                now = now,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppListUiState())

    fun isSelected(entry: AppEntry): Boolean = when (mode) {
        AppListMode.BLOCK_LIST -> entry.status == AppStatus.Blocked
        AppListMode.EXEMPTIONS -> entry.status == AppStatus.Protected(ProtectionReason.USER_EXEMPT)
    }

    /** Whether the toggle for this entry is interactive in the current mode. */
    fun isToggleable(entry: AppEntry): Boolean {
        val status = entry.status
        return when (mode) {
            AppListMode.BLOCK_LIST -> status !is AppStatus.Protected
            AppListMode.EXEMPTIONS -> status !is AppStatus.Protected || status.reason == ProtectionReason.USER_EXEMPT
        }
    }

    fun onQueryChange(value: String) { query.value = value }

    fun onFilterChange(value: AppFilter) { filter.value = value }

    fun toggle(entry: AppEntry) {
        if (!isToggleable(entry)) return
        val pkg = entry.app.packageName
        viewModelScope.launch {
            val result = when (mode) {
                AppListMode.BLOCK_LIST ->
                    if (isSelected(entry)) { selection.unblock(pkg); SelectionResult.Applied } else selection.block(pkg)
                AppListMode.EXEMPTIONS ->
                    if (isSelected(entry)) { selection.removeExemption(pkg); SelectionResult.Applied } else selection.exempt(pkg)
            }
            if (result is SelectionResult.Rejected) {
                messageChannel.send("${entry.app.label} can't be changed: it is always allowed.")
            }
        }
    }
}
