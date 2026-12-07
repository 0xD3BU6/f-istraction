package dev.fistraction.platform.monitor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log

/**
 * Optional recovery after the system (or an OEM battery manager) force-stops f-istraction,
 * which makes Android remove the accessibility service from the enabled list.
 *
 * Works only if the user granted WRITE_SECURE_SETTINGS once over adb:
 *   adb shell pm grant dev.fistraction android.permission.WRITE_SECURE_SETTINGS
 * A normal app cannot obtain this permission otherwise. It cannot run while the app is
 * force-stopped, so recovery happens the next time any f-istraction component starts
 * (opening the app, boot).
 */
object SelfHeal {
    private const val TAG = "FistractionSelfHeal"

    fun canWriteSecureSettings(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Re-enables the service if it is off and we are allowed to. Returns true if it changed anything. */
    fun reenableIfAllowed(context: Context): Boolean {
        if (EnforcementService.isEnabled(context) || !canWriteSecureSettings(context)) return false
        return try {
            val resolver = context.contentResolver
            val me = EnforcementService.componentName(context).flattenToString()
            val current = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?.split(':')
                ?.filter { it.isNotBlank() }
                .orEmpty()
            // Keep every other service the user has enabled.
            Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (current + me).joinToString(":"))
            Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            Log.i(TAG, "re-enabled accessibility service")
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "could not re-enable", e)
            false
        }
    }
}
