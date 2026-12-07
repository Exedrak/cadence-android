package dev.exedrak.cadence.core.domain.model

import java.time.LocalDate

/** Identifies one occurrence: an activity on a given date. */
public data class OccurrenceKey(
    val activityId: ActivityId,
    val date: LocalDate,
)

/** What happened to an occurrence. Only [DONE] and [SKIPPED] are stored; anything else is [PENDING]. */
public enum class OccurrenceStatus { PENDING, DONE, SKIPPED }

public val Occurrence.key: OccurrenceKey get() = OccurrenceKey(activityId, date)
