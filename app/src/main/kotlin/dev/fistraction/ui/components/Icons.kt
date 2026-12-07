package dev.fistraction.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object FIcons {
    /** Two crossed swords, line style to match the outlined Material icons. */
    val Swords: ImageVector by lazy {
        ImageVector.Builder("Swords", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                poly(14.5f to 17.5f, 3f to 6f, 3f to 3f, 6f to 3f, 17.5f to 14.5f)
                line(13f, 19f, 19f, 13f)
                line(16f, 16f, 20f, 20f)
                line(19f, 21f, 21f, 19f)
                poly(14.5f to 6.5f, 18f to 3f, 21f to 3f, 21f to 6f, 17.5f to 9.5f)
                line(5f, 14f, 9f, 18f)
                line(7f, 17f, 4f, 20f)
                line(3f, 19f, 5f, 21f)
            }
        }.build()
    }

    private fun PathBuilder.poly(vararg pts: Pair<Float, Float>) {
        moveTo(pts[0].first, pts[0].second)
        pts.drop(1).forEach { lineTo(it.first, it.second) }
    }

    private fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1)
        lineTo(x2, y2)
    }

    /** Icon keys used by quest and achievement content. */
    fun forKey(key: String): ImageVector = when (key) {
        "shield" -> Icons.Outlined.Shield
        "sun" -> Icons.Outlined.WbSunny
        "brain" -> Icons.Outlined.Psychology
        "flag" -> Icons.Outlined.Flag
        "hand" -> Icons.Outlined.PanTool
        "flame" -> Icons.Outlined.LocalFireDepartment
        "leaf" -> Icons.Outlined.Spa
        "target" -> Icons.Outlined.TrackChanges
        "run" -> Icons.Outlined.Speed
        "moon" -> Icons.Outlined.DarkMode
        "road" -> Icons.Outlined.Insights
        "bolt" -> Icons.Outlined.Bolt
        "trophy" -> Icons.Outlined.EmojiEvents
        "eye" -> Icons.Outlined.Visibility
        "crown" -> Icons.Outlined.WorkspacePremium
        else -> Icons.Outlined.Flag
    }
}
