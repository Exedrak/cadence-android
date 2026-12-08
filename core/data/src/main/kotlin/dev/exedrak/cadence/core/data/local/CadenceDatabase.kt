package dev.exedrak.cadence.core.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Schema history (exported to `core/data/schemas`):
 * - v1: activities and their reminders.
 * - v2: occurrence statuses (done / skipped). Additive, so Room generates the migration.
 */
@Database(
    entities = [ActivityEntity::class, ReminderEntity::class, OccurrenceStatusEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
internal abstract class CadenceDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    abstract fun occurrenceStatusDao(): OccurrenceStatusDao

    companion object {
        const val NAME = "cadence.db"
    }
}
