package dev.fistraction.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fistraction.ui.theme.Palette

/** User preference: skip non-essential animation. */
val LocalReduceMotion = compositionLocalOf { false }

@Composable
fun animatedFraction(target: Float): Float {
    val reduce = LocalReduceMotion.current
    val v by animateFloatAsState(target.coerceIn(0f, 1f), tween(if (reduce) 0 else 700), label = "fraction")
    return v
}

/** Rounded gradient progress bar, used for XP, goals and quests. */
@Composable
fun FProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 8.dp, brush: Brush = Palette.PrimaryGradient) {
    val f = animatedFraction(fraction)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(Palette.SurfaceHigher),
    ) {
        if (f > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(brush),
            )
        }
    }
}

/** Circular progress ring with content in the middle. */
@Composable
fun ProgressRing(fraction: Float, size: Dp, stroke: Dp = 10.dp, content: @Composable () -> Unit) {
    val f = animatedFraction(fraction)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            drawCircle(
                Brush.radialGradient(listOf(Palette.Glow.copy(alpha = 0.22f), Color.Transparent)),
                radius = this.size.minDimension / 2,
            )
            drawArc(Palette.SurfaceHigher, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(
                Brush.sweepGradient(listOf(Palette.VioletDeep, Palette.Violet, Palette.VioletSoft, Palette.VioletDeep)),
                -90f, 360f * f, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

/** Small metric tile: label, big value, caption. */
@Composable
fun MetricTile(
    label: String,
    value: String,
    caption: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    valueColor: Color = Palette.Text,
) {
    FCard(modifier, onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = Palette.VioletSoft, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Eyebrow(label)
        }
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor, maxLines = 1)
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint, maxLines = 1)
        }
    }
}

/** Circular avatar: the brand emblem with the user's initial. Original artwork, no third-party characters. */
@Composable
fun HunterAvatar(name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A1F7A), Palette.Surface)))
            .border(1.5.dp, Brush.sweepGradient(listOf(Palette.Violet, Palette.VioletSoft, Palette.VioletDeep, Palette.Violet)), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "H",
            color = Palette.Text,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.42f).sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Compact pill, e.g. "+200 XP" or "Completed". */
@Composable
fun Pill(text: String, color: Color = Palette.VioletSoft, background: Color = Palette.SurfaceHigher) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Placeholder for screens with nothing to show yet. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconTile(icon, size = 52.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Text, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.TextMuted, textAlign = TextAlign.Center)
    }
}
