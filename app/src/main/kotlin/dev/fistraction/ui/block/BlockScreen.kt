package dev.fistraction.ui.block

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.fistraction.core.attempts.EscalationLevel
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.components.BrandMark
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.GhostButton
import dev.fistraction.ui.components.GlowRing
import dev.fistraction.ui.formatClockTime
import dev.fistraction.ui.formatRemaining
import dev.fistraction.ui.formatRemainingLong
import dev.fistraction.ui.theme.Palette
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

@Composable
fun BlockScreen(
    packageName: String,
    appLabel: String,
    endsAt: Instant,
    attempt: Int,
    level: EscalationLevel,
    waitSeconds: Int,
    onGoHome: () -> Unit,
) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(endsAt) {
        while (true) {
            now = Instant.now()
            delay(1_000)
        }
    }
    val remaining = if (now.isBefore(endsAt)) Duration.between(now, endsAt) else Duration.ZERO

    when (level) {
        EscalationLevel.DISTRACTION_FREE -> DistractionFree(appLabel, remaining, attempt, waitSeconds, onGoHome)
        else -> Standard(packageName, appLabel, endsAt, remaining, attempt, level == EscalationLevel.PROMINENT, onGoHome)
    }
}

private val BackdropGlow = Brush.radialGradient(
    0f to Color(0xFF2A1F7A).copy(alpha = 0.55f),
    0.55f to Color(0xFF120F36).copy(alpha = 0.35f),
    1f to Palette.Background,
    radius = 1400f,
)

@Composable
private fun Standard(
    packageName: String,
    appLabel: String,
    endsAt: Instant,
    remaining: Duration,
    attempt: Int,
    prominent: Boolean,
    onGoHome: () -> Unit,
) {
    val over = remaining.isZero
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .background(BackdropGlow),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            if (prominent && !over) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Palette.DangerContainer)
                        .border(1.dp, Palette.Danger.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text("Attempt $attempt this session", color = Palette.Danger, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(20.dp))
            }
            Box(contentAlignment = Alignment.Center) {
                GlowRing(size = 168.dp)
                AppIcon(packageName, size = 64.dp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    over -> "$appLabel is available again"
                    prominent -> "You've tried $appLabel $attempt times"
                    else -> "$appLabel is blocked"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.Text,
                textAlign = TextAlign.Center,
            )
            if (!over) {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (prominent) "Muscle memory. Put the phone down for a minute." else "You decided to focus.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.TextMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AccessTime, null, tint = Palette.VioletSoft, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(formatRemainingLong(remaining), style = MaterialTheme.typography.headlineMedium, color = Palette.Text)
                }
                Spacer(Modifier.height(28.dp))
                FCard(contentPadding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LockClock, null, tint = Palette.VioletSoft)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("This app is blocked until", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
                            Text(formatClockTime(endsAt), style = MaterialTheme.typography.titleMedium, color = Palette.Text)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Better things are waiting for you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextFaint,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            GhostButton(if (over) "Close" else "Go to home screen", onClick = onGoHome, icon = Icons.Outlined.Home)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 16.dp, glow = false)
                Spacer(Modifier.width(6.dp))
                Text("f-istraction", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
            }
        }
    }
}

private val QUOTES = listOf(
    // Attribution of this one is disputed, so it is not credited to anyone.
    "Discipline is choosing between what you want now and what you want most." to "Unknown",
    "You will never always be motivated. You have to learn to be disciplined." to "Unknown",
    "The successful warrior is the average man, with laser-like focus." to "Bruce Lee",
)

/**
 * Near-empty screen for repeated attempts. The exit button appears after a short, capped
 * wait. Calls and any allowed app that comes to the front dismiss it immediately (handled
 * by the service), so it never blocks essential functions.
 */
@Composable
private fun DistractionFree(
    appLabel: String,
    remaining: Duration,
    attempt: Int,
    waitSeconds: Int,
    onGoHome: () -> Unit,
) {
    var secondsLeft by remember { mutableIntStateOf(waitSeconds) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }
    val (quote, author) = remember(attempt) { QUOTES[attempt % QUOTES.size] }
    val over = remaining.isZero

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .background(
                Brush.verticalGradient(
                    0.6f to Color.Transparent,
                    1f to Color(0xFF1A1550).copy(alpha = 0.6f),
                ),
            ),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                if (over) "$appLabel is available again" else "“$quote”",
                color = Color(0xFFE9E9F2),
                style = MaterialTheme.typography.headlineSmall.copy(fontStyle = if (over) FontStyle.Normal else FontStyle.Italic),
                textAlign = TextAlign.Center,
            )
            if (!over) {
                Spacer(Modifier.height(14.dp))
                Text("— $author", color = Palette.TextFaint, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(36.dp))
                Text(
                    "$appLabel · attempt $attempt · ${formatRemaining(remaining)} left",
                    color = Palette.TextFaint,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(50.dp), contentAlignment = Alignment.Center) {
                if (secondsLeft > 0 && !over) {
                    Text("You can leave in ${secondsLeft}s", color = Palette.TextFaint, style = MaterialTheme.typography.labelLarge)
                } else {
                    GhostButton(if (over) "Close" else "Go to home screen", onClick = onGoHome, icon = Icons.Outlined.Home)
                }
            }
            Spacer(Modifier.height(20.dp))
            BrandMark(size = 22.dp)
        }
    }
}
