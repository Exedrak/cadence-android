package dev.exedrak.cadence.core.domain.agenda

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.Occurrence
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.key
import java.time.LocalDate
import java.time.ZoneId

/** One row of the agenda: an occurrence with its activity, what happened to it, and whether it overlaps another. */
public data class AgendaEntry(
    val activity: Activity,
    val occurrence: Occurrence,
    val status: OccurrenceStatus,
    val hasConflict: Boolean,
) {
    val key: OccurrenceKey get() = occurrence.key
}

/**
 * The agenda for `[from, toInclusive]`, sorted by start time, with each occurrence's [OccurrenceStatus].
 *
 * Skipped occurrences are listed but never count as conflicts: the time they would have used is free.
 */
public fun buildAgenda(
    activities: Collection<Activity>,
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
    from: LocalDate,
    toInclusive: LocalDate,
    zone: ZoneId,
): List<AgendaEntry> {
    val activitiesById = activities.associateBy { it.id }
    val occurrences = agendaBetween(activities, from, toInclusive, zone)

    fun statusOf(occurrence: Occurrence) = statuses[occurrence.key] ?: OccurrenceStatus.PENDING

    val conflicting =
        findConflicts(occurrences.filter { statusOf(it) != OccurrenceStatus.SKIPPED })
            .flatMap { listOf(it.first.key, it.second.key) }
            .toSet()

    return occurrences.map { occurrence ->
        AgendaEntry(
            activity = activitiesById.getValue(occurrence.activityId),
            occurrence = occurrence,
            status = statusOf(occurrence),
            hasConflict = occurrence.key in conflicting,
        )
    }
}
