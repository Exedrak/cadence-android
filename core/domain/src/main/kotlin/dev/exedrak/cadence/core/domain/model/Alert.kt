package dev.exedrak.cadence.core.domain.model

import java.time.LocalDate
import java.time.ZonedDateTime

/** A reminder that should fire at [triggerAt] for the occurrence of [activityId] on [occurrenceDate]. */
public data class Alert(
    val activityId: ActivityId,
    val occurrenceDate: LocalDate,
    val offset: ReminderOffset,
    val triggerAt: ZonedDateTime,
)
