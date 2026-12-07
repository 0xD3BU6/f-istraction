package dev.fistraction.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Fixed dark palette: deep navy surfaces with a violet accent. */
object Palette {
    val Background = Color(0xFF070914)
    val Surface = Color(0xFF0D1224)
    val SurfaceHigh = Color(0xFF131A30)
    val SurfaceHigher = Color(0xFF1A2240)
    val Outline = Color(0xFF1F2848)
    val OutlineStrong = Color(0xFF35406E)
    val Violet = Color(0xFF8154FF)
    val VioletDeep = Color(0xFF6A3BF2)
    val VioletSoft = Color(0xFFB9A4FF)
    val Blue = Color(0xFF4169F5)
    val Glow = Color(0xFF8154FF)
    val Text = Color(0xFFF5F5FA)
    val TextMuted = Color(0xFF929CB7)
    val TextFaint = Color(0xFF5E6788)
    val Success = Color(0xFF42C99A)
    val Warning = Color(0xFFF1B95B)
    val Danger = Color(0xFFFF6B81)
    val DangerContainer = Color(0xFF3A1626)

    val PrimaryGradient = Brush.horizontalGradient(listOf(VioletDeep, Violet))
    val VioletBlue = Brush.horizontalGradient(listOf(Violet, Blue))
}

private val Colors = darkColorScheme(
    primary = Palette.Violet,
    onPrimary = Color.White,
    primaryContainer = Palette.SurfaceHigher,
    onPrimaryContainer = Palette.Text,
    secondary = Palette.VioletSoft,
    onSecondary = Palette.Background,
    secondaryContainer = Palette.SurfaceHigher,
    onSecondaryContainer = Palette.Text,
    background = Palette.Background,
    onBackground = Palette.Text,
    surface = Palette.Background,
    onSurface = Palette.Text,
    surfaceVariant = Palette.SurfaceHigh,
    onSurfaceVariant = Palette.TextMuted,
    surfaceContainerLowest = Palette.Background,
    surfaceContainerLow = Palette.Surface,
    surfaceContainer = Palette.Surface,
    surfaceContainerHigh = Palette.SurfaceHigh,
    surfaceContainerHighest = Palette.SurfaceHigher,
    outline = Palette.OutlineStrong,
    outlineVariant = Palette.Outline,
    error = Palette.Danger,
    onError = Color.White,
    errorContainer = Palette.DangerContainer,
    onErrorContainer = Palette.Danger,
)

private val Base = Typography()
private val Type = Typography(
    displayLarge = Base.displayLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    displayMedium = Base.displayMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
)

@Composable
fun FistractionTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
