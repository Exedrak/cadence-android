package dev.exedrak.cadence.core.domain.alerts

import java.time.Instant

/**
 * Wakes the app up at a given instant, so it can deliver reminders. Only one wake-up is pending at a time.
 *
 * Implemented with the platform alarm service; exact when the user allows it, inexact otherwise.
 */
public interface AlertScheduler {
    /** Replaces any pending wake-up with one at [at]. */
    public fun scheduleAt(at: Instant)

    /** Removes the pending wake-up, if any. */
    public fun cancel()
}

/** Shows a reminder to the user, for example as a system notification. */
public interface ReminderNotifier {
    public fun show(reminder: DueReminder)
}

/** Remembers when reminders were last checked, so alerts missed while the app was not running can be caught up. */
public interface AlertCursor {
    public suspend fun lastCheckedAt(): Instant?

    public suspend fun setLastCheckedAt(at: Instant)
}
