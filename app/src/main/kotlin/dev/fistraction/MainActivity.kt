package dev.fistraction

import android.graphics.Color
import android.os.Bundle
import kotlinx.coroutines.launch
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.fistraction.ui.FistractionNavHost
import dev.fistraction.ui.theme.FistractionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Always-dark UI: light system-bar icons regardless of the system theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            FistractionTheme {
                FistractionNavHost(appContainer)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as FistractionApp).healIfSessionActive()
        appContainer.appScope.launch { runCatching { appContainer.scheduleManager.materialize() } }
    }
}
