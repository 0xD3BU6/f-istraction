package dev.fistraction.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.fistraction.BuildConfig
import dev.fistraction.appContainer
import dev.fistraction.core.attempts.EscalationConfig
import dev.fistraction.core.session.RecurringSchedule
import dev.fistraction.core.session.SessionMode
import dev.fistraction.platform.monitor.EnforcementStatus
import dev.fistraction.platform.monitor.SelfHeal
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.AppViewModel
import dev.fistraction.ui.components.AccessibilityDisclosureDialog
import dev.fistraction.ui.components.NavRow
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.components.StatusText
import dev.fistraction.ui.formatMinutesShort
import dev.fistraction.ui.theme.Palette
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun SettingsScreen(
    state: AppUiState,
    app: AppViewModel,
    viewModel: SettingsViewModel,
    onExemptApps: () -> Unit,
    onBlockList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val config by viewModel.escalation.collectAsStateWithLifecycle()
    var showDisclosure by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RecurringSchedule?>(null) }
    val prefs = state.prefs
    val selfHeal = SelfHeal.canWriteSecureSettings(context)
    val usageAccess = remember(state.now.epochSecond / 5) { context.appContainer.usage.hasAccess() }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Settings", "Configure your focus system.")

        Group("Focus preferences") {
            NavRow(Icons.Outlined.Flag, "Daily goal", "Anti-distraction time that counts a day toward your streak", trailing = null)
            Stepper("Goal", prefs.dailyGoalMinutes, 15..16 * 60, ::formatMinutesShort, { v -> app.updatePrefs { it.copy(dailyGoalMinutes = v) } }, step = 15)
            NavRow(Icons.Outlined.Timer, "Default duration", "Pre-selected when you start a session", trailing = null)
            Stepper("Duration", prefs.defaultDurationMinutes, 15..12 * 60, ::formatMinutesShort, { v -> app.updatePrefs { it.copy(defaultDurationMinutes = v) } }, step = 15)
            NavRow(
                Icons.Outlined.Tune, "Default session mode", modeLabel(prefs.defaultMode),
                onClick = { app.updatePrefs { it.copy(defaultMode = SessionMode.entries[(it.defaultMode.ordinal + 1) % SessionMode.entries.size]) } },
                trailing = { Text("Change", color = Palette.VioletSoft, style = MaterialTheme.typography.labelLarge) },
            )
        }

        Group("Blocking") {
            NavRow(Icons.Outlined.Apps, "Blocked apps", "${state.blockList.size} on your block list", onClick = onBlockList)
            NavRow(Icons.Outlined.VerifiedUser, "Exempt apps", "Apps that can never be blocked", onClick = onExemptApps)
            NavRow(Icons.Outlined.Shield, "Always allowed", "Home screen, phone & emergency, settings, keyboard, default SMS app", trailing = null)
            NavRow(
                Icons.AutoMirrored.Outlined.TrendingUp, "Escalate on repeated attempts", "The block screen gets stricter each time you try again",
                onClick = { viewModel.update { it.copy(enabled = !it.enabled) } },
                trailing = { VioletSwitch(config.enabled) },
            )
            if (config.enabled) {
                Stepper("Prominent from attempt", config.prominentFrom, 2..config.distractionFreeFrom, { "$it" }, { v -> viewModel.update { it.copy(prominentFrom = v) } })
                Stepper("Distraction-free from", config.distractionFreeFrom, config.prominentFrom..EscalationConfig.MAX_THRESHOLD, { "$it" }, { v -> viewModel.update { it.copy(distractionFreeFrom = v) } })
                Stepper("Wait before leaving", config.waitSeconds, 0..EscalationConfig.MAX_WAIT_SECONDS, { if (it == 0) "None" else "${it}s" }, { v -> viewModel.update { it.copy(waitSeconds = v) } }, step = 5)
            }
            NavRow(Icons.Outlined.Schedule, "Repeating sessions", if (state.schedules.isEmpty()) "None yet. Create one from New focus session → Later → Repeat." else "${state.schedules.size} scheduled", trailing = null)
            state.schedules.forEach { s ->
                NavRow(
                    Icons.Outlined.Schedule,
                    "%02d:%02d · %s".format(s.startMinuteOfDay / 60, s.startMinuteOfDay % 60, formatMinutesShort(s.durationMinutes)),
                    "${s.days.sorted().joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }} · ${s.packages.size} apps · ${modeLabel(s.mode)}",
                    trailing = {
                        VioletSwitch(s.enabled) { app.setScheduleEnabled(s.id, it) }
                        IconButton(onClick = { deleting = s }) { Icon(Icons.Outlined.Delete, "Delete schedule", tint = Palette.TextMuted) }
                    },
                )
            }
        }

        Group("Appearance") {
            NavRow(
                Icons.Outlined.Animation, "Reduce motion", "Skip glow pulses and progress animations",
                onClick = { app.updatePrefs { it.copy(reduceMotion = !it.reduceMotion) } },
                trailing = { VioletSwitch(prefs.reduceMotion) },
            )
        }

        Group("Privacy & status") {
            NavRow(
                Icons.Outlined.Accessibility, "Accessibility service",
                when (state.enforcement) {
                    EnforcementStatus.ON -> "Running. Needed to detect and cover blocked apps."
                    EnforcementStatus.NOT_RUNNING -> "Switched on but not running. Turn it off and on again."
                    EnforcementStatus.OFF -> "Off. Needed to detect and cover blocked apps."
                },
                onClick = {
                    if (state.enforcement == EnforcementStatus.OFF) showDisclosure = true
                    else context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },
                trailing = {
                    StatusText(
                        when (state.enforcement) { EnforcementStatus.ON -> "Running"; EnforcementStatus.NOT_RUNNING -> "Stopped"; EnforcementStatus.OFF -> "Off" },
                        ok = state.enforcement == EnforcementStatus.ON,
                    )
                },
            )
            NavRow(
                Icons.Outlined.BarChart, "Usage access (optional)",
                "Shows time spent in blocked apps on the Calendar and Stats. Read from Android, kept on this device.",
                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                trailing = { StatusText(if (usageAccess) "Granted" else "Off", ok = usageAccess) },
            )
            NavRow(
                Icons.Outlined.BatteryChargingFull, "Keep f-istraction running",
                "Xiaomi: allow Autostart and set Battery saver to No restrictions. Vivo: allow high background power use. All phones: lock the app in Recents.",
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            )
            NavRow(
                Icons.Outlined.Restore, "Automatic re-enable",
                if (selfHeal) "Opening f-istraction during a session turns the blocker back on"
                else "Optional. From a computer run:\nadb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS",
                trailing = { StatusText(if (selfHeal) "On" else "Off", ok = selfHeal) },
            )
            NavRow(
                Icons.Outlined.Info, "What is measured",
                "Anti-distraction time is session time while the blocker was confirmed running. Protected time is how long " +
                    "sessions were scheduled. App usage is time spent in apps, never time saved. Nothing leaves this device: " +
                    "no internet permission, no analytics, no accounts.",
                trailing = { Text("v${BuildConfig.VERSION_NAME}", color = Palette.TextFaint, style = MaterialTheme.typography.bodySmall) },
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showDisclosure) AccessibilityDisclosureDialog(onDismiss = { showDisclosure = false })

    deleting?.let { s ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = Palette.SurfaceHigh,
            title = { Text("Delete this repeating session?") },
            text = { Text("Future occurrences are removed. A session that is already running keeps running until it ends.") },
            confirmButton = { TextButton(onClick = { app.deleteSchedule(s.id); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

internal fun modeLabel(m: SessionMode): String = when (m) {
    SessionMode.NORMAL -> "Normal"
    SessionMode.STRICT -> "Strict"
    SessionMode.CHALLENGE -> "Challenge"
}
