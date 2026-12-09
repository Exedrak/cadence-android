package dev.exedrak.cadence.core.domain.stats

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields

/**
 * Consecutive done occurrences of an activity.
 *
 * A skipped occurrence was a deliberate pass, so it neither breaks nor extends a streak. Today's occurrence breaks
 * nothing while it is still pending: there is time left to do it. Any earlier pending occurrence was missed and
 * ends the streak.
 */
public data class Streaks(
    val current: Int,
    val best: Int,
)

/** How many of the occurrences that were due got done. Skipped ones and today's pending ones are not due. */
public data class Completion(
    val done: Int,
    val due: Int,
) {
    /** From 0 to 1, or `null` when nothing was due. */
    val rate: Float? get() = if (due == 0) null else done.toFloat() / due

    public operator fun plus(other: Completion): Completion = Completion(done + other.done, due + other.due)

    public companion object {
        public val NONE: Completion = Completion(0, 0)
    }
}

/** Streaks and recent completion of one recurring activity. */
public data class ActivityStats(
    val activity: Activity,
    val streaks: Streaks,
    val recent: Completion,
)

/** Completion over the week starting on [start]. */
public data class WeekCompletion(
    val start: LocalDate,
    val completion: Completion,
)

/** Everything the stats screen shows. */
public data class StatsOverview(
    /** Recurring activities, longest current streak first. */
    val activities: List<ActivityStats>,
    /** The last [StatsWindow.WEEKS] weeks, oldest first; the last one is the current week so far. */
    val weeks: List<WeekCompletion>,
    /** All recurring activities over the last [StatsWindow.RECENT_DAYS] days. */
    val recent: Completion,
)

/** The periods the stats look at. */
public object StatsWindow {
    /** Days of history kept for streaks. */
    public const val HISTORY_DAYS: Long = 365

    /** Days counted as "recent" completion. */
    public const val RECENT_DAYS: Long = 30

    /** Weeks in the weekly chart. */
    public const val WEEKS: Int = 8
}

/** The statuses of [activity]'s occurrences from [from] to [today], oldest first, with today's pending ones last. */
private fun Activity.history(
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
    from: LocalDate,
    today: LocalDate,
): List<Pair<LocalDate, OccurrenceStatus>> =
    schedule
        .datesBetween(from, today)
        .map { date -> date to (statuses[OccurrenceKey(id, date)] ?: OccurrenceStatus.PENDING) }
        .toList()

/** [Streaks] of this activity over the occurrences dated from [since] to [today]. */
public fun Activity.streaks(
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
    today: LocalDate,
    since: LocalDate = today.minusDays(StatsWindow.HISTORY_DAYS),
): Streaks {
    // Today's pending occurrence is not a miss yet.
    val history =
        history(statuses, since, today).filterNot { (date, status) ->
            date == today &&
                status == OccurrenceStatus.PENDING
        }
    var run = 0
    var best = 0
    // Skipped occurrences are left out: they neither break nor extend a run.
    history.filterNot { it.second == OccurrenceStatus.SKIPPED }.forEach { (_, status) ->
        if (status == OccurrenceStatus.DONE) {
            run++
            best = maxOf(best, run)
        } else {
            run = 0
        }
    }
    return Streaks(current = run, best = best)
}

/** [Completion] of this activity's occurrences dated from [from] to [to], counting only those up to [today]. */
public fun Activity.completion(
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
): Completion {
    if (from.isAfter(minOf(to, today))) return Completion.NONE
    val history = history(statuses, from, minOf(to, today))
    val done = history.count { it.second == OccurrenceStatus.DONE }
    val due =
        history.count { (date, status) ->
            status == OccurrenceStatus.DONE || (status == OccurrenceStatus.PENDING && date != today)
        }
    return Completion(done, due)
}

/**
 * Stats of the recurring [activities] (one-off project tasks have their own progress) as of [today], with weeks
 * laid out by [weekFields].
 */
public fun statsOverview(
    activities: Collection<Activity>,
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
    today: LocalDate,
    weekFields: WeekFields,
): StatsOverview {
    val recurring = activities.filterNot { it.isOneOff }
    val recentFrom = today.minusDays(StatsWindow.RECENT_DAYS - 1)
    val perActivity =
        recurring
            .map { activity ->
                ActivityStats(
                    activity = activity,
                    streaks = activity.streaks(statuses, today),
                    recent = activity.completion(statuses, recentFrom, today, today),
                )
            }.sortedWith(
                compareByDescending<ActivityStats> { it.streaks.current }.thenBy { it.activity.title.lowercase() },
            )
    val thisWeek = today.with(TemporalAdjusters.previousOrSame(weekFields.firstDayOfWeek))
    val weeks =
        (StatsWindow.WEEKS - 1 downTo 0).map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            WeekCompletion(
                start = start,
                completion =
                    recurring.fold(Completion.NONE) { sum, activity ->
                        sum + activity.completion(statuses, start, start.plusDays(DAYS_IN_WEEK - 1), today)
                    },
            )
        }
    return StatsOverview(
        activities = perActivity,
        weeks = weeks,
        recent = perActivity.fold(Completion.NONE) { sum, stats -> sum + stats.recent },
    )
}

private const val DAYS_IN_WEEK = 7L
