package dev.exedrak.cadence.core.domain.project

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectId

/** One task of a project: a one-off activity and what happened to it. */
public data class ProjectTask(
    val activity: Activity,
    val status: OccurrenceStatus,
) {
    val isDone: Boolean get() = status == OccurrenceStatus.DONE
}

/**
 * A project with its tasks in date and time order, and how far along it is.
 *
 * Skipped tasks leave the count: dropping a step should not make a project look stuck.
 */
public data class ProjectOverview(
    val project: Project,
    val tasks: List<ProjectTask>,
) {
    /** Tasks that count towards progress: every task that was not skipped. */
    val total: Int get() = tasks.count { it.status != OccurrenceStatus.SKIPPED }

    val done: Int get() = tasks.count { it.isDone }

    /** Share of counted tasks that are done, from 0 to 1. A project with nothing to do yet is at 0. */
    val progress: Float get() = if (total == 0) 0f else done.toFloat() / total
}

/** The overview of each project, in the order given, with the tasks and statuses that belong to it. */
public fun projectOverviews(
    projects: List<Project>,
    activities: Collection<Activity>,
    statuses: Map<OccurrenceKey, OccurrenceStatus>,
): List<ProjectOverview> {
    val tasksByProject: Map<ProjectId, List<Activity>> =
        activities.filter { it.projectId != null }.groupBy { it.projectId!! }
    return projects.map { project ->
        val tasks =
            tasksByProject[project.id]
                .orEmpty()
                .sortedWith(compareBy<Activity>({ it.schedule.startDate }, { it.timeBox.start }, { it.id.value }))
                .map { task ->
                    val key = OccurrenceKey(task.id, task.schedule.startDate)
                    ProjectTask(task, statuses[key] ?: OccurrenceStatus.PENDING)
                }
        ProjectOverview(project, tasks)
    }
}

/** [activities] with each project task drawn in its project's color, so a task always matches its project. */
public fun withProjectColors(
    activities: List<Activity>,
    projects: Collection<Project>,
): List<Activity> {
    val colors = projects.associate { it.id to it.color }
    return activities.map { activity ->
        val color = activity.projectId?.let(colors::get)
        if (color == null || color == activity.color) activity else activity.copy(color = color)
    }
}
