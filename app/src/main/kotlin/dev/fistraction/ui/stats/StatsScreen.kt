package dev.fistraction.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.fistraction.appContainer
import dev.fistraction.core.progress.ProgressCalculator
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.components.EmptyState
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.FProgressBar
import dev.fistraction.ui.components.MetricTile
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.components.SectionTitle
import dev.fistraction.ui.components.SegmentedTabs
import dev.fistraction.ui.formatDate
import dev.fistraction.ui.formatHm
import dev.fistraction.ui.theme.Palette
import java.time.Duration
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private enum class Period(val label: String, val days: Long?) { D7("7D", 7), D30("30D", 30), D90("90D", 90), ALL("All", null) }

private data class Bucket(val label: String, val verified: Duration, val sessions: Int)

@Composable
fun StatsScreen(state: AppUiState, modifier: Modifier = Modifier) {
    val snap = state.progress
    if (snap == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Violet) }
        return
    }
    val calc = snap.calculator
    var periodIx by rememberSaveable { mutableStateOf(0) }
    val period = Period.entries[periodIx]
    val to = calc.today
    val from = period.days?.let { to.minusDays(it - 1) } ?: calc.firstDay
    val length = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1
    val prevFrom = from.minusDays(length)
    val prevTo = from.minusDays(1)

    val range = calc.range(from, to)
    val verified = calc.verifiedIn(range)
    val prevVerified = if (period == Period.ALL) null else calc.verifiedIn(calc.range(prevFrom, prevTo))
    val outcomes = calc.outcomesEndingIn(range)
    val completed = outcomes.count { it.completed }
    val attempts = calc.attemptsIn(range)
    val days = calc.days(from, to)
    val best = days.filter { it.verified > Duration.ZERO }.maxByOrNull { it.verified }
    val goalDays = days.count { it.verifiedMinutes >= snap.goalMinutes }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Stats", "Your anti-distraction journey in numbers.")
        SegmentedTabs(Period.entries.map { it.label }, periodIx, { periodIx = it })

        if (calc.outcomes.isEmpty()) {
            EmptyState(Icons.Outlined.BarChart, "No sessions yet", "Start a focus session and your stats will build up here.")
            return@Column
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Anti-distraction", formatHm(verified), trendText(verified, prevVerified), Modifier.weight(1f),
                valueColor = Palette.Text)
            MetricTile("Sessions", "$completed", "completed of ${outcomes.size}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Daily average", formatHm(verified.dividedBy(length)), "over $length days", Modifier.weight(1f))
            MetricTile("Blocked attempts", "${attempts.size}", "tries to open blocked apps", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Current streak", "${snap.streak.current} d", "longest ${snap.streak.longest} d", Modifier.weight(1f))
            MetricTile("Best day", best?.let { formatHm(it.verified) } ?: "–", best?.let { formatDate(it.date) } ?: "–", Modifier.weight(1f))
        }

        if (prevVerified != null) TrendCard(verified, prevVerified)

        val buckets = buckets(calc, from, to, length)
        FCard {
            SectionTitle("Daily anti-distraction time")
            Text(if (length > 90) "Per week" else "Per day", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
            Spacer(Modifier.height(12.dp))
            BarChart(buckets.map { it.verified.toMinutes().toFloat() / 60f }, buckets.map { it.label }, unit = "h",
                goalLine = if (length <= 90) snap.goalMinutes / 60f else null)
        }

        FCard {
            SectionTitle("Completed sessions")
            Spacer(Modifier.height(12.dp))
            BarChart(buckets.map { it.sessions.toFloat() }, buckets.map { it.label }, unit = "", brush = Palette.VioletBlue)
        }

        FCard {
            SectionTitle("Goal progress")
            Spacer(Modifier.height(8.dp))
            Text("Goal reached on $goalDays of $length days", style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
            Spacer(Modifier.height(8.dp))
            FProgressBar(goalDays.toFloat() / length)
        }

        TopAttempted(state, attempts.groupingBy { it.packageName }.eachCount())

        UsageBreakdown(state, from, to)
        Spacer(Modifier.height(8.dp))
    }
}

private fun trendText(now: Duration, prev: Duration?): String {
    if (prev == null) return "all time"
    if (prev.isZero) return if (now.isZero) "no change" else "up from 0"
    val pct = ((now.toMinutes() - prev.toMinutes()) * 100 / prev.toMinutes().coerceAtLeast(1))
    return if (pct >= 0) "+$pct% vs previous" else "$pct% vs previous"
}

@Composable
private fun TrendCard(now: Duration, prev: Duration) {
    val diff = now.toMinutes() - prev.toMinutes()
    val (icon, color, text) = when {
        diff > 0 -> Triple(Icons.AutoMirrored.Outlined.TrendingUp, Palette.Success, "Up ${formatHm(Duration.ofMinutes(diff))} on the previous period")
        diff < 0 -> Triple(Icons.AutoMirrored.Outlined.TrendingDown, Palette.Warning, "Down ${formatHm(Duration.ofMinutes(-diff))} on the previous period")
        else -> Triple(Icons.AutoMirrored.Outlined.TrendingFlat, Palette.TextMuted, "Same as the previous period")
    }
    FCard(contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
        }
    }
}

private fun buckets(calc: ProgressCalculator, from: LocalDate, to: LocalDate, length: Long): List<Bucket> {
    if (length <= 90) {
        return calc.days(from, to).map { d ->
            val label = if (length <= 7) d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) else "${d.date.dayOfMonth}"
            Bucket(label, d.verified, d.completedSessions)
        }
    }
    val out = mutableListOf<Bucket>()
    var w = calc.weekStart(from)
    while (!w.isAfter(to)) {
        val r = calc.range(maxOf(w, from), minOf(w.plusDays(6), to))
        out += Bucket("${w.dayOfMonth}/${w.monthValue}", calc.verifiedIn(r), calc.outcomesEndingIn(r).count { it.completed })
        w = w.plusWeeks(1)
    }
    return out
}

/** Labelled bar chart. Long series show only a few labels so text never overlaps. */
@Composable
private fun BarChart(values: List<Float>, labels: List<String>, unit: String, goalLine: Float? = null, brush: Brush = Palette.PrimaryGradient) {
    val max = maxOf(values.maxOrNull() ?: 0f, goalLine ?: 0f, if (unit == "h") 1f else 1f)
    Row {
        Column(Modifier.height(140.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(fmtAxis(max, unit), style = MaterialTheme.typography.labelSmall, color = Palette.TextFaint)
            Text(fmtAxis(max / 2, unit), style = MaterialTheme.typography.labelSmall, color = Palette.TextFaint)
            Text("0", style = MaterialTheme.typography.labelSmall, color = Palette.TextFaint)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                val n = values.size.coerceAtLeast(1)
                val slot = size.width / n
                val barW = (slot * 0.6f).coerceAtMost(28.dp.toPx())
                drawLine(Palette.Outline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                values.forEachIndexed { i, v ->
                    val h = if (max <= 0f) 0f else (v / max) * size.height
                    val x = i * slot + (slot - barW) / 2
                    if (h > 0f) {
                        drawRoundRect(brush, Offset(x, size.height - h), Size(barW, h), CornerRadius(barW / 3))
                    }
                }
                goalLine?.let { g ->
                    val y = size.height - (g / max) * size.height
                    drawLine(Palette.Success.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                val step = when {
                    labels.size <= 8 -> 1
                    labels.size <= 31 -> 5
                    else -> labels.size / 6
                }.coerceAtLeast(1)
                labels.forEachIndexed { i, l ->
                    Text(
                        if (i % step == 0) l else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.TextFaint,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            if (goalLine != null) {
                Text("Dashed line: daily goal", style = MaterialTheme.typography.labelSmall, color = Palette.TextFaint)
            }
        }
    }
}

private fun fmtAxis(v: Float, unit: String): String = if (unit == "h") {
    if (v >= 1f) "%.1fh".format(v) else "${(v * 60).toInt()}m"
} else "%.0f".format(v)

@Composable
private fun TopAttempted(state: AppUiState, counts: Map<String, Int>) {
    FCard {
        SectionTitle("Most attempted blocked apps")
        Spacer(Modifier.height(8.dp))
        if (counts.isEmpty()) {
            Text("No attempts to open a blocked app in this period.", style = MaterialTheme.typography.bodyMedium, color = Palette.Success)
        } else {
            val max = counts.values.max()
            counts.entries.sortedByDescending { it.value }.take(5).forEach { (pkg, n) ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(state.label(pkg), style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
                        Spacer(Modifier.height(4.dp))
                        FProgressBar(n.toFloat() / max, height = 4.dp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("$n", style = MaterialTheme.typography.labelLarge, color = Palette.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun UsageBreakdown(state: AppUiState, from: LocalDate, to: LocalDate) {
    val usage = LocalContext.current.appContainer.usage
    val calc = state.progress!!.calculator
    var data by remember(from, to) { mutableStateOf<Map<String, Duration>?>(null) }
    var message by remember(from, to) { mutableStateOf<String?>(null) }
    LaunchedEffect(from, to, state.blockList) {
        val start = calc.range(from, to).start
        val end = calc.range(from, to).end
        when {
            !usage.hasAccess() -> message = "Not available. Allow Usage access in Settings → Privacy & status."
            !usage.covers(start) -> message = "Not available for this range. Android only keeps app usage for the last 7 days; choose 7D."
            else -> data = usage.foregroundTime(start, end, state.blockList)
        }
    }
    FCard {
        SectionTitle("Time in blocked apps")
        Text("Measured by Android. This is time spent in the apps, not time saved.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        Spacer(Modifier.height(8.dp))
        val d = data
        when {
            message != null -> Text(message!!, style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted)
            d == null -> Text("Loading…", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
            else -> {
                val rows = d.entries.filter { it.value >= Duration.ofMinutes(1) }.sortedByDescending { it.value }
                if (rows.isEmpty()) Text("No time in blocked apps.", style = MaterialTheme.typography.bodyMedium, color = Palette.Success)
                rows.take(6).forEach { (pkg, t) ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(pkg, size = 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(state.label(pkg), style = MaterialTheme.typography.bodyMedium, color = Palette.Text, modifier = Modifier.weight(1f))
                        Text(formatHm(t), style = MaterialTheme.typography.labelLarge, color = Palette.TextMuted)
                    }
                }
            }
        }
    }
}

