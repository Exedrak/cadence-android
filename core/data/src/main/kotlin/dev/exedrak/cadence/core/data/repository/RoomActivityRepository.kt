package dev.exedrak.cadence.core.data.repository

import dev.exedrak.cadence.core.data.local.ActivityDao
import dev.exedrak.cadence.core.data.mapper.toDomain
import dev.exedrak.cadence.core.data.mapper.toEntity
import dev.exedrak.cadence.core.data.mapper.toOffsetSeconds
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class RoomActivityRepository
    @Inject
    constructor(
        private val dao: ActivityDao,
    ) : ActivityRepository {
        override fun observeAll(): Flow<List<Activity>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

        override suspend fun get(id: ActivityId): Activity? = dao.get(id.value)?.toDomain()

        override suspend fun create(draft: ActivityDraft): Activity {
            val id = dao.insertWithReminders(draft.toEntity(), draft.reminders.toOffsetSeconds())
            return draft.withId(ActivityId(id))
        }

        override suspend fun update(activity: Activity): Boolean =
            dao.updateWithReminders(activity.toEntity(), activity.reminders.toOffsetSeconds())

        override suspend fun delete(id: ActivityId): Boolean = dao.delete(id.value) > 0
    }
