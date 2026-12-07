package dev.fistraction.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.fistraction.platform.monitor.EnforcementStatus
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.components.EmptyState
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.Pill
import dev.fistraction.ui.components.ProgressRing
import dev.fistraction.ui.components.StatusText
import dev.fistraction.ui.formatClockTime
import dev.fistraction.ui.formatDateTime
import dev.fistraction.ui.formatHm
import dev.fistraction.ui.formatRemaining
import dev.fistraction.ui.theme.Palette

private val LINES = listOf(
    "Discipline today, freedom tomorrow.",
    "The urge passes. Let it.",
    "You chose this. Keep the promise.",
)

/** Calm view of the running session. No controls that invite fiddling with it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveSessionScreen(state: AppUiState, modifier: Modifier = Modifier) {
    val s = state.active
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (s == null) {
            EmptyState(Icons.Outlined.Timer, "No active session", "Start a session from Home.")
            state.upcoming.forEach {
                FCard(contentPadding = 14.dp) {
                    Eyebrow("Upcoming")
                    Text("${formatDateTime(it.startedAt)} – ${formatClockTime(it.endsAt)}", color = Palette.Text)
                    Text("${it.packages.size} apps", color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            return@Column
        }
        val outcome = state.progress?.calculator?.outcomes?.firstOrNull { it.session.id == s.id }
        val elapsed = 1f - s.remaining(state.now).toMillis().toFloat() / s.planned.toMillis().coerceAtLeast(1)

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.enforcement == EnforcementStatus.ON) StatusText("Session active · blocker running", ok = true)
            else StatusText("Session active · blocker NOT running", ok = false)
        }
        ProgressRing(elapsed, size = 240.dp, stroke = 12.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Eyebrow("Remaining")
                Text(formatRemaining(s.remaining(state.now)), style = MaterialTheme.typography.displayMedium, color = Palette.Text)
                Text("until ${formatClockTime(s.endsAt)}", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
            }
        }
        Text(LINES[(s.id % LINES.size).toInt()], style = MaterialTheme.typography.titleMedium, color = Palette.VioletSoft, textAlign = TextAlign.Center)

        FCard {
            Row {
                Info("Started", formatClockTime(s.startedAt), Modifier.weight(1f))
                Info("Ends", formatClockTime(s.endsAt), Modifier.weight(1f))
                Info("Attempts", "${outcome?.attempts ?: 0}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Info("Verified so far", formatHm(outcome?.verified ?: java.time.Duration.ZERO), Modifier.weight(1f))
                Pill(s.mode.name.lowercase().replaceFirstChar { it.uppercase() } + " mode")
            }
        }

        FCard {
            Eyebrow("Blocked apps")
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                s.packages.sortedBy { state.label(it).lowercase() }.forEach { pkg ->
                    Column(Modifier.padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        AppIcon(pkg, size = 40.dp)
                        Text(state.label(pkg), style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted, maxLines = 1)
                    }
                }
            }
        }
        Text(
            "Sessions can't be ended early from f-istraction.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextFaint,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Info(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Eyebrow(label)
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
    }
}
