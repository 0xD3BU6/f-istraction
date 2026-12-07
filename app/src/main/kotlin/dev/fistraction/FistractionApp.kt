package dev.fistraction

import android.app.Application
import android.content.Context
import dev.fistraction.platform.monitor.SelfHeal
import kotlinx.coroutines.launch

class FistractionApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        healIfSessionActive()
    }

    /**
     * Runs whenever the process starts. Re-enables enforcement only while a session the
     * user started is still running, so turning the service off outside a session sticks.
     */
    fun healIfSessionActive() {
        container.appScope.launch {
            if (container.sessionManager.activeNow().isNotEmpty()) SelfHeal.reenableIfAllowed(this@FistractionApp)
        }
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as FistractionApp).container
