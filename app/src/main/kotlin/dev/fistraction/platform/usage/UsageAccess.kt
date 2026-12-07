package dev.fistraction.platform.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant

/**
 * Optional, read-only access to Android's own app-usage records ("Usage access" in Settings).
 * Used only to show how long blocked apps were in the foreground on a day. Nothing leaves the
 * device. Android keeps detailed events for a limited time, so only [RETENTION] is offered.
 */
class UsageAccess(private val context: Context) {

    fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** True if [start] is recent enough for Android to still have the events. */
    fun covers(start: Instant, now: Instant = Instant.now()): Boolean = !start.isBefore(now.minus(RETENTION))

    /**
     * Foreground time per package in [start, end), for [packages] only. Returns null when access
     * is missing or the range is older than Android keeps, so callers show "Not available".
     */
    suspend fun foregroundTime(start: Instant, end: Instant, packages: Set<String>): Map<String, Duration>? =
        withContext(Dispatchers.IO) {
            if (!hasAccess() || !covers(start)) return@withContext null
            val usm = context.getSystemService(UsageStatsManager::class.java) ?: return@withContext null
            val events = usm.queryEvents(start.toEpochMilli(), end.toEpochMilli())
            val openSince = mutableMapOf<String, Long>()
            val totals = mutableMapOf<String, Long>()
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val pkg = e.packageName ?: continue
                if (pkg !in packages) continue
                when (e.eventType) {
                    RESUMED -> openSince.putIfAbsent(pkg, e.timeStamp)
                    PAUSED, STOPPED -> openSince.remove(pkg)?.let { s -> totals[pkg] = (totals[pkg] ?: 0) + (e.timeStamp - s) }
                }
            }
            val endMs = minOf(end.toEpochMilli(), System.currentTimeMillis())
            openSince.forEach { (pkg, s) -> totals[pkg] = (totals[pkg] ?: 0) + (endMs - s).coerceAtLeast(0) }
            packages.associateWith { Duration.ofMillis(totals[it] ?: 0) }
        }

    private companion object {
        val RETENTION: Duration = Duration.ofDays(7)

        @Suppress("DEPRECATION")
        val RESUMED = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) UsageEvents.Event.ACTIVITY_RESUMED else UsageEvents.Event.MOVE_TO_FOREGROUND

        @Suppress("DEPRECATION")
        val PAUSED = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) UsageEvents.Event.ACTIVITY_PAUSED else UsageEvents.Event.MOVE_TO_BACKGROUND

        val STOPPED = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) UsageEvents.Event.ACTIVITY_STOPPED else -1
    }
}
