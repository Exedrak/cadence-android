package dev.exedrak.cadence.core.scheduling

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** What the system currently allows, as far as reminders are concerned. */
public data class ReminderReadiness(
    /** Notifications can be shown (runtime permission on Android 13+, and not turned off for the app). */
    val notificationsAllowed: Boolean,
    /** Reminders fire at the exact minute. When `false` they still fire, a few minutes late at worst. */
    val exactAlarmsAllowed: Boolean,
    /** The app is exempt from battery optimization, which some manufacturers use to delay or drop alarms. */
    val batteryUnrestricted: Boolean,
)

/** Reads the reminder-related system settings and builds intents to the screens where the user can change them. */
public interface ReminderSettings {
    public fun readiness(): ReminderReadiness

    /** The system screen to allow exact alarms, or `null` before Android 12, where they are always allowed. */
    public fun exactAlarmSettingsIntent(): Intent?

    /** The app's notification settings. */
    public fun notificationSettingsIntent(): Intent

    /**
     * The system list of battery optimization exemptions. The app opens the list instead of asking for an exemption
     * directly, so it does not need the restricted `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission.
     */
    public fun batterySettingsIntent(): Intent

    /** Whether the user chose to stop seeing the battery tip. */
    public fun isBatteryTipDismissed(): Boolean

    public fun dismissBatteryTip()
}

internal class AndroidReminderSettings
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ReminderSettings {
        override fun readiness(): ReminderReadiness {
            val permissionGranted =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            return ReminderReadiness(
                notificationsAllowed =
                    permissionGranted && NotificationManagerCompat.from(context).areNotificationsEnabled(),
                exactAlarmsAllowed = checkNotNull(context.getSystemService<AlarmManager>()).canUseExactAlarms(),
                batteryUnrestricted =
                    checkNotNull(
                        context.getSystemService<PowerManager>(),
                    ).isIgnoringBatteryOptimizations(context.packageName),
            )
        }

        override fun exactAlarmSettingsIntent(): Intent? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
            } else {
                null
            }

        override fun notificationSettingsIntent(): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

        override fun batterySettingsIntent(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

        private val preferences by lazy { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) }

        override fun isBatteryTipDismissed(): Boolean = preferences.getBoolean(KEY_BATTERY_TIP_DISMISSED, false)

        override fun dismissBatteryTip() {
            preferences.edit { putBoolean(KEY_BATTERY_TIP_DISMISSED, true) }
        }

        private companion object {
            const val FILE_NAME = "reminder_settings"
            const val KEY_BATTERY_TIP_DISMISSED = "battery_tip_dismissed"
        }
    }
