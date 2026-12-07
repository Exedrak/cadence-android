package dev.exedrak.cadence.core.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface OccurrenceStatusDao {
    @Query("SELECT * FROM occurrence_statuses WHERE epoch_day BETWEEN :fromEpochDay AND :toEpochDay")
    fun observeBetween(
        fromEpochDay: Long,
        toEpochDay: Long,
    ): Flow<List<OccurrenceStatusEntity>>

    @Upsert
    suspend fun upsert(status: OccurrenceStatusEntity)

    @Query("DELETE FROM occurrence_statuses WHERE activity_id = :activityId AND epoch_day = :epochDay")
    suspend fun delete(
        activityId: Long,
        epochDay: Long,
    )
}
