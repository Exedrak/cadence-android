package dev.exedrak.cadence.core.scheduling

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.exedrak.cadence.core.domain.alerts.ReconcileAlerts

/**
 * Periodic safety net: re-runs reconciliation in case an alarm was lost (for example after a force stop, which
 * clears alarms without any broadcast, or on devices that kill background work aggressively).
 *
 * It reaches the graph through an entry point, so WorkManager can keep its default worker factory.
 */
internal class ReconcileAlertsWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        EntryPointAccessors.fromApplication<WorkerEntryPoint>(applicationContext).reconcileAlerts()()
        return Result.success()
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface WorkerEntryPoint {
        fun reconcileAlerts(): ReconcileAlerts
    }
}
