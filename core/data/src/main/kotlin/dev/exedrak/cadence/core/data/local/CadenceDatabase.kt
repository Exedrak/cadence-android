package dev.exedrak.cadence.core.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Schema history (exported to `core/data/schemas`):
 * - v1: activities and their reminders.
 * - v2: occurrence statuses (done / skipped). Additive, so Room generates the migration.
 * - v3: a color per activity, defaulting to teal.
 * - v4: projects, and an optional project for each activity. Room rebuilds `activities` to add the foreign key.
 */
@Database(
    entities = [ActivityEntity::class, ReminderEntity::class, OccurrenceStatusEntity::class, ProjectEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(
            from = 1,
            to = 2,
        ), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
    ],
)
internal abstract class CadenceDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    abstract fun occurrenceStatusDao(): OccurrenceStatusDao

    abstract fun projectDao(): ProjectDao

    companion object {
        const val NAME = "cadence.db"
    }
}
