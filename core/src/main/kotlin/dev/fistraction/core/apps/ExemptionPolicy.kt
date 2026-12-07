package dev.fistraction.core.apps

/**
 * Decides whether a package may be blocked. Essential packages always win over the
 * user's block list, so a stale or mistaken rule can never lock the user out of the
 * phone, settings, keyboard or this app.
 */
class ExemptionPolicy(
    private val essential: EssentialPackages,
    private val userExempt: Set<String> = emptySet(),
) {
    fun protectionReason(packageName: String): ProtectionReason? = when (packageName) {
        essential.ownPackage -> ProtectionReason.THIS_APP
        in essential.phone -> ProtectionReason.PHONE
        in essential.launchers -> ProtectionReason.LAUNCHER
        in essential.settings -> ProtectionReason.SETTINGS
        in essential.keyboards -> ProtectionReason.KEYBOARD
        in essential.systemUi -> ProtectionReason.SYSTEM_UI
        in essential.messaging -> ProtectionReason.MESSAGING
        in userExempt -> ProtectionReason.USER_EXEMPT
        else -> null
    }

    fun canBlock(packageName: String): Boolean = protectionReason(packageName) == null

    /** True for packages protected by the system list, which the user cannot override. */
    fun isEssential(packageName: String): Boolean {
        val reason = protectionReason(packageName)
        return reason != null && reason != ProtectionReason.USER_EXEMPT
    }
}
