package dev.exedrak.cadence.core.data.repository

import dev.exedrak.cadence.core.data.local.OccurrenceStatusDao
import dev.exedrak.cadence.core.data.mapper.toEntity
import dev.exedrak.cadence.core.data.mapper.toKey
import dev.exedrak.cadence.core.data.mapper.toStatus
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

internal class RoomOccurrenceStatusRepository
    @Inject
    constructor(
        private val dao: OccurrenceStatusDao,
    ) : OccurrenceStatusRepository {
        override fun observeBetween(
            from: LocalDate,
            toInclusive: LocalDate,
        ): Flow<Map<OccurrenceKey, OccurrenceStatus>> =
            dao
                .observeBetween(from.toEpochDay(), toInclusive.toEpochDay())
                .map { rows -> rows.associate { it.toKey() to it.toStatus() } }

        override suspend fun setStatus(
            key: OccurrenceKey,
            status: OccurrenceStatus,
        ) {
            val row = key.toEntity(status)
            if (row == null) {
                dao.delete(key.activityId.value, key.date.toEpochDay())
            } else {
                dao.upsert(row)
            }
        }
    }
