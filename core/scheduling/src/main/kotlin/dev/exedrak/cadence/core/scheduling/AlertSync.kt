package dev.exedrak.cadence.core.scheduling

import android.content.Context
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.alerts.ReconcileAlerts
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.scheduling.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Keeps the scheduled reminder in step with the stored activities while the process is alive. */
@Singleton
public class AlertSync
    @Inject
    internal constructor(
        @param:ApplicationContext private val context: Context,
        private val activities: ActivityRepository,
        private val reconcileAlerts: ReconcileAlerts,
        @param:ApplicationScope private val scope: CoroutineScope,
    ) {
        private var started = false

        /**
         * Call once from `Application.onCreate`.
         *
         * - Creates the notification channel.
         * - Registers the periodic safety check.
         * - Reconciles on start, which also restores the alarm after a force stop.
         * - Reconciles after every change to the activities, without showing reminders that are already past.
         */
        public fun start() {
            if (started) return
            started = true
            AndroidReminderNotifier.ensureChannel(context)
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReconcileAlertsWorker>(PERIODIC_INTERVAL_HOURS, TimeUnit.HOURS).build(),
            )
            scope.launch {
                activities.observeAll().distinctUntilChanged().withIndex().collect { (index, _) ->
                    reconcileSafely(deliverDue = index == 0)
                }
            }
        }

        private suspend fun reconcileSafely(deliverDue: Boolean) {
            try {
                reconcileAlerts(deliverDue)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep observing: the next change, alarm or periodic check will try again.
                Log.e(TAG, "Could not reconcile reminders", e)
            }
        }

        private companion object {
            const val TAG = "AlertSync"
            const val PERIODIC_WORK_NAME = "reconcile-alerts"
            const val PERIODIC_INTERVAL_HOURS = 6L
        }
    }
