package dev.fistraction.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fistraction.ui.components.BrandMark
import dev.fistraction.ui.components.PrimaryButton
import dev.fistraction.ui.theme.Palette

@Composable
fun WelcomeScreen(onEnter: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF0B0820),
                    0.55f to Color(0xFF1B1250),
                    1f to Palette.Background,
                ),
            ),
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            BrandMark(size = 180.dp)
            Spacer(Modifier.height(24.dp))
            Text("f-istraction", style = MaterialTheme.typography.displaySmall, color = Palette.Text)
            Spacer(Modifier.height(8.dp))
            Text("DISCIPLINE BUILDS FREEDOM.", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 3.sp), color = Palette.VioletSoft)
            Spacer(Modifier.height(20.dp))
            Text(
                "The stronger you get at controlling yourself, the freer you become.",
                style = MaterialTheme.typography.bodyLarge,
                color = Palette.TextMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            PrimaryButton("Enter Your World", onClick = onEnter)
            Spacer(Modifier.height(12.dp))
            Text("Everything stays on this device.", style = MaterialTheme.typography.bodySmall, color = Palette.TextFaint)
        }
    }
}
