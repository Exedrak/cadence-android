package dev.exedrak.cadence.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.alerts.AlertScheduler
import dev.exedrak.cadence.core.scheduling.receiver.AlertAlarmReceiver
import java.time.Instant
import javax.inject.Inject

/**
 * Schedules the single reminder wake-up with [AlarmManager].
 *
 * The alarm is exact when the user allows exact alarms, and inexact otherwise: the reminder may then arrive a few
 * minutes late, but it still arrives. Both kinds are allowed to fire in Doze.
 */
internal class AndroidAlertScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : AlertScheduler {
        private val alarmManager: AlarmManager = checkNotNull(context.getSystemService())

        override fun scheduleAt(at: Instant) {
            val triggerAt = at.toEpochMilli()
            val operation = wakeUpIntent()
            if (alarmManager.canUseExactAlarms()) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
                    return
                } catch (_: SecurityException) {
                    // The permission was revoked between the check and the call; fall back to an inexact alarm.
                }
            }
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        }

        override fun cancel() {
            alarmManager.cancel(wakeUpIntent())
        }

        private fun wakeUpIntent(): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, AlertAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }

/** Exact alarms need no permission before Android 12; from then on the user can grant or revoke them. */
internal fun AlarmManager.canUseExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()
