package dev.fistraction.platform.monitor

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import dev.fistraction.MainActivity
import dev.fistraction.R
import dev.fistraction.appContainer
import dev.fistraction.core.apps.AppRule
import dev.fistraction.core.apps.EssentialPackages
import dev.fistraction.core.apps.ExemptionPolicy
import dev.fistraction.core.attempts.AttemptTracker
import dev.fistraction.core.attempts.EscalationConfig
import dev.fistraction.core.enforce.Decision
import dev.fistraction.core.enforce.EnforcementEngine
import dev.fistraction.core.session.FocusSession
import dev.fistraction.platform.apps.EssentialPackagesResolver
import dev.fistraction.platform.block.OverlayHost
import dev.fistraction.ui.block.BlockScreen
import dev.fistraction.ui.formatClockTime
import dev.fistraction.ui.theme.FistractionTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant

/**
 * Application Monitor + enforcement host. Receives only TYPE_WINDOW_STATE_CHANGED events
 * (see res/xml/accessibility_service_config.xml) and reads only the package name of the
 * window that came to the front. It never reads screen content.
 *
 * All state below is confined to the main thread.
 */
class EnforcementService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlay: OverlayHost
    private lateinit var resolver: EssentialPackagesResolver

    private var sessions: List<FocusSession> = emptyList()
    private var essential: EssentialPackages = EssentialPackages(ownPackage = "")
    private var policy: ExemptionPolicy = ExemptionPolicy(essential)
    private var escalation = EscalationConfig()
    private val attempts = AttemptTracker()

    /** Last app that came to the front, so a session started while it is open still applies. */
    private var lastForeground: String? = null
    private var expiryJob: Job? = null
    private var foregroundShown = false

    /** When the current overlay was shown. Used to ignore the HOME action's own window churn. */
    private var overlayShownAtMs = 0L

    override fun onServiceConnected() {
        runningState.value = true
        overlay = OverlayHost(this)
        resolver = EssentialPackagesResolver(this)
        essential = EssentialPackages(ownPackage = packageName)
        createChannel()
        val c = appContainer
        scope.launch {
            combine(
                c.sessionManager.observeCandidates(),
                c.appRules.observeRules(),
                c.escalationSettings.config,
            ) { s, r, e -> Triple(s, r, e) }
                .collect { (s, rules, config) ->
                    // Re-resolved on every change, e.g. after the user switched launcher.
                    essential = withContext(Dispatchers.IO) { resolver.resolve() }
                    policy = ExemptionPolicy(essential, rules.filterValues { it == AppRule.EXEMPT }.keys)
                    escalation = config
                    sessions = s
                    val ids = s.mapTo(mutableSetOf()) { it.id }
                    attempts.retainSessions(ids)
                    attempts.seed(withContext(Dispatchers.IO) { c.attempts.forSessions(ids) })
                    onSessionsChanged()
                    // Re-check the app already in front; no window event fires for it.
                    lastForeground?.let(::evaluate)
                }
        }
        // Coverage: proof the blocker is running. One row per connection, extended every minute
        // while this process lives. Anti-distraction time only counts covered minutes.
        scope.launch(Dispatchers.IO) {
            val id = c.coverage.open(Instant.now())
            while (true) {
                delay(60_000)
                c.coverage.extend(id, Instant.now())
            }
        }
        // Keep upcoming occurrences of recurring schedules materialised as sessions.
        scope.launch(Dispatchers.IO) {
            while (true) {
                runCatching { c.scheduleManager.materialize() }.onFailure { Log.w(TAG, "materialize failed", it) }
                delay(30 * 60_000L)
            }
        }
        Log.i(TAG, "connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (!isTransient(pkg)) lastForeground = pkg
        evaluate(pkg)
    }

    private fun evaluate(pkg: String) {
        val now = Instant.now()
        when (val decision = EnforcementEngine.decide(pkg, now, sessions, policy)) {
            is Decision.Block -> block(decision, now)
            Decision.Allow -> maybeHide(pkg)
        }
    }

    /**
     * Decides whether an allowed app in the foreground should dismiss the block screen.
     *
     * The block screen is meant to sit on top of the home screen, so launchers, System UI
     * and the keyboard never dismiss it. A phone/emergency call always dismisses it at once
     * so it can never cover a call. For any other app we wait out a short grace period,
     * because pressing HOME (which we do right after blocking) makes the launcher and, on some
     * OEMs, side-panels like MIUI's "-1 screen" briefly come to the front; those must not be
     * mistaken for the user deliberately opening another app.
     */
    private fun maybeHide(pkg: String) {
        if (!overlay.isShowing) return
        val isCall = pkg in essential.phone
        val withinGrace = System.currentTimeMillis() - overlayShownAtMs < OVERLAY_GRACE_MS
        if (isTransient(pkg)) return
        if (!isCall && withinGrace) return
        Log.i(TAG, "hiding block screen: $pkg came to the front")
        overlay.hide()
    }

    private fun block(decision: Decision.Block, now: Instant) {
        val outcome = attempts.record(decision.session.id, decision.packageName, now)
        if (outcome.counted) {
            val c = appContainer
            scope.launch(Dispatchers.IO) {
                c.attempts.upsert(outcome.record)
                c.activity.recordAttempt(decision.session.id, decision.packageName, now)
            }
        }
        val attempt = outcome.record.count
        val config = decision.session.mode.escalation(escalation)
        val level = config.levelFor(attempt)
        Log.i(TAG, "blocking ${decision.packageName}: attempt $attempt, $level")
        val label = appLabel(decision.packageName)
        val wait = config.normalized().waitSeconds
        overlayShownAtMs = System.currentTimeMillis()
        // Cover the content first, then move the blocked app to the background so it stops
        // rendering and playing media.
        overlay.show {
            FistractionTheme {
                BlockScreen(
                    packageName = decision.packageName,
                    appLabel = label,
                    endsAt = decision.session.endsAt,
                    attempt = attempt,
                    level = level,
                    waitSeconds = wait,
                    onGoHome = {
                        overlay.hide()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    },
                )
            }
        }
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /**
     * While a session is active the service runs in the foreground with an ongoing
     * notification. That tells the user enforcement is live and raises the process's
     * priority, which makes OEM background killers less likely to stop it.
     */
    private fun onSessionsChanged() {
        val now = Instant.now()
        val active = sessions.filter { it.isActive(now) }.maxByOrNull { it.endsAt }
        expiryJob?.cancel()
        if (active == null) {
            if (foregroundShown) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                foregroundShown = false
            }
            // Wake up when the next scheduled session begins, so it applies to the app already open.
            val next = sessions.filter { it.isUpcoming(now) }.minByOrNull { it.startedAt } ?: return
            expiryJob = scope.launch {
                delay(Duration.between(now, next.startedAt).toMillis().coerceAtLeast(0) + 500)
                onSessionsChanged()
                lastForeground?.let(::evaluate)
            }
            return
        }
        val notification = sessionNotification(active)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundShown = true
        } catch (e: RuntimeException) {
            // Enforcement does not depend on this; only the notification and priority boost are lost.
            Log.w(TAG, "could not enter foreground", e)
        }
        // Re-run at expiry to drop the notification and pick up any overlapping session.
        expiryJob = scope.launch {
            delay(Duration.between(now, active.endsAt).toMillis().coerceAtLeast(0) + 500)
            onSessionsChanged()
            if (sessions.none { it.isActive(Instant.now()) } && overlay.isShowing) overlay.hide()
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Focus session", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while a blocking session is active"
                setShowBadge(false)
            },
        )
    }

    private fun sessionNotification(session: FocusSession): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = session.packages.size
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Focusing until ${formatClockTime(session.endsAt)}")
            .setContentText("$n app${if (n == 1) "" else "s"} blocked")
            .setWhen(session.endsAt.toEpochMilli())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    /** Windows that may appear while the block screen is up without meaning "user switched app". */
    private fun isTransient(pkg: String): Boolean =
        pkg in essential.launchers ||
            pkg in essential.systemUi ||
            pkg in essential.keyboards ||
            // Launcher side-panels / "-1 screen" and recents, which are part of the home experience
            // (e.g. MIUI com.mi.android.globalminusscreen, Google com.google.android.apps.nexuslauncher).
            pkg.contains("minusscreen") ||
            pkg.endsWith(".recents") ||
            pkg.contains("launcher")

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        pkg
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        Log.i(TAG, "destroyed")
        runningState.value = false
        if (::overlay.isInitialized) overlay.hide()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FistractionEnforce"
        private const val CHANNEL_ID = "focus_session"
        private const val NOTIFICATION_ID = 1

        /** Grace window after showing the overlay, long enough to cover the HOME action's churn. */
        private const val OVERLAY_GRACE_MS = 2_500L

        fun componentName(context: Context) = ComponentName(context, EnforcementService::class.java)

        /**
         * True only while the system has actually bound this service in this process. The
         * Settings flag alone is not enough: on some OEM builds (seen on MIUI / Android 10) the
         * service stays "enabled" but is never rebound after the app process is killed.
         */
        private val runningState = MutableStateFlow(false)

        /** Blocker status as the user should see it. */
        fun observeStatus(context: Context): Flow<EnforcementStatus> =
            combine(observeSetting(context), runningState) { enabled, running ->
                when {
                    !enabled -> EnforcementStatus.OFF
                    running -> EnforcementStatus.ON
                    else -> EnforcementStatus.NOT_RUNNING
                }
            }.distinctUntilChanged()

        /** True only when blocking actually works right now. */
        fun observeEnabled(context: Context): Flow<Boolean> =
            observeStatus(context).map { it == EnforcementStatus.ON }.distinctUntilChanged()

        /** Emits the Settings flag now and whenever the system's enabled-services setting changes. */
        private fun observeSetting(context: Context): Flow<Boolean> = callbackFlow {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    trySend(isEnabled(context))
                }
            }
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
                false,
                observer,
            )
            trySend(isEnabled(context))
            awaitClose { context.contentResolver.unregisterContentObserver(observer) }
        }.distinctUntilChanged()

        /** Whether the user has the service switched on in Accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val me = componentName(context)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}

enum class EnforcementStatus { ON, OFF, NOT_RUNNING }
