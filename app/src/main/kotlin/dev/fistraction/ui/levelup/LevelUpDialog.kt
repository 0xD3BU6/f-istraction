package dev.fistraction.ui.levelup

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.fistraction.core.progress.AchievementStatus
import dev.fistraction.core.progress.Leveling
import dev.fistraction.ui.components.BrandMark
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.LocalReduceMotion
import dev.fistraction.ui.components.PrimaryButton
import dev.fistraction.ui.theme.Palette

@Composable
fun LevelUpDialog(from: Int, to: Int, totalXp: Long, recent: List<AchievementStatus>, onContinue: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val pulse by rememberInfiniteTransition(label = "glow").animateFloat(
        1f, if (reduce) 1f else 1.08f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse",
    )
    val oldTitle = Leveling.titleFor(from)
    val newTitle = Leveling.titleFor(to)
    Dialog(onDismissRequest = onContinue, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Background)
                .background(Brush.radialGradient(listOf(Color(0xFF3A2590).copy(alpha = 0.7f), Color.Transparent), radius = 1100f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.scale(pulse)) { BrandMark(size = 140.dp) }
                Text("LEVEL UP", style = MaterialTheme.typography.displaySmall, color = Palette.Text)
                Text("Lv. $from  →  Lv. $to", style = MaterialTheme.typography.headlineSmall, color = Palette.VioletSoft)
                Text(newTitle, style = MaterialTheme.typography.titleMedium, color = Palette.TextMuted)
                Spacer(Modifier.height(8.dp))
                FCard {
                    Eyebrow("Rewards")
                    Spacer(Modifier.height(8.dp))
                    Text("$totalXp XP total", color = Palette.Text, style = MaterialTheme.typography.bodyLarge)
                    if (newTitle != oldTitle) Text("New title: $newTitle", color = Palette.Text, style = MaterialTheme.typography.bodyLarge)
                    recent.forEach { Text("Unlocked: ${it.definition.name}", color = Palette.Text, style = MaterialTheme.typography.bodyLarge) }
                }
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Continue", onClick = onContinue)
                Text("Every level is earned with verified focus.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint, textAlign = TextAlign.Center)
            }
        }
    }
}
