package dev.exedrak.cadence.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.exedrak.cadence.feature.backup.BackupFiles
import dev.exedrak.cadence.feature.backup.ContentResolverBackupFiles

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {
    @Binds
    abstract fun bindBackupFiles(impl: ContentResolverBackupFiles): BackupFiles
}
