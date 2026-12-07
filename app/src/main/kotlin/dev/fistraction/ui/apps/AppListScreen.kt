package dev.fistraction.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.fistraction.core.apps.AppEntry
import dev.fistraction.core.apps.AppStatus
import dev.fistraction.ui.components.AppRow
import dev.fistraction.ui.components.ControlShape
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.components.SegmentedTabs
import dev.fistraction.ui.components.describe
import dev.fistraction.ui.formatLeftShort
import dev.fistraction.ui.theme.Palette
import java.time.Duration

@Composable
fun AppListScreen(
    viewModel: AppListViewModel,
    mode: AppListMode,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(8.dp))
        when (mode) {
            AppListMode.BLOCK_LIST -> ScreenHeader("Blocked apps", "The apps that pull you away. They stay locked during sessions.")
            AppListMode.EXEMPTIONS -> ScreenHeader("Exempt apps", "These can never be blocked, even if they're on a block list.")
        }
        Spacer(Modifier.height(16.dp))

        SegmentedTabs(
            options = when (mode) {
                AppListMode.BLOCK_LIST -> listOf("All apps", "Blocked (${state.selectedCount})", "Allowed (${state.othersCount})")
                AppListMode.EXEMPTIONS -> listOf("All apps", "Exempt (${state.selectedCount})", "Others")
            },
            selected = state.filter.ordinal,
            onSelect = { viewModel.onFilterChange(AppFilter.entries[it]) },
        )
        Spacer(Modifier.height(12.dp))
        SearchField(state.query, viewModel::onQueryChange)
        Spacer(Modifier.height(8.dp))

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Palette.Violet)
            }
            state.entries.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (state.query.isNotBlank()) "No apps match \"${state.query}\"." else "Nothing here yet.",
                    color = Palette.TextMuted,
                )
            }
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(state.entries, key = { it.app.packageName }) { entry ->
                    AppListRow(entry, mode, viewModel, state)
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(ControlShape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Outline, ControlShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = Palette.TextFaint)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Palette.Text),
            cursorBrush = SolidColor(Palette.Violet),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("Search apps", color = Palette.TextFaint, style = MaterialTheme.typography.bodyLarge)
                inner()
            },
        )
    }
}

@Composable
private fun AppListRow(entry: AppEntry, mode: AppListMode, viewModel: AppListViewModel, state: AppListUiState) {
    val toggleable = viewModel.isToggleable(entry)
    val selected = viewModel.isSelected(entry)
    val lockedBy = state.activeSessions
        .filter { entry.app.packageName in it.packages }
        .maxByOrNull { it.endsAt }

    var supportingColor = Palette.TextMuted
    val supporting = when (val status = entry.status) {
        is AppStatus.Protected -> if (mode == AppListMode.EXEMPTIONS && selected) "Exempt" else status.reason.describe()
        AppStatus.Blocked -> when {
            mode == AppListMode.EXEMPTIONS -> "On block list · exempting removes it"
            lockedBy != null -> {
                supportingColor = Palette.VioletSoft
                "Locked · ${formatLeftShort(Duration.between(state.now, lockedBy.endsAt))}"
            }
            else -> "Blocked during sessions"
        }
        AppStatus.Allowed -> null
    }

    AppRow(
        packageName = entry.app.packageName,
        label = entry.app.label,
        supporting = supporting,
        supportingColor = supportingColor,
        onClick = if (toggleable) ({ viewModel.toggle(entry) }) else null,
        trailing = {
            if (toggleable) {
                // The row handles clicks; the switch only reflects state.
                Switch(
                    checked = selected,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Palette.Violet,
                        checkedBorderColor = Palette.Violet,
                        uncheckedThumbColor = Palette.TextFaint,
                        uncheckedTrackColor = Palette.Surface,
                        uncheckedBorderColor = Palette.OutlineStrong,
                    ),
                )
            } else {
                Icon(Icons.Outlined.Lock, contentDescription = "Always allowed", tint = Palette.TextFaint)
            }
        },
    )
}
