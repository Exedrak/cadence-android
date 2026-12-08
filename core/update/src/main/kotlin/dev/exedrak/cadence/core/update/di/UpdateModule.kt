package dev.exedrak.cadence.core.update.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.exedrak.cadence.core.domain.update.UpdateSettings
import dev.exedrak.cadence.core.domain.update.UpdateSource
import dev.exedrak.cadence.core.update.AndroidInstalledApp
import dev.exedrak.cadence.core.update.ApkDownloader
import dev.exedrak.cadence.core.update.GitHubUpdateSource
import dev.exedrak.cadence.core.update.HttpApkDownloader
import dev.exedrak.cadence.core.update.InstalledApp
import dev.exedrak.cadence.core.update.SharedPreferencesUpdateSettings
import dev.exedrak.cadence.core.update.install.ApkInstaller
import dev.exedrak.cadence.core.update.install.ApkVerifier
import dev.exedrak.cadence.core.update.install.PackageManagerApkVerifier
import dev.exedrak.cadence.core.update.install.SessionApkInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** The scope update work runs in: it outlives screens, so a download isn't lost on navigation. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class UpdateScope

@Module
@InstallIn(SingletonComponent::class)
internal abstract class UpdateModule {
    @Binds
    abstract fun bindUpdateSource(impl: GitHubUpdateSource): UpdateSource

    @Binds
    abstract fun bindUpdateSettings(impl: SharedPreferencesUpdateSettings): UpdateSettings

    @Binds
    abstract fun bindInstalledApp(impl: AndroidInstalledApp): InstalledApp

    @Binds
    abstract fun bindDownloader(impl: HttpApkDownloader): ApkDownloader

    @Binds
    abstract fun bindVerifier(impl: PackageManagerApkVerifier): ApkVerifier

    @Binds
    abstract fun bindInstaller(impl: SessionApkInstaller): ApkInstaller

    companion object {
        @Provides
        @Singleton
        @UpdateScope
        fun provideUpdateScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
