package dev.exedrak.cadence.core.domain.stats

import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.temporal.WeekFields
import javax.inject.Inject

/** Live stats as of [today]: re-emits whenever an activity or an occurrence status changes. */
public class ObserveStats
    @Inject
    constructor(
        private val activities: ActivityRepository,
        private val statuses: OccurrenceStatusRepository,
    ) {
        public operator fun invoke(
            today: LocalDate,
            weekFields: WeekFields,
        ): Flow<StatsOverview> =
            combine(
                activities.observeAll(),
                statuses.observeBetween(today.minusDays(StatsWindow.HISTORY_DAYS), today),
            ) { all, byKey -> statsOverview(all, byKey, today, weekFields) }
    }
