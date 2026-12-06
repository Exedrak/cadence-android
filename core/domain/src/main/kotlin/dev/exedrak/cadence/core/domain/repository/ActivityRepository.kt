package dev.exedrak.cadence.core.domain.repository

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import kotlinx.coroutines.flow.Flow

/** Source of truth for activities. Implemented by the data layer; the domain only depends on this contract. */
public interface ActivityRepository {
    /** All activities ordered by title, re-emitted whenever any of them changes. */
    public fun observeAll(): Flow<List<Activity>>

    /** The activity with [id], or `null` if it does not exist. */
    public suspend fun get(id: ActivityId): Activity?

    /** Saves [draft] and returns it with its newly assigned id. */
    public suspend fun create(draft: ActivityDraft): Activity

    /** Replaces the stored activity, reminders included. Returns `false` if no activity has that id. */
    public suspend fun update(activity: Activity): Boolean

    /** Deletes the activity and its reminders. Returns `false` if no activity has that id. */
    public suspend fun delete(id: ActivityId): Boolean
}
