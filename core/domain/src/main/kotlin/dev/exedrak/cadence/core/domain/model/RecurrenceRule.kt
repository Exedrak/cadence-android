package dev.exedrak.cadence.core.domain.model

import java.time.DayOfWeek

/** How often an activity repeats. Rules are anchored to a [Schedule]'s start date. */
public sealed interface RecurrenceRule {
    /** Only on the schedule's start date: a one-off task, such as a step of a project. */
    public data object Once : RecurrenceRule

    /** Every day. */
    public data object Daily : RecurrenceRule

    /** On each of the given weekdays. */
    public data class Weekly(
        val days: Set<DayOfWeek>,
    ) : RecurrenceRule {
        init {
            require(days.isNotEmpty()) { "A weekly rule needs at least one day" }
        }
    }

    /** Every [interval] days, counting from the schedule's start date. */
    public data class EveryNDays(
        val interval: Int,
    ) : RecurrenceRule {
        init {
            require(interval in 1..MAX_INTERVAL) { "Interval must be between 1 and $MAX_INTERVAL days, was $interval" }
        }

        public companion object {
            public const val MAX_INTERVAL: Int = 365
        }
    }
}
