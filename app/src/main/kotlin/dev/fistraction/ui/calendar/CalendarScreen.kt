package dev.fistraction.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.fistraction.appContainer
import dev.fistraction.core.progress.DayStats
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.FProgressBar
import dev.fistraction.ui.components.MetricTile
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.formatDate
import dev.fistraction.ui.formatHm
import dev.fistraction.ui.theme.Palette
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(state: AppUiState, onOpenUsageSettings: () -> Unit, modifier: Modifier = Modifier) {
    val snap = state.progress
    if (snap == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Violet) }
        return
    }
    val calc = snap.calculator
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(calc.today).toString()) }
    var selectedText by rememberSaveable { mutableStateOf(calc.today.toString()) }
    val month = YearMonth.parse(monthText)
    val selected = LocalDate.parse(selectedText)
    val goal = snap.goalMinutes

    val lastDay = minOf(month.atEndOfMonth(), calc.today)
    val monthDays: Map<LocalDate, DayStats> =
        if (month.atDay(1).isAfter(calc.today)) emptyMap() else calc.days(month.atDay(1), lastDay).associateBy { it.date }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Calendar", "Your anti-distraction journey.")

        FCard(contentPadding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthText = month.minusMonths(1).toString() }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous month", tint = Palette.Text)
                }
                Text(
                    "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { monthText = month.plusMonths(1).toString() },
                    enabled = month.isBefore(YearMonth.from(calc.today)),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next month", tint = if (month.isBefore(YearMonth.from(calc.today))) Palette.Text else Palette.TextFaint)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                DayOfWeek.entries.forEach {
                    Text(
                        it.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.TextFaint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val offset = month.atDay(1).dayOfWeek.ordinal
            val cells = offset + month.lengthOfMonth()
            val rows = (cells + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val dayNum = r * 7 + c - offset + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                            if (dayNum in 1..month.lengthOfMonth()) {
                                val date = month.atDay(dayNum)
                                DayCell(
                                    date = date,
                                    stats = monthDays[date],
                                    goal = goal,
                                    future = date.isAfter(calc.today),
                                    selected = date == selected,
                                    today = date == calc.today,
                                    onClick = { if (!date.isAfter(calc.today)) selectedText = date.toString() },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Legend()
        }

        SelectedDay(state, calc.dayStats(selected), goal, onOpenUsageSettings)

        val values = monthDays.values
        val total = values.fold(Duration.ZERO) { a, d -> a + d.verified }
        val counted = values.size.coerceAtLeast(1)
        val best = values.filter { it.verified > Duration.ZERO }.maxByOrNull { it.verified }
        Eyebrow("This month")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Total", formatHm(total), "anti-distraction", Modifier.weight(1f))
            MetricTile("Daily average", formatHm(total.dividedBy(counted.toLong())), "over $counted days", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Best day", best?.let { formatHm(it.verified) } ?: "–", best?.let { formatDate(it.date) } ?: "no activity yet", Modifier.weight(1f))
            MetricTile("Goal reached", "${values.count { it.verifiedMinutes >= goal }}", "days", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun heatColor(stats: DayStats?, goal: Int): Color {
    val m = stats?.verifiedMinutes ?: 0
    return when {
        m <= 0 -> Palette.Surface
        m < 30 -> Color(0xFF2A2160)
        m < goal -> Color(0xFF4B33B5)
        else -> Palette.Violet
    }
}

@Composable
private fun DayCell(date: LocalDate, stats: DayStats?, goal: Int, future: Boolean, selected: Boolean, today: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(if (future) Color.Transparent else heatColor(stats, goal))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = when {
                    selected -> Palette.VioletSoft
                    today -> Palette.OutlineStrong
                    else -> Color.Transparent
                },
                shape = shape,
            )
            .clickable(enabled = !future, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.labelMedium,
            color = when {
                future -> Palette.TextFaint
                (stats?.verifiedMinutes ?: 0) >= goal -> Color.White
                else -> Palette.TextMuted
            },
        )
        if (!future && (stats?.verifiedMinutes ?: 0) >= goal) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Palette.Success),
            )
        }
    }
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Less", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        listOf(Palette.Surface, Color(0xFF2A2160), Color(0xFF4B33B5), Palette.Violet).forEach {
            Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(it).border(1.dp, Palette.Outline, RoundedCornerShape(4.dp)))
        }
        Text("Goal met", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(6.dp).clip(CircleShape).background(Palette.Success))
        Text("Streak day", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
    }
}

@Composable
private fun SelectedDay(state: AppUiState, day: DayStats, goal: Int, onOpenUsageSettings: () -> Unit) {
    val context = LocalContext.current
    val usage = context.appContainer.usage
    val packages = remember(state.blockList, state.progress) {
        val r = state.progress!!.calculator.dayRange(day.date)
        state.blockList + state.progress.calculator.outcomesEndingIn(r).flatMap { it.session.packages }
    }
    var usageResult by remember(day.date) { mutableStateOf<UsageResult>(UsageResult.Loading) }
    LaunchedEffect(day.date, packages) {
        val r = state.progress!!.calculator.dayRange(day.date)
        usageResult = when {
            !usage.hasAccess() -> UsageResult.NoAccess
            !usage.covers(r.start) -> UsageResult.TooOld
            else -> usage.foregroundTime(r.start, r.end, packages)?.let { UsageResult.Data(it) } ?: UsageResult.TooOld
        }
    }

    FCard(highlight = true) {
        Text(formatDate(day.date), style = MaterialTheme.typography.titleMedium, color = Palette.Text)
        Spacer(Modifier.height(10.dp))
        Eyebrow("Anti-distraction time")
        Text(formatHm(day.verified), style = MaterialTheme.typography.headlineMedium, color = Palette.Text)
        Spacer(Modifier.height(8.dp))
        FProgressBar(if (goal > 0) day.verifiedMinutes.toFloat() / goal else 0f, height = 6.dp)
        Text(
            "Goal ${formatHm(Duration.ofMinutes(goal.toLong()))}${if (day.verifiedMinutes >= goal) " · reached" else ""}",
            style = MaterialTheme.typography.bodySmall,
            color = if (day.verifiedMinutes >= goal) Palette.Success else Palette.TextFaint,
        )
        Spacer(Modifier.height(12.dp))
        Row {
            Fact("Protected", formatHm(day.protectedTime), Modifier.weight(1f))
            Fact("Sessions", "${day.completedSessions}", Modifier.weight(1f))
            Fact("Attempts", "${day.attempts}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Eyebrow("Time in blocked apps")
        Spacer(Modifier.height(6.dp))
        when (val u = usageResult) {
            UsageResult.Loading -> Text("Loading…", color = Palette.TextFaint, style = MaterialTheme.typography.bodySmall)
            UsageResult.NoAccess -> Column {
                Text(
                    "Not available. Allow Usage access to see how long you spent in each blocked app.",
                    color = Palette.TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Grant usage access",
                    color = Palette.VioletSoft,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 6.dp).clickable(onClick = onOpenUsageSettings),
                )
            }
            UsageResult.TooOld -> Text(
                "Not available. Android only keeps app usage for the last 7 days.",
                color = Palette.TextMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            is UsageResult.Data -> {
                val rows = u.byPackage.entries.filter { it.value >= Duration.ofMinutes(1) }.sortedByDescending { it.value }
                if (rows.isEmpty()) {
                    Text("No time in blocked apps.", color = Palette.Success, style = MaterialTheme.typography.bodySmall)
                } else {
                    rows.forEach { (pkg, d) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(pkg, size = 24.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(state.label(pkg), color = Palette.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(formatHm(d), color = Palette.TextMuted, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Text(
                    "This is time spent in the apps, not time saved.",
                    color = Palette.TextFaint,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Eyebrow(label)
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
    }
}

private sealed interface UsageResult {
    data object Loading : UsageResult
    data object NoAccess : UsageResult
    data object TooOld : UsageResult
    data class Data(val byPackage: Map<String, Duration>) : UsageResult
}
