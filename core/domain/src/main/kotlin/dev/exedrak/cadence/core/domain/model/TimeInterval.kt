package dev.exedrak.cadence.core.domain.model

import java.time.ZonedDateTime

/** A half-open interval `[start, end)` anchored to a time zone. */
public data class TimeInterval(
    val start: ZonedDateTime,
    val end: ZonedDateTime,
) {
    init {
        require(end.isAfter(start)) { "Interval end ($end) must be after its start ($start)" }
    }

    /** True when both intervals share at least one instant. Back-to-back intervals do not overlap. */
    public fun overlaps(other: TimeInterval): Boolean = start.isBefore(other.end) && other.start.isBefore(end)
}
