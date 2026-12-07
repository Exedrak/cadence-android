package dev.exedrak.cadence.core.domain.alerts

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.Alert
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.TimeInterval
import java.time.ZonedDateTime

/** A reminder that is due now: which occurrence it is about and which of its reminders triggered it. */
public data class DueReminder(
    val key: OccurrenceKey,
    val title: String,
    val interval: TimeInterval,
    val offset: ReminderOffset,
)

/** Alerts of this activity that trigger in `(after, upTo]`, sorted by trigger time. Resolved in [upTo]'s zone. */
public fun Activity.alertsBetween(
    after: ZonedDateTime,
    upTo: ZonedDateTime,
): List<Alert> {
    if (reminders.isEmpty() || !after.isBefore(upTo)) return emptyList()
    val zone = upTo.zone
    // A reminder fires at most a day before its block starts; one extra day each side absorbs DST shifts.
    val dates =
        schedule.datesBetween(
            after.withZoneSameInstant(zone).toLocalDate().minusDays(1),
            upTo.toLocalDate().plusDays(2),
        )
    return dates
        .flatMap { date ->
            val start = timeBox.on(date, zone).start
            reminders.asSequence().map { Alert(id, date, it, start.minus(it.beforeStart)) }
        }.filter { it.triggerAt.isAfter(after) && !it.triggerAt.isAfter(upTo) }
        .sortedBy { it.triggerAt.toInstant() }
        .toList()
}

/**
 * The reminders to show for alerts that triggered in `(after, now]`.
 *
 * - Occurrences already marked done or skipped stay silent.
 * - Occurrences that have already ended stay silent: a late reminder for something that is over is only noise.
 * - Each occurrence is shown once, with its most recent alert ("starting now" wins over "in 10 minutes").
 *
 * The result is sorted by the start of each occurrence.
 */
public fun dueReminders(
    activities: Collection<Activity>,
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
    after: ZonedDateTime,
    now: ZonedDateTime,
): List<DueReminder> =
    activities
        .flatMap { activity ->
            activity
                .alertsBetween(after, now)
                .groupBy { OccurrenceKey(activity.id, it.occurrenceDate) }
                .filterKeys { key -> statuses[key].let { it == null || it == OccurrenceStatus.PENDING } }
                .map { (key, alerts) ->
                    DueReminder(key, activity.title, activity.timeBox.on(key.date, now.zone), alerts.last().offset)
                }.filter { it.interval.end.isAfter(now) }
        }.sortedWith(compareBy<DueReminder> { it.interval.start.toInstant() }.thenBy { it.key.activityId.value })
