package dev.fistraction.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.fistraction.core.apps.InstalledApp
import dev.fistraction.core.attempts.EscalationConfig
import dev.fistraction.core.session.SessionMode
import dev.fistraction.ui.components.AppIcon
import dev.fistraction.ui.theme.Palette

@Composable
internal fun SelectableIcon(app: InstalledApp, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(58.dp).clickable(role = Role.Checkbox, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(Modifier.alpha(if (selected) 1f else 0.35f)) { AppIcon(app.packageName, size = 48.dp) }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(Palette.Violet).border(2.dp, Palette.Surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Check, null, tint = Palette.Text, modifier = Modifier.size(11.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(app.label, style = MaterialTheme.typography.bodySmall, color = if (selected) Palette.Text else Palette.TextFaint, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun AddTile(onClick: () -> Unit) {
    Column(Modifier.width(58.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Palette.OutlineStrong, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Add, contentDescription = "Add apps", tint = Palette.VioletSoft)
        }
        Spacer(Modifier.height(6.dp))
        Text("Add apps", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint, maxLines = 1)
    }
}

@Composable
internal fun ModeOption(mode: SessionMode, selected: Boolean, onClick: () -> Unit) {
    val (title, body) = when (mode) {
        SessionMode.NORMAL -> "Normal" to "Your escalation settings: reminder, then stronger screens."
        SessionMode.STRICT -> "Strict" to "From the 2nd attempt, a distraction-free screen with at least a 20 s wait."
        SessionMode.CHALLENGE -> "Challenge" to "Finish without a single attempt to open a blocked app to earn double XP."
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Palette.SurfaceHigher else Palette.Surface)
            .border(1.dp, if (selected) Palette.Violet else Palette.Outline, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (selected) Palette.Violet else Palette.OutlineStrong, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Palette.Violet)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
    }
}

internal fun escalationSummary(e: EscalationConfig): String {
    val c = e.normalized()
    if (!c.enabled) return "Off · the same reminder every time"
    val wait = if (c.waitSeconds > 0) " (${c.waitSeconds}s wait)" else ""
    return if (c.prominentFrom == c.distractionFreeFrom) {
        "1st: reminder · ${ordinal(c.distractionFreeFrom)}+: distraction-free$wait"
    } else {
        "1st: reminder · ${ordinal(c.prominentFrom)}: prominent · ${ordinal(c.distractionFreeFrom)}+: distraction-free$wait"
    }
}

internal fun ordinal(n: Int): String = when {
    n % 100 in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}

internal fun formatDuration(minutes: Long): String = when {
    minutes % 60 == 0L -> "${minutes / 60} hour${if (minutes == 60L) "" else "s"}"
    minutes > 60 -> "${minutes / 60}h ${minutes % 60}m"
    else -> "$minutes minute${if (minutes == 1L) "" else "s"}"
}
