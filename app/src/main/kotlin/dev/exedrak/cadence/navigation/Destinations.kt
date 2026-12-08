package dev.exedrak.cadence.navigation

import kotlinx.serialization.Serializable

/** Day and week agenda; the start destination. */
@Serializable
data object AgendaDestination

/** List of all activities. */
@Serializable
data object ActivitiesDestination

/** App settings, opened from the activities list. */
@Serializable
data object SettingsDestination

/** Activity editor. A `null` [activityId] creates a new activity. */
@Serializable
data class ActivityEditorDestination(
    val activityId: Long? = null,
) {
    companion object {
        /** Saved-state key of [activityId]; must match the property name. */
        const val ARG_ACTIVITY_ID = "activityId"
    }
}
