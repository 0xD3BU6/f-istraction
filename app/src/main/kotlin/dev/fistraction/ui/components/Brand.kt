package dev.fistraction.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.fistraction.ui.theme.Palette

/** The f-istraction mark: a glowing ring with a bar through it. */
@Composable
fun BrandMark(size: Dp = 28.dp, glow: Boolean = true) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        if (glow) {
            drawCircle(
                Brush.radialGradient(listOf(Palette.Glow.copy(alpha = 0.45f), Color.Transparent), radius = r),
                radius = r,
            )
        }
        val stroke = r * 0.16f
        drawCircle(
            brush = Brush.linearGradient(listOf(Palette.VioletSoft, Palette.Violet)),
            radius = r * 0.62f,
            style = Stroke(width = stroke),
        )
        val barH = stroke
        drawRoundRect(
            color = Palette.VioletSoft,
            topLeft = Offset(center.x - r * 0.36f, center.y - barH / 2),
            size = Size(r * 0.72f, barH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2),
        )
    }
}

/** Large glowing ring drawn behind an app icon on the block screen. */
@Composable
fun GlowRing(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(
            Brush.radialGradient(listOf(Palette.Glow.copy(alpha = 0.35f), Color.Transparent), radius = r),
            radius = r,
        )
        drawCircle(
            brush = Brush.sweepGradient(listOf(Palette.Violet, Palette.VioletSoft, Palette.VioletDeep, Palette.Violet)),
            radius = r * 0.62f,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

/**
 * Prominent disclosure required (Play policy) before sending the user to Accessibility
 * settings. Separate from any other disclosure and requires an explicit tap.
 */
@Composable
fun AccessibilityDisclosureDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.SurfaceHigh,
        title = { Text("Allow f-istraction to detect app launches") },
        text = {
            Text(
                "f-istraction uses Android's Accessibility API to see which app comes to the " +
                    "front, so it can cover apps you chose to block during a focus session.\n\n" +
                    "• It only reads the app's package name, never what is on screen or what you type.\n" +
                    "• This stays on your device. f-istraction has no internet access.\n" +
                    "• You can turn it off any time in Settings → Accessibility.\n\n" +
                    "On the next screen, find \"f-istraction app blocker\" and switch it on. If Android " +
                    "says the setting is restricted, open App info for f-istraction, tap ⋮ and choose " +
                    "\"Allow restricted settings\" first.",
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }) { Text("I agree, continue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}
