package dev.fistraction.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.fistraction.core.progress.AchievementStatus
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.FIcons
import dev.fistraction.ui.components.IconTile
import dev.fistraction.ui.components.Pill
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.formatDate
import dev.fistraction.ui.theme.Palette
import java.time.ZoneId

@Composable
fun AchievementsScreen(state: AppUiState, modifier: Modifier = Modifier) {
    val list = state.progress?.achievements.orEmpty()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            ScreenHeader("Achievements", "${list.count { it.unlocked }} of ${list.size} unlocked")
        }
        items(list, key = { it.definition.id }) { Badge(it) }
    }
}

@Composable
private fun Badge(a: AchievementStatus) {
    val d = a.definition
    FCard(highlight = a.unlocked, contentPadding = 14.dp, modifier = Modifier.alpha(if (a.unlocked) 1f else 0.55f)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(if (a.unlocked) FIcons.forKey(d.icon) else Icons.Outlined.Lock, tint = if (a.unlocked) Palette.VioletSoft else Palette.TextFaint, size = 52.dp)
            Spacer(Modifier.height(10.dp))
            Text(d.name, style = MaterialTheme.typography.titleSmall, color = Palette.Text, textAlign = TextAlign.Center)
            Text(d.description, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted, textAlign = TextAlign.Center, minLines = 2)
            Spacer(Modifier.height(8.dp))
            Box(contentAlignment = Alignment.Center) {
                val at = a.unlockedAt
                when {
                    at != null -> Pill(formatDate(at.atZone(ZoneId.systemDefault()).toLocalDate()), color = Palette.Success)
                    d.xp > 0 -> Pill("+${d.xp} XP")
                    else -> Pill("Locked", color = Palette.TextFaint)
                }
            }
        }
    }
}
