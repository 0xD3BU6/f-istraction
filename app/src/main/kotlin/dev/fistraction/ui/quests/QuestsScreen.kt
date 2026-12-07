package dev.fistraction.ui.quests

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.fistraction.core.progress.QuestCatalog
import dev.fistraction.core.progress.QuestPeriod
import dev.fistraction.core.progress.QuestProgress
import dev.fistraction.core.progress.QuestState
import dev.fistraction.ui.AppUiState
import dev.fistraction.ui.components.EmptyState
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.components.FIcons
import dev.fistraction.ui.components.FProgressBar
import dev.fistraction.ui.components.IconTile
import dev.fistraction.ui.components.Pill
import dev.fistraction.ui.components.PrimaryButton
import dev.fistraction.ui.components.ScreenHeader
import dev.fistraction.ui.components.SegmentedTabs
import dev.fistraction.ui.formatDateTime
import dev.fistraction.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun QuestsScreen(state: AppUiState, onClaim: suspend (QuestProgress) -> Int, modifier: Modifier = Modifier) {
    val snap = state.progress
    var tab by rememberSaveable { mutableStateOf(0) }
    var detail by remember { mutableStateOf<QuestProgress?>(null) }
    var reward by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reward) {
        if (reward != null) {
            delay(1800)
            reward = null
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        ScreenHeader("Quests", "Complete quests. Earn XP. Level up.")
        Spacer(Modifier.height(14.dp))
        SegmentedTabs(listOf("Daily", "Weekly", "Special", "History"), tab, { tab = it })
        Spacer(Modifier.height(12.dp))

        if (snap == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Violet) }
            return@Column
        }

        Box(Modifier.fillMaxSize()) {
            if (tab == 3) {
                History(snap.claims)
            } else {
                val period = QuestPeriod.entries[tab]
                val quests = snap.quests.filter { it.definition.period == period }
                if (quests.isEmpty()) {
                    EmptyState(FIcons.Swords, "No quests here", "New quests will appear here.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text(
                                when (period) {
                                    QuestPeriod.DAILY -> "Resets at midnight. Claim rewards before the day ends."
                                    QuestPeriod.WEEKLY -> "Resets every Monday. Claim rewards before the week ends."
                                    QuestPeriod.SPECIAL -> "One-time challenges."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.TextFaint,
                            )
                        }
                        items(quests, key = { it.definition.id }) { q -> QuestCard(q, onOpen = { detail = q }) }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = reward != null,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            ) {
                Pill("+${reward ?: 0} XP earned", color = Palette.Text, background = Palette.VioletDeep)
            }
        }
    }

    detail?.let { q ->
        val live = snap?.quests?.firstOrNull { it.definition.id == q.definition.id } ?: q
        QuestDetail(
            q = live,
            onClaim = {
                scope.launch {
                    val xp = onClaim(live)
                    if (xp > 0) reward = xp
                    detail = null
                }
            },
            onDismiss = { detail = null },
        )
    }
}

@Composable
private fun QuestCard(q: QuestProgress, onOpen: () -> Unit) {
    val d = q.definition
    FCard(onClick = onOpen, contentPadding = 14.dp, highlight = q.state == QuestState.COMPLETED) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(FIcons.forKey(d.icon), tint = if (q.state == QuestState.CLAIMED) Palette.Success else Palette.VioletSoft, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.title, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
                Text(d.objective, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted, maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            Text("+${d.xp} XP", style = MaterialTheme.typography.labelLarge, color = Palette.VioletSoft)
        }
        Spacer(Modifier.height(10.dp))
        FProgressBar(q.fraction, height = 6.dp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(progressText(q), style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint, modifier = Modifier.weight(1f))
            when (q.state) {
                QuestState.IN_PROGRESS -> Unit
                QuestState.COMPLETED -> Pill("Claim reward", color = Palette.Text, background = Palette.VioletDeep)
                QuestState.CLAIMED -> Pill("Claimed", color = Palette.Success)
            }
        }
    }
}

private fun progressText(q: QuestProgress): String {
    val unit = q.definition.unit
    return if (unit == "min" && q.definition.target >= 60) {
        "${fmtMin(q.current)} / ${fmtMin(q.definition.target)}"
    } else {
        "${q.current} / ${q.definition.target}${if (unit.isNotEmpty() && unit != "min") " $unit" else if (unit == "min") " min" else ""}"
    }
}

private fun fmtMin(m: Int): String = if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"

@Composable
private fun QuestDetail(q: QuestProgress, onClaim: () -> Unit, onDismiss: () -> Unit) {
    val d = q.definition
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.SurfaceHigh,
        icon = { IconTile(FIcons.forKey(d.icon), size = 52.dp) },
        title = { Text(d.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(d.objective, color = Palette.TextMuted)
                FProgressBar(q.fraction)
                Text(progressText(q), style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
                Row {
                    Eyebrow("Reward", modifier = Modifier.weight(1f))
                    Text("+${d.xp} XP", color = Palette.VioletSoft, style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    "Progress uses anti-distraction time: minutes inside a session while the blocker was running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextFaint,
                )
                if (q.state == QuestState.COMPLETED) {
                    Spacer(Modifier.height(4.dp))
                    PrimaryButton("Claim +${d.xp} XP", onClick = onClaim)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun History(claims: List<dev.fistraction.core.progress.QuestClaim>) {
    if (claims.isEmpty()) {
        EmptyState(Icons.Outlined.History, "No completed quests yet", "Claimed rewards will be listed here.")
        return
    }
    val titles = QuestCatalog.all.associate { it.id to it.title }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(claims, key = { it.questId + it.periodKey }) { c ->
            FCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Outlined.CheckCircle, tint = Palette.Success, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(titles[c.questId] ?: c.questId, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
                        Text(formatDateTime(c.claimedAt), style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
                    }
                    Text("+${c.xp} XP", color = Palette.VioletSoft, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item { Spacer(Modifier.fillMaxWidth().height(16.dp)) }
    }
}
