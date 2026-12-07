package dev.fistraction.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.FProgressBar
import dev.fistraction.ui.components.HunterAvatar
import dev.fistraction.ui.components.MetricTile
import dev.fistraction.ui.components.NavRow
import dev.fistraction.ui.formatDate
import dev.fistraction.ui.formatHm
import dev.fistraction.ui.theme.Palette

data class ProfileActions(
    val onAchievements: () -> Unit,
    val onHistory: () -> Unit,
    val onSettings: () -> Unit,
    val onRename: (String) -> Unit,
)

@Composable
fun ProfileScreen(state: AppUiState, actions: ProfileActions, modifier: Modifier = Modifier) {
    val snap = state.progress
    if (snap == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Violet) }
        return
    }
    var renaming by remember { mutableStateOf(false) }
    val calc = snap.calculator
    val l = snap.level
    val longest = calc.outcomes.filter { it.completed }.maxByOrNull { it.session.planned }
    val bestDay = calc.bestDay(calc.firstDay, calc.today)
    val unlocked = snap.achievements.count { it.unlocked }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FCard(highlight = true, contentPadding = 20.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                HunterAvatar(state.prefs.displayName, 92.dp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.prefs.displayName, style = MaterialTheme.typography.headlineSmall, color = Palette.Text)
                    IconButton(onClick = { renaming = true }) {
                        Icon(Icons.Outlined.Edit, "Edit name", tint = Palette.TextMuted, modifier = Modifier.size(18.dp))
                    }
                }
                Text("Lv. ${l.level} · ${l.title}", style = MaterialTheme.typography.labelLarge, color = Palette.VioletSoft)
                Spacer(Modifier.height(14.dp))
                FProgressBar(l.fraction, height = 10.dp, brush = Palette.VioletBlue)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (l.isMax) "Max level · ${l.totalXp} XP" else "${l.xpIntoLevel} / ${l.xpForNext} XP to Lv. ${l.level + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextMuted,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Lifetime", formatHm(snap.lifetimeVerified), "anti-distraction", Modifier.weight(1f))
            MetricTile("Sessions", "${snap.completedSessions}", "completed", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Streak", "${snap.streak.current} d", "longest ${snap.streak.longest} d", Modifier.weight(1f))
            MetricTile("Quests", "${snap.claims.size}", "completed", Modifier.weight(1f))
        }

        FCard {
            Eyebrow("Personal records")
            Spacer(Modifier.height(10.dp))
            Record("Best day", bestDay?.let { "${formatHm(it.verified)} · ${formatDate(it.date)}" } ?: "Not yet")
            Record("Longest completed session", longest?.let { formatHm(it.session.planned) } ?: "Not yet")
            Record("Longest streak", "${snap.streak.longest} days")
            Record("Total XP", "${snap.xp.total} XP")
        }

        FCard(contentPadding = 10.dp) {
            NavRow(Icons.Outlined.EmojiEvents, "Achievements", "$unlocked of ${snap.achievements.size} unlocked", onClick = actions.onAchievements)
            NavRow(Icons.Outlined.History, "Focus history", "${calc.outcomes.size} sessions", onClick = actions.onHistory)
            NavRow(Icons.Outlined.Settings, "Settings", "Goal, blocking, permissions", onClick = actions.onSettings)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (renaming) {
        var name by remember { mutableStateOf(state.prefs.displayName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Palette.SurfaceHigh,
            title = { Text("Hunter name") },
            text = {
                OutlinedTextField(name, { name = it.take(24) }, singleLine = true, label = { Text("Name") })
            },
            confirmButton = {
                TextButton(onClick = { actions.onRename(name); renaming = false }, enabled = name.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Record(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
    }
}
