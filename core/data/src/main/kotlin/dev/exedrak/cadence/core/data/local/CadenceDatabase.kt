package dev.exedrak.cadence.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ActivityEntity::class, ReminderEntity::class],
    version = 1,
    exportSchema = true,
)
internal abstract class CadenceDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    companion object {
        const val NAME = "cadence.db"
    }
}
