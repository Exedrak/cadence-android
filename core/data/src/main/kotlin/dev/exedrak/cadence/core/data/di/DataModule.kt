package dev.exedrak.cadence.core.data.di

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.exedrak.cadence.core.data.backup.RoomBackupRepository
import dev.exedrak.cadence.core.data.local.ActivityDao
import dev.exedrak.cadence.core.data.local.CadenceDatabase
import dev.exedrak.cadence.core.data.local.OccurrenceStatusDao
import dev.exedrak.cadence.core.data.local.ProjectDao
import dev.exedrak.cadence.core.data.repository.RoomActivityRepository
import dev.exedrak.cadence.core.data.repository.RoomOccurrenceStatusRepository
import dev.exedrak.cadence.core.data.repository.RoomProjectRepository
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.BackupRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    abstract fun bindActivityRepository(impl: RoomActivityRepository): ActivityRepository

    @Binds
    abstract fun bindOccurrenceStatusRepository(impl: RoomOccurrenceStatusRepository): OccurrenceStatusRepository

    @Binds
    abstract fun bindBackupRepository(impl: RoomBackupRepository): BackupRepository

    @Binds
    abstract fun bindProjectRepository(impl: RoomProjectRepository): ProjectRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(
            @ApplicationContext context: Context,
        ): CadenceDatabase = Room.databaseBuilder(context, CadenceDatabase::class.java, CadenceDatabase.NAME).build()

        @Provides
        fun provideActivityDao(database: CadenceDatabase): ActivityDao = database.activityDao()

        @Provides
        fun provideOccurrenceStatusDao(database: CadenceDatabase): OccurrenceStatusDao = database.occurrenceStatusDao()

        @Provides
        fun provideProjectDao(database: CadenceDatabase): ProjectDao = database.projectDao()
    }
}
