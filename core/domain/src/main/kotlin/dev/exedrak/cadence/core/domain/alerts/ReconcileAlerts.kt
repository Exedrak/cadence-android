package dev.exedrak.cadence.core.domain.alerts

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Brings reminders up to date: shows the ones that are due, then schedules a single wake-up for the next one.
 *
 * Every trigger runs this same function: the wake-up alarm, a reboot, an app update, a clock or time-zone change,
 * a periodic safety check and any edit to an activity. Because it always recomputes from the stored activities,
 * a missed or stale trigger is corrected by the next one.
 *
 * Calls are serialized, so two triggers at once cannot show the same reminder twice.
 */
@Singleton
public class ReconcileAlerts
    @Inject
    constructor(
        private val activities: ActivityRepository,
        private val statuses: OccurrenceStatusRepository,
        private val scheduler: AlertScheduler,
        private val notifier: ReminderNotifier,
        private val cursor: AlertCursor,
        // A provider, so each run sees the time zone in effect at that moment.
        private val clock: Provider<Clock>,
    ) {
        private val mutex = Mutex()

        /**
         * @param deliverDue show the reminders that triggered since the last check. Pass `false` after the user edits
         * an activity, so a reminder that is already in the past does not pop up right after saving.
         * @return the instant of the next wake-up, or `null` when no reminder is pending.
         */
        public suspend operator fun invoke(deliverDue: Boolean = true): Instant? =
            mutex.withLock {
                val now = ZonedDateTime.now(clock.get())
                val all = activities.observeAll().first()
                if (deliverDue) deliver(all, now)
                // Moving the cursor back when the clock goes back may repeat a reminder, which beats missing one.
                cursor.setLastCheckedAt(now.toInstant())

                val next = all.flatMap { it.nextAlertsAfter(now) }.minOfOrNull { it.triggerAt.toInstant() }
                if (next == null) scheduler.cancel() else scheduler.scheduleAt(next)
                next
            }

        private suspend fun deliver(
            all: List<Activity>,
            now: ZonedDateTime,
        ) {
            // The first run has nothing to catch up on.
            val last = cursor.lastCheckedAt() ?: return
            val after = maxOf(last, now.toInstant().minus(MAX_CATCH_UP)).atZone(now.zone)
            if (!after.isBefore(now)) return

            val known = statuses.observeBetween(after.toLocalDate().minusDays(1), now.toLocalDate().plusDays(2)).first()
            dueReminders(all, known, after, now).forEach(notifier::show)
        }

        private companion object {
            // A reminder fires at most 24 h before a block that lasts at most 24 h; anything older has ended.
            val MAX_CATCH_UP: Duration = Duration.ofDays(2)
        }
    }
