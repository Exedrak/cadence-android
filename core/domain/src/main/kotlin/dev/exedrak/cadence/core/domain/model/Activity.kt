package dev.exedrak.cadence.core.domain.model

/** Stable identifier of an [Activity]. */
@JvmInline
public value class ActivityId(
    public val value: Long,
)

/**
 * A recurring activity: what it is ([title]), when it repeats ([schedule]), the block of time it takes ([timeBox])
 * and when to be reminded ([reminders]).
 */
public data class Activity(
    val id: ActivityId,
    val title: String,
    val schedule: Schedule,
    val timeBox: TimeBox,
    val reminders: Set<ReminderOffset> = emptySet(),
) {
    init {
        require(title.isNotBlank()) { "Activity title must not be blank" }
        require(title.length <= MAX_TITLE_LENGTH) { "Activity title must be at most $MAX_TITLE_LENGTH characters" }
    }

    public companion object {
        public const val MAX_TITLE_LENGTH: Int = 80
    }
}
