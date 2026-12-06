package dev.exedrak.cadence.core.domain.model

/** Stable identifier of an [Activity], assigned by the repository when it is created. */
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
        requireValidTitle(title)
    }

    public companion object {
        public const val MAX_TITLE_LENGTH: Int = 80
    }
}

/** An activity that has not been saved yet, so it has no [ActivityId]. Same invariants as [Activity]. */
public data class ActivityDraft(
    val title: String,
    val schedule: Schedule,
    val timeBox: TimeBox,
    val reminders: Set<ReminderOffset> = emptySet(),
) {
    init {
        requireValidTitle(title)
    }

    /** The saved activity this draft becomes once the repository assigns [id]. */
    public fun withId(id: ActivityId): Activity =
        Activity(id = id, title = title, schedule = schedule, timeBox = timeBox, reminders = reminders)
}

private fun requireValidTitle(title: String) {
    require(title.isNotBlank()) { "Activity title must not be blank" }
    require(title.length <= Activity.MAX_TITLE_LENGTH) {
        "Activity title must be at most ${Activity.MAX_TITLE_LENGTH} characters"
    }
}
