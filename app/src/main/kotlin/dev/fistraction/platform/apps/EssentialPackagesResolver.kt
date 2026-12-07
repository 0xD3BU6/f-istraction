package dev.fistraction.platform.apps

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import android.os.Build
import dev.fistraction.core.apps.EssentialPackages

/**
 * Resolves the packages that must stay reachable: the home screen, phone and emergency
 * calling, system settings, the keyboard, the default SMS app (used for verification
 * codes and emergency alerts) and System UI.
 *
 * Resolution is done fresh on each call so that changing a default app (for example a
 * new launcher) takes effect immediately.
 */
class EssentialPackagesResolver(private val context: Context) {

    fun resolve(): EssentialPackages {
        val pm = context.packageManager

        val launchers = pm.queryIntentActivitiesCompat(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
            .mapTo(mutableSetOf()) { it.activityInfo.packageName }

        val phone = buildSet {
            addAll(FIXED_PHONE_PACKAGES)
            val telecom = context.getSystemService(TelecomManager::class.java)
            telecom?.defaultDialerPackage?.let(::add)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) telecom?.systemDialerPackage?.let(::add)
            pm.queryIntentActivitiesCompat(Intent(Intent.ACTION_DIAL)).forEach { add(it.activityInfo.packageName) }
        }

        val settings = buildSet {
            add("com.android.settings")
            pm.queryIntentActivitiesCompat(Intent(Settings.ACTION_SETTINGS)).forEach { add(it.activityInfo.packageName) }
        }

        val keyboards = context.getSystemService(InputMethodManager::class.java)
            ?.enabledInputMethodList
            ?.mapTo(mutableSetOf()) { it.packageName }
            .orEmpty()

        val messaging = setOfNotNull(Telephony.Sms.getDefaultSmsPackage(context))

        return EssentialPackages(
            ownPackage = context.packageName,
            launchers = launchers,
            phone = phone,
            settings = settings,
            keyboards = keyboards,
            messaging = messaging,
            systemUi = setOf("com.android.systemui"),
        )
    }

    private companion object {
        val FIXED_PHONE_PACKAGES = setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.dialer",
            "com.android.dialer",
        )
    }
}
