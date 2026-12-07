package dev.fistraction.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.fistraction.core.attempts.EscalationConfig
import dev.fistraction.core.attempts.EscalationSettings
import dev.fistraction.ui.components.Eyebrow
import dev.fistraction.ui.components.FCard
import dev.fistraction.ui.theme.Palette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val settings: EscalationSettings) : ViewModel() {
    val escalation: StateFlow<EscalationConfig> =
        settings.config.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EscalationConfig())

    fun update(transform: (EscalationConfig) -> EscalationConfig) {
        viewModelScope.launch { settings.update(transform) }
    }
}

@Composable
internal fun Group(title: String, content: @Composable () -> Unit) {
    Column {
        Eyebrow(title, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        FCard(contentPadding = 10.dp) { content() }
    }
}

@Composable
internal fun VioletSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)? = null) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Palette.Violet,
            checkedBorderColor = Palette.Violet,
            uncheckedThumbColor = Palette.TextFaint,
            uncheckedTrackColor = Palette.Surface,
            uncheckedBorderColor = Palette.OutlineStrong,
        ),
    )
}

@Composable
internal fun Stepper(
    title: String,
    value: Int,
    range: IntRange,
    format: (Int) -> String,
    onChange: (Int) -> Unit,
    step: Int = 1,
    indent: Boolean = true,
) {
    Row(Modifier.padding(start = if (indent) 58.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted, modifier = Modifier.weight(1f))
        IconButton(onClick = { onChange((value - step).coerceAtLeast(range.first)) }, enabled = value > range.first) {
            Icon(Icons.Outlined.Remove, "Decrease", tint = if (value > range.first) Palette.VioletSoft else Palette.TextFaint)
        }
        Text(format(value), style = MaterialTheme.typography.titleMedium, color = Palette.Text, modifier = Modifier.width(56.dp), textAlign = TextAlign.Center)
        IconButton(onClick = { onChange((value + step).coerceAtMost(range.last)) }, enabled = value < range.last) {
            Icon(Icons.Outlined.Add, "Increase", tint = if (value < range.last) Palette.VioletSoft else Palette.TextFaint)
        }
    }
}
