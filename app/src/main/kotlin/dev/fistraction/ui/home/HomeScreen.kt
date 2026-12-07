package dev.fistraction.ui.home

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.fistraction.core.progress.ProgressSnapshot
import dev.fistraction.core.session.FocusSession
import dev.fistraction.platform.monitor.EnforcementStatus
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.AccessibilityDisclosureDialog
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.FIcons
import dev.fistraction.ui.components.FProgressBar
import dev.fistraction.ui.components.GhostButton
import dev.fistraction.ui.components.HunterAvatar
import dev.fistraction.ui.components.IconTile
import dev.fistraction.ui.components.MetricTile
import dev.fistraction.ui.components.PrimaryButton
import dev.fistraction.ui.formatClockTime
import dev.fistraction.ui.formatDateTime
import dev.fistraction.ui.formatHm
import dev.fistraction.ui.formatRemainingLong
import dev.fistraction.ui.greeting
import dev.fistraction.ui.theme.Palette

data class HomeActions(
    val onStartSession: () -> Unit,
    val onViewSession: () -> Unit,
    val onBlockedApps: () -> Unit,
    val onQuests: () -> Unit,
    val onCalendar: () -> Unit,
    val onStats: () -> Unit,
    val onProfile: () -> Unit,
    val onSettings: () -> Unit,
)

@Composable
fun HomeScreen(state: AppUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    var showDisclosure by remember { mutableStateOf(false) }
    val snap = state.progress
    if (state.loading || snap == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Violet) }
        return
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            HunterAvatar(state.prefs.displayName, 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${greeting()},", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
                Text(state.prefs.displayName, style = MaterialTheme.typography.titleLarge, color = Palette.Text)
            }
            IconButton(onClick = actions.onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Palette.TextMuted)
            }
        }

        if (state.enforcement != EnforcementStatus.ON) {
            BlockerCard(state.enforcement, sessionActive = state.active != null, onTurnOn = { showDisclosure = true })
        }

        LevelCard(snap, onClick = actions.onProfile)

        FocusCard(state, onStart = actions.onStartSession, onView = actions.onViewSession)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile(
                "Today", formatHm(snap.today.verified), "anti-distraction",
                Modifier.weight(1f), icon = Icons.Outlined.Shield, onClick = actions.onCalendar,
            )
            MetricTile(
                "Streak", "${snap.streak.current} ${if (snap.streak.current == 1) "day" else "days"}", "best ${snap.streak.longest}",
                Modifier.weight(1f), icon = Icons.Outlined.LocalFireDepartment, onClick = actions.onCalendar,
            )
            MetricTile(
                "This week", formatHm(snap.weekVerified), "anti-distraction",
                Modifier.weight(1f), icon = Icons.Outlined.CalendarMonth, onClick = actions.onStats,
            )
        }

        FCard(onClick = actions.onCalendar) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Daily goal", modifier = Modifier.weight(1f))
                Text(
                    "${formatHm(snap.today.verified)} / ${formatHm(java.time.Duration.ofMinutes(snap.goalMinutes.toLong()))}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (snap.goalFraction >= 1f) Palette.Success else Palette.VioletSoft,
                )
            }
            Spacer(Modifier.height(10.dp))
            FProgressBar(snap.goalFraction)
            Spacer(Modifier.height(8.dp))
            Text(
                if (snap.goalFraction >= 1f) "Goal met. Today counts toward your streak."
                else "Reach your goal to keep the streak going. Only time with the blocker running counts.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextMuted,
            )
        }

        if (state.active == null) {
            PrimaryButton("Start a Focus Session", onClick = actions.onStartSession, icon = Icons.Outlined.PlayArrow)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction("Blocked apps", Icons.Outlined.Apps, actions.onBlockedApps, Modifier.weight(1f))
            QuickAction("Quests", FIcons.Swords, actions.onQuests, Modifier.weight(1f))
            QuickAction("Calendar", Icons.Outlined.CalendarMonth, actions.onCalendar, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showDisclosure) AccessibilityDisclosureDialog(onDismiss = { showDisclosure = false })
}

@Composable
private fun LevelCard(snap: ProgressSnapshot, onClick: () -> Unit) {
    val l = snap.level
    FCard(highlight = true, onClick = onClick, contentPadding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(l.title, color = Palette.VioletSoft)
                Text("Lv. ${l.level}", style = MaterialTheme.typography.headlineMedium, color = Palette.Text)
            }
            Text(
                if (l.isMax) "Max level" else "${l.xpIntoLevel} / ${l.xpForNext} XP",
                style = MaterialTheme.typography.labelLarge,
                color = Palette.TextMuted,
            )
        }
        Spacer(Modifier.height(12.dp))
        FProgressBar(l.fraction, height = 10.dp, brush = Palette.VioletBlue)
    }
}

@Composable
private fun FocusCard(state: AppUiState, onStart: () -> Unit, onView: () -> Unit) {
    val active = state.active
    val next = state.upcoming.firstOrNull()
    FCard(onClick = if (active != null) onView else onStart, contentPadding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(if (active != null) Icons.Outlined.Timer else Icons.Outlined.Schedule, size = 46.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow("Current focus")
                Text(
                    when {
                        active != null -> "${active.packages.size} app${if (active.packages.size == 1) "" else "s"} blocked"
                        else -> "No active session"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (active != null) Palette.VioletSoft else Palette.Text,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Palette.TextFaint)
        }
        Spacer(Modifier.height(14.dp))
        if (active != null) {
            Text(formatRemainingLong(active.remaining(state.now)), style = MaterialTheme.typography.displaySmall, color = Palette.Text)
            Spacer(Modifier.height(4.dp))
            Text("Until ${formatClockTime(active.endsAt)} · View details", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
            Spacer(Modifier.height(10.dp))
            AppIconRow(active)
        } else if (next != null) {
            Text("Next: ${formatDateTime(next.startedAt)}", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
        } else {
            Text("Pick your distracting apps and lock them for a while.", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
        }
    }
}

@Composable
private fun AppIconRow(session: FocusSession) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        session.packages.take(7).forEach { AppIcon(it, size = 28.dp) }
        if (session.packages.size > 7) Text("+${session.packages.size - 7}", color = Palette.TextMuted, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun QuickAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier) {
    FCard(modifier, onClick = onClick, contentPadding = 12.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Palette.VioletSoft, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.Text, maxLines = 1)
        }
    }
}

@Composable
private fun BlockerCard(status: EnforcementStatus, sessionActive: Boolean, onTurnOn: () -> Unit) {
    FCard {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(Icons.Outlined.WarningAmber, tint = Palette.Danger)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        sessionActive -> "Blocking stopped"
                        status == EnforcementStatus.NOT_RUNNING -> "Blocker not running"
                        else -> "Blocker is off"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Danger,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (status == EnforcementStatus.NOT_RUNNING) {
                        "Android lists the blocker as on, but your phone stopped it. Switch it off and on again in " +
                            "Accessibility settings. On Xiaomi, also allow Autostart (Settings → Keep f-istraction running)."
                    } else {
                        "Apps can't be blocked until the f-istraction accessibility service is on."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextMuted,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (status == EnforcementStatus.OFF) PrimaryButton("Turn on blocker", onClick = onTurnOn)
        else GhostButton("Open Accessibility settings", onClick = onTurnOn)
    }
}
