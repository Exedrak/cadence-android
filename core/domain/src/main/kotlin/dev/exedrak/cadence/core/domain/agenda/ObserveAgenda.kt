package dev.exedrak.cadence.core.domain.agenda

import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.project.withProjectColors
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** What a date range holds: timed [entries], and the [projects] whose dates overlap the range. */
public data class AgendaSnapshot(
    val entries: List<AgendaEntry>,
    val projects: List<Project>,
)

/** Live agenda for a date range: re-emits whenever an activity, a project or an occurrence status changes. */
public class ObserveAgenda
    @Inject
    constructor(
        private val activities: ActivityRepository,
        private val statuses: OccurrenceStatusRepository,
        private val projects: ProjectRepository,
    ) {
        public operator fun invoke(
            from: LocalDate,
            toInclusive: LocalDate,
            zone: ZoneId,
        ): Flow<AgendaSnapshot> =
            combine(
                activities.observeAll(),
                // Statuses start a day early: a block from the previous evening can run into the first day.
                statuses.observeBetween(from.minusDays(1), toInclusive),
                projects.observeAll(),
            ) { all, byKey, allProjects ->
                AgendaSnapshot(
                    entries = buildAgenda(withProjectColors(all, allProjects), byKey, from, toInclusive, zone),
                    projects =
                        allProjects.filter { !it.endDate.isBefore(from) && !it.startDate.isAfter(toInclusive) },
                )
            }
    }
