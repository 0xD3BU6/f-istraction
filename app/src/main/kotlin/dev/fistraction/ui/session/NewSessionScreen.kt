package dev.fistraction.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.fistraction.core.session.SessionMode
import dev.fistraction.ui.components.ChoiceChip
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.PrimaryButton
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.components.SectionTitle
import dev.fistraction.ui.formatClockTime
import dev.fistraction.ui.formatDateTime
import dev.fistraction.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private val PRESETS = listOf(15L to "15m", 30L to "30m", 60L to "1h", 120L to "2h", 180L to "3h")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewSessionScreen(
    viewModel: NewSessionViewModel,
    onEditBlockList: () -> Unit,
    onEditEscalation: () -> Unit,
    onDone: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var preset by rememberSaveable { mutableStateOf<Long?>(null) }
    var customOpen by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf("") }
    var later by rememberSaveable { mutableStateOf(false) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    var startMinute by rememberSaveable { mutableIntStateOf(((LocalTime.now().hour + 1) % 24) * 60) }
    var days by rememberSaveable { mutableStateOf(DayOfWeek.entries.take(5).map { it.ordinal }.toSet()) }
    var modeName by rememberSaveable { mutableStateOf<String?>(null) }
    var pickingTime by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val mode = modeName?.let { SessionMode.valueOf(it) } ?: state.prefs.defaultMode
    // Until the user picks one, the duration is their default from Settings.
    val minutes: Long? = if (customOpen) custom.toLongOrNull() else preset ?: state.prefs.defaultDurationMinutes.toLong()
    val time = LocalTime.of(startMinute / 60, startMinute % 60)
    val selected = state.selected

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("New focus session", "Choose what to block and for how long.")

        FCard {
            SectionTitle("Select apps") { Text("${selected.size} selected", style = MaterialTheme.typography.labelLarge, color = Palette.VioletSoft) }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.apps.forEach { app -> SelectableIcon(app, app.packageName in selected) { viewModel.toggle(app.packageName) } }
                AddTile(onEditBlockList)
            }
            if (state.apps.isEmpty() && !state.loading) {
                Text("Your block list is empty. Tap Add apps.", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
            }
        }

        FCard {
            SectionTitle("Duration")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PRESETS.forEach { (m, label) ->
                    ChoiceChip(label, selected = !customOpen && minutes == m, onClick = { preset = m; customOpen = false })
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChoiceChip("Custom", selected = customOpen, onClick = { customOpen = true })
            }
            if (customOpen) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(Palette.SurfaceHigh)
                        .border(1.dp, Palette.Outline, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = custom,
                        onValueChange = { v -> custom = v.filter(Char::isDigit).take(4) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = Palette.Text),
                        cursorBrush = SolidColor(Palette.Violet),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (custom.isEmpty()) Text("Minutes", color = Palette.TextFaint, style = MaterialTheme.typography.titleMedium)
                            inner()
                        },
                    )
                    Text("min", color = Palette.TextMuted)
                }
            }
        }

        FCard {
            SectionTitle("Start")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("Now", selected = !later, onClick = { later = false; repeat = false })
                ChoiceChip("Later", selected = later, onClick = { later = true })
            }
            if (later) {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.SurfaceHigh).clickable { pickingTime = true }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Eyebrow("Starts at", modifier = Modifier.weight(1f))
                    Text("%02d:%02d".format(time.hour, time.minute), style = MaterialTheme.typography.titleLarge, color = Palette.Text)
                }
                minutes?.takeIf { it > 0 }?.let {
                    Text("Ends at %02d:%02d".format(time.plusMinutes(it).hour, time.plusMinutes(it).minute), style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Repeat", style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                        Text("Run this window automatically on chosen days", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
                    }
                    Switch(
                        checked = repeat, onCheckedChange = { repeat = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = Palette.Violet, checkedThumbColor = Color.White, checkedBorderColor = Palette.Violet),
                    )
                }
                if (repeat) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        DayOfWeek.entries.forEach { d ->
                            val on = d.ordinal in days
                            Box(
                                Modifier.size(38.dp).clip(CircleShape).background(if (on) Palette.Violet else Palette.SurfaceHigh)
                                    .clickable(role = Role.Checkbox) { days = if (on) days - d.ordinal else days + d.ordinal },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = if (on) Color.White else Palette.TextMuted, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        FCard {
            SectionTitle("Session mode")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SessionMode.entries.forEach { m -> ModeOption(m, m == mode) { modeName = m.name } }
            }
        }

        FCard(onClick = onEditEscalation) {
            SectionTitle("Attempt escalation") { Text("Edit", style = MaterialTheme.typography.labelLarge, color = Palette.VioletSoft) }
            Spacer(Modifier.height(6.dp))
            Text(escalationSummary(mode.escalation(state.escalation)), style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
            if (mode == SessionMode.STRICT) Text("Strict mode overrides your escalation settings for this session.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        }

        FCard(highlight = true) {
            Eyebrow("Summary")
            Spacer(Modifier.height(8.dp))
            val whenText = when {
                !later -> "Starts now" + (minutes?.takeIf { it > 0 }?.let { " · ends ${formatClockTime(Instant.now().plus(Duration.ofMinutes(it)))}" } ?: "")
                repeat -> "Every ${days.sorted().joinToString(", ") { DayOfWeek.entries[it].getDisplayName(TextStyle.SHORT, Locale.getDefault()) }} at %02d:%02d".format(time.hour, time.minute)
                else -> "Once at %02d:%02d".format(time.hour, time.minute)
            }
            SummaryLine("Apps", "${selected.size}")
            SummaryLine("Duration", minutes?.takeIf { it > 0 }?.let { formatDuration(it) } ?: "–")
            SummaryLine("When", whenText)
            SummaryLine("Mode", mode.name.lowercase().replaceFirstChar { it.uppercase() })
        }

        error?.let { Text(it, color = Palette.Danger, style = MaterialTheme.typography.bodyMedium) }

        PrimaryButton(
            if (repeat) "Create schedule" else "Start Session",
            onClick = { confirming = true },
            enabled = selected.isNotEmpty() && minutes != null && minutes > 0 && (!repeat || days.isNotEmpty()),
        )
        Spacer(Modifier.height(8.dp))
    }

    if (pickingTime) {
        val tp = rememberTimePickerState(startMinute / 60, startMinute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            containerColor = Palette.SurfaceHigh,
            text = { TimePicker(tp) },
            confirmButton = { TextButton(onClick = { startMinute = tp.hour * 60 + tp.minute; pickingTime = false }) { Text("Set") } },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
        )
    }

    if (confirming && minutes != null) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = Palette.SurfaceHigh,
            title = { Text(if (repeat) "Create a repeating session?" else "Lock ${selected.size} app${if (selected.size == 1) "" else "s"} for ${formatDuration(minutes)}?") },
            text = { Text("Once a session has started, you can't end it early from f-istraction.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    val plan = when {
                        !later -> StartPlan.Now
                        repeat -> StartPlan.Repeat(time, days.mapTo(mutableSetOf()) { DayOfWeek.entries[it] })
                        else -> StartPlan.Later(time)
                    }
                    scope.launch {
                        when (val r = viewModel.start(minutes, mode, plan)) {
                            StartOutcome.Started -> onDone("Session started")
                            is StartOutcome.Scheduled -> onDone("Scheduled for ${formatDateTime(r.at)}")
                            StartOutcome.Repeating -> onDone("Repeating session created")
                            is StartOutcome.Error -> error = r.message
                        }
                    }
                }) { Text(if (repeat) "Create" else "Start") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
    }
}
