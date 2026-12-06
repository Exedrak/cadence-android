package dev.exedrak.cadence.core.domain.model

import java.time.Duration

/** How long before a time box starts a reminder fires. [Duration.ZERO] means "when it starts". */
@JvmInline
public value class ReminderOffset(
    public val beforeStart: Duration,
) {
    init {
        require(!beforeStart.isNegative && beforeStart <= MAX) {
            "Reminder offset must be between 0 and $MAX, was $beforeStart"
        }
    }

    public companion object {
        public val MAX: Duration = Duration.ofHours(24)
        public val AT_START: ReminderOffset = ReminderOffset(Duration.ZERO)

        public fun minutesBefore(minutes: Long): ReminderOffset = ReminderOffset(Duration.ofMinutes(minutes))
    }
}
