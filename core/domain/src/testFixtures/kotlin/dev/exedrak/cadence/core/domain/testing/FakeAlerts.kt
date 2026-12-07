package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.alerts.AlertCursor
import dev.exedrak.cadence.core.domain.alerts.AlertScheduler
import dev.exedrak.cadence.core.domain.alerts.DueReminder
import dev.exedrak.cadence.core.domain.alerts.ReminderNotifier
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Records the pending wake-up instead of talking to the alarm service. */
public class FakeAlertScheduler : AlertScheduler {
    /** The pending wake-up, or `null` when none is scheduled. */
    public var scheduledAt: Instant? = null
        private set

    override fun scheduleAt(at: Instant) {
        scheduledAt = at
    }

    override fun cancel() {
        scheduledAt = null
    }
}

/** Collects shown reminders in order. */
public class FakeReminderNotifier : ReminderNotifier {
    public val shown: MutableList<DueReminder> = mutableListOf()

    override fun show(reminder: DueReminder) {
        shown += reminder
    }
}

/** In-memory [AlertCursor]. */
public class FakeAlertCursor(
    public var value: Instant? = null,
) : AlertCursor {
    override suspend fun lastCheckedAt(): Instant? = value

    override suspend fun setLastCheckedAt(at: Instant) {
        value = at
    }
}

/** A clock that tests can move, in a zone they can change. */
public class MutableClock(
    public var now: Instant,
    private var zoneId: ZoneId,
) : Clock() {
    override fun getZone(): ZoneId = zoneId

    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)

    override fun instant(): Instant = now

    public fun moveTo(
        instant: Instant,
        zone: ZoneId = zoneId,
    ) {
        now = instant
        zoneId = zone
    }
}
