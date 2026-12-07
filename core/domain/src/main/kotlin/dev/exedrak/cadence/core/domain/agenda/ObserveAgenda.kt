package dev.exedrak.cadence.core.domain.agenda

import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Live agenda for a date range: re-emits whenever an activity or an occurrence status changes. */
public class ObserveAgenda
    @Inject
    constructor(
        private val activities: ActivityRepository,
        private val statuses: OccurrenceStatusRepository,
    ) {
        public operator fun invoke(
            from: LocalDate,
            toInclusive: LocalDate,
            zone: ZoneId,
        ): Flow<List<AgendaEntry>> =
            // Statuses start a day early: a block from the previous evening can run into the first day.
            combine(activities.observeAll(), statuses.observeBetween(from.minusDays(1), toInclusive)) { all, byKey ->
                buildAgenda(all, byKey, from, toInclusive, zone)
            }
    }
