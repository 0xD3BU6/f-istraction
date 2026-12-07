package dev.fistraction.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.fistraction.appContainer
import dev.fistraction.core.apps.ProtectionReason
import dev.fistraction.ui.theme.Palette

@Composable
fun AppIcon(packageName: String, size: Dp = 40.dp) {
    val cache = LocalContext.current.appContainer.iconCache
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon: ImageBitmap? by produceState(cache.peek(packageName), packageName) {
        value = cache.load(packageName, sizePx)
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f)),
        )
    } else {
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f))
                .background(Palette.SurfaceHigher),
        )
    }
}

@Composable
fun AppRow(
    packageName: String,
    label: String,
    supporting: String?,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supportingColor: Color = Palette.TextMuted,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Switch, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(packageName, size = 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = Palette.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = supportingColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

fun ProtectionReason.describe(): String = when (this) {
    ProtectionReason.THIS_APP -> "This app"
    ProtectionReason.LAUNCHER -> "Home screen · always allowed"
    ProtectionReason.PHONE -> "Phone & emergency · always allowed"
    ProtectionReason.SETTINGS -> "System settings · always allowed"
    ProtectionReason.KEYBOARD -> "Keyboard · always allowed"
    ProtectionReason.MESSAGING -> "Default SMS app · always allowed"
    ProtectionReason.SYSTEM_UI -> "System · always allowed"
    ProtectionReason.USER_EXEMPT -> "Exempt · change in Settings"
}
