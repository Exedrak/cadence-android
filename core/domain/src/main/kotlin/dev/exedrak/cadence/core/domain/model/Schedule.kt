package dev.exedrak.cadence.core.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * When an activity happens: a [rule] applied from [startDate] up to an optional [endDate] (both inclusive).
 *
 * Occurrence dates are computed, never stored, so every query is a pure function of the schedule.
 */
public data class Schedule(
    val rule: RecurrenceRule,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
) {
    init {
        require(endDate == null || !endDate.isBefore(startDate)) {
            "End date ($endDate) must not be before start date ($startDate)"
        }
        require(rule != RecurrenceRule.Once || endDate == null || endDate == startDate) {
            "A one-off schedule happens only on its start date"
        }
    }

    /** True when the activity happens on [date]. */
    public fun occursOn(date: LocalDate): Boolean = nextDateOnOrAfter(date) == date

    /** The first date on or after [date] when the activity happens, or `null` if the schedule has ended. */
    public fun nextDateOnOrAfter(date: LocalDate): LocalDate? {
        val from = maxOf(date, startDate)
        val candidate =
            when (rule) {
                RecurrenceRule.Once -> if (from == startDate) from else return null
                RecurrenceRule.Daily -> from
                is RecurrenceRule.Weekly -> nextMatchingWeekday(from, rule)
                is RecurrenceRule.EveryNDays -> nextIntervalDate(from, rule)
            }
        return candidate.takeUnless { endDate != null && it.isAfter(endDate) }
    }

    /** All dates in `[from, toInclusive]` when the activity happens, in ascending order. */
    public fun datesBetween(
        from: LocalDate,
        toInclusive: LocalDate,
    ): Sequence<LocalDate> =
        generateSequence(nextDateOnOrAfter(from)) { nextDateOnOrAfter(it.plusDays(1)) }
            .takeWhile { !it.isAfter(toInclusive) }

    private fun nextMatchingWeekday(
        from: LocalDate,
        rule: RecurrenceRule.Weekly,
    ): LocalDate =
        (0L until DAYS_IN_WEEK)
            .asSequence()
            .map(from::plusDays)
            .first { it.dayOfWeek in rule.days }

    private fun nextIntervalDate(
        from: LocalDate,
        rule: RecurrenceRule.EveryNDays,
    ): LocalDate {
        val daysSinceStart = ChronoUnit.DAYS.between(startDate, from)
        val remainder = Math.floorMod(daysSinceStart, rule.interval.toLong())
        return if (remainder == 0L) from else from.plusDays(rule.interval - remainder)
    }

    private companion object {
        const val DAYS_IN_WEEK = 7L
    }
}
