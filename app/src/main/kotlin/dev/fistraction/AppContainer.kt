package dev.fistraction

import android.content.Context
import dev.fistraction.core.apps.AppRuleRepository
import dev.fistraction.core.apps.AppSelection
import dev.fistraction.core.apps.InstalledApp
import dev.fistraction.core.session.ScheduleManager
import dev.fistraction.core.session.SessionManager
import dev.fistraction.data.ActivityStore
import dev.fistraction.data.CoverageRecorder
import dev.fistraction.data.PrefsEscalationSettings
import dev.fistraction.data.ProgressRepository
import dev.fistraction.data.RewardStore
import dev.fistraction.data.RoomAppRuleRepository
import dev.fistraction.data.RoomAttemptRepository
import dev.fistraction.data.RoomScheduleRepository
import dev.fistraction.data.RoomSessionRepository
import dev.fistraction.data.UserPrefsStore
import dev.fistraction.data.db.FistractionDatabase
import dev.fistraction.platform.apps.AppIconCache
import dev.fistraction.platform.apps.EssentialPackagesResolver
import dev.fistraction.platform.apps.InstalledAppsSource
import dev.fistraction.platform.usage.UsageAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import java.time.Instant

/** Manual dependency wiring. Small enough that a DI framework would add more than it saves. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database = FistractionDatabase.build(appContext)
    private val essentialResolver = EssentialPackagesResolver(appContext)

    val installedApps: SharedFlow<List<InstalledApp>> = InstalledAppsSource(appContext)
        .observe()
        // Loaded once per process and kept fresh by package broadcasts; loading ~100 labels is slow.
        .shareIn(appScope, SharingStarted.Lazily, replay = 1)

    val appRules: AppRuleRepository = RoomAppRuleRepository(database.appRuleDao())

    val appSelection = AppSelection(
        repository = appRules,
        essentialPackages = { withContext(Dispatchers.IO) { essentialResolver.resolve() } },
    )

    private val sessionRepository = RoomSessionRepository(database.sessionDao())

    val sessionManager = SessionManager(sessionRepository, Instant::now)

    val scheduleManager = ScheduleManager(RoomScheduleRepository(database.scheduleDao()), sessionRepository, Instant::now)

    val attempts = RoomAttemptRepository(database.attemptDao())

    val escalationSettings = PrefsEscalationSettings(appContext)

    val userPrefs = UserPrefsStore(appContext)

    val coverage = CoverageRecorder(database.coverageDao())

    val activity = ActivityStore(database.sessionDao(), database.coverageDao(), database.attemptEventDao())

    val progress = ProgressRepository(activity, RewardStore(database.progressDao()), userPrefs, appScope)

    val usage = UsageAccess(appContext)

    val iconCache = AppIconCache(appContext)
}
