package dev.exedrak.cadence.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Row of the `occurrence_statuses` table: what happened to one occurrence. Pending occurrences have no row.
 * [status] holds a stable code (see `OccurrenceStatusCodes`).
 */
@Entity(
    tableName = "occurrence_statuses",
    primaryKeys = ["activity_id", "epoch_day"],
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activity_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("epoch_day")],
)
internal data class OccurrenceStatusEntity(
    @ColumnInfo(name = "activity_id") val activityId: Long,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    val status: String,
)
