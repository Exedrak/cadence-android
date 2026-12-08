package dev.exedrak.cadence.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Row of the `activities` table.
 *
 * Dates are stored as epoch days, times as seconds of day and durations as seconds: compact, sortable and lossless.
 * [ruleType] and [color] hold stable codes rather than enum names, so code renames never break data.
 */
@Entity(
    tableName = "activities",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("project_id")],
)
internal data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "rule_type") val ruleType: String,
    /** Bit `n` set means `DayOfWeek.of(n + 1)`. Only used by weekly rules, otherwise 0. */
    @ColumnInfo(name = "weekdays_mask") val weekdaysMask: Int,
    /** Only used by every-N-days rules, otherwise null. */
    @ColumnInfo(name = "interval_days") val intervalDays: Int?,
    @ColumnInfo(name = "start_epoch_day") val startEpochDay: Long,
    @ColumnInfo(name = "end_epoch_day") val endEpochDay: Long?,
    @ColumnInfo(name = "start_second_of_day") val startSecondOfDay: Int,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Long,
    /** A stable code (see `ColorCodes`). The default fills rows created before schema 3. */
    @ColumnInfo(name = "color", defaultValue = "'teal'") val color: String = "teal",
    /** The project this activity is a task of (schema 4). Deleting the project deletes its tasks. */
    @ColumnInfo(name = "project_id") val projectId: Long? = null,
)

/** Row of the `projects` table (schema 4). Dates are epoch days, [color] a stable code like activities use. */
@Entity(tableName = "projects")
internal data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: String,
    @ColumnInfo(name = "start_epoch_day") val startEpochDay: Long,
    @ColumnInfo(name = "end_epoch_day") val endEpochDay: Long,
)

/** Row of the `activity_reminders` table: one reminder offset of one activity. */
@Entity(
    tableName = "activity_reminders",
    primaryKeys = ["activity_id", "offset_seconds"],
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activity_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class ReminderEntity(
    @ColumnInfo(name = "activity_id") val activityId: Long,
    @ColumnInfo(name = "offset_seconds") val offsetSeconds: Long,
)

/** An activity row together with its reminder rows. */
internal data class ActivityWithReminders(
    @Embedded val activity: ActivityEntity,
    @Relation(parentColumn = "id", entityColumn = "activity_id")
    val reminders: List<ReminderEntity>,
)
