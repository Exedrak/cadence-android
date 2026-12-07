package dev.exedrak.cadence.core.scheduling.receiver

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.exedrak.cadence.core.domain.alerts.ReconcileAlerts
import dev.exedrak.cadence.core.scheduling.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject

/**
 * Restores reminders after events that clear or invalidate the pending alarm: a reboot, an app update, a clock or
 * time-zone change, and the user granting exact alarms (so the next alarm becomes exact).
 */
@AndroidEntryPoint
internal class SystemEventsReceiver : BroadcastReceiver() {
    @Inject lateinit var reconcileAlerts: ReconcileAlerts

    @Inject @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action !in HANDLED_ACTIONS) return
        launchAsync(scope) { reconcileAlerts() }
    }

    private companion object {
        // The exact-alarm action is a plain string, so reading it on older versions is safe; it is just never sent.
        @SuppressLint("InlinedApi")
        val HANDLED_ACTIONS =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            )
    }
}
