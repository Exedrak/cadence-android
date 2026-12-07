package dev.exedrak.cadence.core.scheduling.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.exedrak.cadence.core.domain.alerts.ReconcileAlerts
import dev.exedrak.cadence.core.scheduling.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject

/** The scheduled wake-up: shows the reminders that are due and schedules the next one. */
@AndroidEntryPoint
internal class AlertAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var reconcileAlerts: ReconcileAlerts

    @Inject @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        launchAsync(scope) { reconcileAlerts() }
    }
}
