package dev.fistraction.core.apps

/** A launchable application installed on the device. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
)

/** What the user has decided about a single app. Absence of a rule means "allowed, not selected". */
enum class AppRule {
    /** Selected as distracting. Included in blocking sessions by default. */
    BLOCKED,

    /** Explicitly exempted by the user. Can never be blocked while exempt. */
    EXEMPT,
}

/** Why an app cannot be blocked. */
enum class ProtectionReason {
    THIS_APP,
    LAUNCHER,
    PHONE,
    SETTINGS,
    KEYBOARD,
    MESSAGING,
    SYSTEM_UI,
    USER_EXEMPT,
}

/**
 * Packages the device needs to stay usable and safe. Resolved by the platform layer
 * (default launcher, dialer, keyboard and so on) and passed in so the policy stays testable.
 */
data class EssentialPackages(
    val ownPackage: String,
    val launchers: Set<String> = emptySet(),
    val phone: Set<String> = emptySet(),
    val settings: Set<String> = emptySet(),
    val keyboards: Set<String> = emptySet(),
    val messaging: Set<String> = emptySet(),
    val systemUi: Set<String> = emptySet(),
)

/** The effective state of an app as shown to the user. */
sealed interface AppStatus {
    data object Allowed : AppStatus
    data object Blocked : AppStatus
    data class Protected(val reason: ProtectionReason) : AppStatus
}

data class AppEntry(
    val app: InstalledApp,
    val status: AppStatus,
)
