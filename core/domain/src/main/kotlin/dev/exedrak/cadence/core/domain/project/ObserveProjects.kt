package dev.exedrak.cadence.core.domain.project

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Live overviews of every project: re-emits when a project, one of its tasks, or a task's status changes. */
public class ObserveProjects
    @Inject
    constructor(
        private val projects: ProjectRepository,
        private val activities: ActivityRepository,
        private val statuses: OccurrenceStatusRepository,
    ) {
        @OptIn(ExperimentalCoroutinesApi::class)
        public operator fun invoke(): Flow<List<ProjectOverview>> =
            combine(projects.observeAll(), activities.observeAll()) { all, activities ->
                all to withProjectColors(activities.filter { it.projectId != null }, all)
            }.flatMapLatest { (all, tasks) ->
                val dates = tasks.map(Activity::schedule).map { it.startDate }
                val first = dates.minOrNull()
                val last = dates.maxOrNull()
                if (first == null || last == null) {
                    flowOf(projectOverviews(all, tasks, emptyMap()))
                } else {
                    // Statuses are read only for the dates the tasks are on.
                    statuses.observeBetween(first, last).map { byKey -> projectOverviews(all, tasks, byKey) }
                }
            }
    }
