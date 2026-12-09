package dev.exedrak.cadence.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY start_epoch_day, name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects ORDER BY id")
    suspend fun all(): List<ProjectEntity>

    @Query("DELETE FROM projects")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity): Int

    /** Returns the number of deleted rows; the project's tasks go with it through the foreign-key cascade. */
    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long): Int
}
