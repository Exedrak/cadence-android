package dev.exedrak.cadence.core.domain.model

import java.time.LocalDate

/** One concrete instance of an activity on a given [date], resolved to an [interval] in a time zone. */
public data class Occurrence(
    val activityId: ActivityId,
    val date: LocalDate,
    val interval: TimeInterval,
)

/** Two occurrences whose time boxes overlap. */
public data class Conflict(
    val first: Occurrence,
    val second: Occurrence,
)
