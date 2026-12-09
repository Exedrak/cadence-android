package dev.exedrak.cadence.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal abstract class ActivityDao {
    @Transaction
    @Query("SELECT * FROM activities ORDER BY title COLLATE NOCASE, id")
    abstract fun observeAll(): Flow<List<ActivityWithReminders>>

    @Transaction
    @Query("SELECT * FROM activities WHERE id = :id")
    abstract suspend fun get(id: Long): ActivityWithReminders?

    @Transaction
    @Query("SELECT * FROM activities ORDER BY id")
    abstract suspend fun all(): List<ActivityWithReminders>

    /** Deletes every activity; reminders and statuses go with them through the foreign-key cascade. */
    @Query("DELETE FROM activities")
    abstract suspend fun deleteAll()

    /** Returns the number of deleted rows; reminders are removed by the foreign-key cascade. */
    @Query("DELETE FROM activities WHERE id = :id")
    abstract suspend fun delete(id: Long): Int

    /** Inserts the activity and its reminder offsets atomically and returns the new id. */
    @Transaction
    open suspend fun insertWithReminders(
        activity: ActivityEntity,
        reminderOffsetsSeconds: Collection<Long>,
    ): Long {
        val id = insert(activity)
        insertReminders(reminderOffsetsSeconds.map { ReminderEntity(activityId = id, offsetSeconds = it) })
        return id
    }

    /** Replaces the activity and all its reminders atomically. Returns `false` if the activity does not exist. */
    @Transaction
    open suspend fun updateWithReminders(
        activity: ActivityEntity,
        reminderOffsetsSeconds: Collection<Long>,
    ): Boolean {
        if (update(activity) == 0) return false
        deleteReminders(activity.id)
        insertReminders(reminderOffsetsSeconds.map { ReminderEntity(activityId = activity.id, offsetSeconds = it) })
        return true
    }

    @Insert
    protected abstract suspend fun insert(activity: ActivityEntity): Long

    @Update
    protected abstract suspend fun update(activity: ActivityEntity): Int

    @Insert
    protected abstract suspend fun insertReminders(reminders: List<ReminderEntity>)

    @Query("DELETE FROM activity_reminders WHERE activity_id = :activityId")
    protected abstract suspend fun deleteReminders(activityId: Long)
}
