package dev.exedrak.cadence.navigation

import kotlinx.serialization.Serializable

/** Day and week agenda; the start destination. */
@Serializable
data object AgendaDestination

/** List of all activities. */
@Serializable
data object ActivitiesDestination

/** Streaks and completion of recurring activities. */
@Serializable
data object StatsDestination

/** App settings, opened from the activities list. */
@Serializable
data object SettingsDestination

/**
 * Activity editor. A `null` [activityId] creates a new activity, or a new task of [projectId] when that is set.
 * Editing an existing task needs only its [activityId].
 */
@Serializable
data class ActivityEditorDestination(
    val activityId: Long? = null,
    val projectId: Long? = null,
) {
    companion object {
        /** Saved-state keys; they must match the property names. */
        const val ARG_ACTIVITY_ID = "activityId"
        const val ARG_PROJECT_ID = "projectId"
    }
}

/** List of projects with their progress. */
@Serializable
data object ProjectsDestination

/** One project: its dates, progress and tasks. */
@Serializable
data class ProjectDetailDestination(
    val projectId: Long,
) {
    companion object {
        const val ARG_PROJECT_ID = "projectId"
    }
}

/** Project editor. A `null` [projectId] creates a new project. */
@Serializable
data class ProjectEditorDestination(
    val projectId: Long? = null,
) {
    companion object {
        const val ARG_PROJECT_ID = "projectId"
    }
}
