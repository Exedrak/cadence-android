package dev.exedrak.cadence.core.domain.agenda

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.Conflict
import dev.exedrak.cadence.core.domain.model.Occurrence
import dev.exedrak.cadence.core.domain.model.TimeInterval
import java.time.LocalDate
import java.time.ZoneId

/** Occurrences of this activity on dates in `[from, toInclusive]`, in chronological order. */
public fun Activity.occurrencesBetween(
    from: LocalDate,
    toInclusive: LocalDate,
    zone: ZoneId,
): List<Occurrence> =
    schedule
        .datesBetween(from, toInclusive)
        .map { date -> Occurrence(activityId = id, date = date, interval = timeBox.on(date, zone)) }
        .toList()

/**
 * Everything that takes place, even partly, between the start of [from] and the end of [toInclusive], sorted by
 * start time.
 *
 * A late block from the day before (for example 23:00–01:00) is included because it overlaps the first day.
 */
public fun agendaBetween(
    activities: Collection<Activity>,
    from: LocalDate,
    toInclusive: LocalDate,
    zone: ZoneId,
): List<Occurrence> {
    require(!toInclusive.isBefore(from)) { "Range end ($toInclusive) must not be before its start ($from)" }
    val window = TimeInterval(start = from.atStartOfDay(zone), end = toInclusive.plusDays(1).atStartOfDay(zone))
    return activities
        .flatMap { it.occurrencesBetween(from.minusDays(1), toInclusive, zone) }
        .filter { it.interval.overlaps(window) }
        .sortedWith(chronologically)
}

/** Agenda of a single day. */
public fun agendaFor(
    activities: Collection<Activity>,
    date: LocalDate,
    zone: ZoneId,
): List<Occurrence> = agendaBetween(activities, from = date, toInclusive = date, zone = zone)

/** Every pair of occurrences whose time boxes overlap, ordered by the start of the first one. */
public fun findConflicts(occurrences: Collection<Occurrence>): List<Conflict> {
    val sorted = occurrences.sortedWith(chronologically)
    return sorted.flatMapIndexed { index, current ->
        sorted
            .asSequence()
            .drop(index + 1)
            .takeWhile { it.interval.start.isBefore(current.interval.end) }
            .map { Conflict(first = current, second = it) }
            .toList()
    }
}

private val chronologically: Comparator<Occurrence> =
    compareBy<Occurrence> { it.interval.start.toInstant() }.thenBy { it.activityId.value }
