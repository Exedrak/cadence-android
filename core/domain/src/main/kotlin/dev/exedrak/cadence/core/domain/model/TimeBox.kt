package dev.exedrak.cadence.core.domain.model

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A block of time that starts at a wall-clock [start] time and lasts [duration].
 *
 * The start is a *local* time on purpose: a 07:00 workout stays at 07:00 after a daylight-saving change or when
 * travelling. The duration is elapsed time, so a 3-hour block is always 3 real hours.
 */
public data class TimeBox(
    val start: LocalTime,
    val duration: Duration,
) {
    init {
        require(duration >= MIN_DURATION && duration <= MAX_DURATION) {
            "Time box duration must be between $MIN_DURATION and $MAX_DURATION, was $duration"
        }
    }

    /**
     * Resolves this time box on a concrete [date] in [zone].
     *
     * If [start] falls in a daylight-saving gap it moves forward by the length of the gap (02:30 → 03:30).
     * If it falls in an overlap, the earlier offset is used, so the block happens the first time 02:30 occurs.
     */
    public fun on(
        date: LocalDate,
        zone: ZoneId,
    ): TimeInterval {
        val startAt = ZonedDateTime.of(date, start, zone)
        return TimeInterval(start = startAt, end = startAt.plus(duration))
    }

    public companion object {
        public val MIN_DURATION: Duration = Duration.ofMinutes(1)
        public val MAX_DURATION: Duration = Duration.ofHours(24)
    }
}
