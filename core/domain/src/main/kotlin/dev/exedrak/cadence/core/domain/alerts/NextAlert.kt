package dev.exedrak.cadence.core.domain.alerts

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.Alert
import java.time.Instant
import java.time.ZonedDateTime

/**
 * The reminders of this activity that fire next, strictly after [now].
 *
 * Usually a single alert. It is a list because different occurrences can alert at the same instant (a 24-hour
 * reminder for tomorrow and an at-start reminder today). Returning only one would make the scheduler skip the
 * other, since it next asks for alerts *after* that instant.
 *
 * Empty when no reminder is configured or the schedule has ended. The results are sorted by occurrence date.
 */
public fun Activity.nextAlertsAfter(now: ZonedDateTime): List<Alert> {
    if (reminders.isEmpty()) return emptyList()
    val largestOffset = reminders.maxOf { it.beforeStart }

    // Start one day back: a block from yesterday cannot alert in the future, but this keeps DST edge cases safe.
    val dates =
        generateSequence(schedule.nextDateOnOrAfter(now.toLocalDate().minusDays(1))) {
            schedule.nextDateOnOrAfter(it.plusDays(1))
        }

    var earliest: Instant? = null
    val found = mutableListOf<Alert>()
    for (date in dates) {
        val start = timeBox.on(date, now.zone).start
        // Later occurrences start later, so none of their alerts can come before the earliest one found.
        if (earliest != null && start.minus(largestOffset).toInstant().isAfter(earliest)) break

        reminders
            .map { Alert(activityId = id, occurrenceDate = date, offset = it, triggerAt = start.minus(it.beforeStart)) }
            .filter { it.triggerAt.isAfter(now) }
            .forEach { alert ->
                val instant = alert.triggerAt.toInstant()
                if (earliest == null || instant.isBefore(earliest)) {
                    earliest = instant
                    found.clear()
                }
                if (instant == earliest) found += alert
            }
    }
    return found.sortedBy { it.occurrenceDate }
}
