package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [ActivityRepository] for tests in other modules.
 *
 * Set [failure] to make every write throw it, which simulates a storage error.
 */
public class FakeActivityRepository(
    initial: List<Activity> = emptyList(),
) : ActivityRepository {
    private val activities = MutableStateFlow(initial.associateBy { it.id })
    private var nextId = (initial.maxOfOrNull { it.id.value } ?: 0) + 1

    public var failure: Throwable? = null

    /** Snapshot of the stored activities, for assertions. */
    public val stored: List<Activity> get() = activities.value.values.sortedBy { it.id.value }

    override fun observeAll(): Flow<List<Activity>> =
        activities.map { byId -> byId.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }) }

    override suspend fun get(id: ActivityId): Activity? = activities.value[id]

    override suspend fun create(draft: ActivityDraft): Activity {
        failure?.let { throw it }
        val created = draft.withId(ActivityId(nextId++))
        activities.update { it + (created.id to created) }
        return created
    }

    override suspend fun update(activity: Activity): Boolean {
        failure?.let { throw it }
        if (activity.id !in activities.value) return false
        activities.update { it + (activity.id to activity) }
        return true
    }

    override suspend fun delete(id: ActivityId): Boolean {
        failure?.let { throw it }
        if (id !in activities.value) return false
        activities.update { it - id }
        return true
    }
}
