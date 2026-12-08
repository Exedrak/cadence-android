package dev.exedrak.cadence.core.domain.model

/**
 * The color an activity is drawn with in the calendar.
 *
 * A fixed palette rather than any RGB value: the UI maps each entry to tones tuned for contrast in light and dark
 * themes, so a block stays readable whichever color the user picks.
 */
public enum class ActivityColor {
    TEAL,
    BLUE,
    INDIGO,
    PURPLE,
    PINK,
    RED,
    ORANGE,
    AMBER,
    GREEN,
    GRAPHITE,
    ;

    public companion object {
        public val DEFAULT: ActivityColor = TEAL

        /** The first color in palette order that is used the least, so new activities are easy to tell apart. */
        public fun suggestedFor(existing: Collection<Activity>): ActivityColor {
            val uses = existing.groupingBy { it.color }.eachCount()
            return entries.minBy { uses[it] ?: 0 }
        }
    }
}
