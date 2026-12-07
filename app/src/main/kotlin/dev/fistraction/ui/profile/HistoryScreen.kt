package dev.fistraction.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.fistraction.core.progress.SessionOutcome
import dev.fistraction.core.progress.XpRules
import dev.fistraction.core.session.SessionMode
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.components.EmptyState
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.Pill
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.formatDateTime
import dev.fistraction.ui.formatHm
import dev.fistraction.ui.theme.Palette

@Composable
fun HistoryScreen(state: AppUiState, modifier: Modifier = Modifier) {
    val outcomes = state.progress?.calculator?.outcomes.orEmpty()
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Focus history", "Every session, newest first.") }
        if (outcomes.isEmpty()) {
            item { EmptyState(Icons.Outlined.History, "No sessions yet", "Your sessions will appear here.") }
        }
        items(outcomes, key = { it.session.id }) { HistoryRow(it, state) }
    }
}

@Composable
private fun HistoryRow(o: SessionOutcome, state: AppUiState) {
    val s = o.session
    FCard(contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formatDateTime(s.startedAt), style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.weight(1f))
            when {
                !o.ended -> Pill("Running")
                o.completed -> Pill("Completed", color = Palette.Success)
                else -> Pill("Interrupted", color = Palette.Warning)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            buildString {
                append("${formatHm(s.planned)} planned · ${formatHm(o.verified)} verified · ${o.attempts} attempt${if (o.attempts == 1) "" else "s"}")
                if (s.mode != SessionMode.NORMAL) append(" · ${s.mode.name.lowercase().replaceFirstChar { it.uppercase() }}")
                if (s.scheduleId != null) append(" · scheduled")
            },
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextMuted,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            s.packages.take(6).forEach {
                AppIcon(it, size = 22.dp)
                Spacer(Modifier.width(6.dp))
            }
            if (s.packages.size > 6) Text("+${s.packages.size - 6}", color = Palette.TextFaint, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.weight(1f))
            Text("+${XpRules.sessionXp(o)} XP", color = Palette.VioletSoft, style = MaterialTheme.typography.labelLarge)
        }
        if (o.interrupted) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Under 80% of this session was covered by a running blocker, so it doesn't count as completed.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextFaint,
            )
        }
    }
}
