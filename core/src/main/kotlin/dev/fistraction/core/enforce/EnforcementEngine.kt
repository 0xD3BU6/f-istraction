package dev.fistraction.core.enforce

import dev.fistraction.core.apps.ExemptionPolicy
import dev.fistraction.core.session.FocusSession
import java.time.Instant

sealed interface Decision {
    data object Allow : Decision

    /** [session] is the covering session that ends last, i.e. the one that determines when access returns. */
    data class Block(val packageName: String, val session: FocusSession) : Decision
}

/**
 * Pure decision function: given the app now in the foreground, the time, and the stored
 * sessions, should access be interrupted? Essential and exempt apps always win.
 */
object EnforcementEngine {
    fun decide(
        packageName: String,
        now: Instant,
        sessions: List<FocusSession>,
        policy: ExemptionPolicy,
    ): Decision {
        if (!policy.canBlock(packageName)) return Decision.Allow
        val covering = sessions
            .filter { it.isActive(now) && packageName in it.packages }
            .maxByOrNull { it.endsAt }
            ?: return Decision.Allow
        return Decision.Block(packageName, covering)
    }
}
