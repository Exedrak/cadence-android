package dev.exedrak.cadence.core.scheduling.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.exedrak.cadence.core.domain.alerts.AlertCursor
import dev.exedrak.cadence.core.domain.alerts.AlertScheduler
import dev.exedrak.cadence.core.domain.alerts.ReminderNotifier
import dev.exedrak.cadence.core.scheduling.AndroidAlertScheduler
import dev.exedrak.cadence.core.scheduling.AndroidReminderNotifier
import dev.exedrak.cadence.core.scheduling.AndroidReminderSettings
import dev.exedrak.cadence.core.scheduling.ReminderSettings
import dev.exedrak.cadence.core.scheduling.SharedPreferencesAlertCursor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SchedulingModule {
    @Binds
    abstract fun bindAlertScheduler(impl: AndroidAlertScheduler): AlertScheduler

    @Binds
    abstract fun bindReminderNotifier(impl: AndroidReminderNotifier): ReminderNotifier

    @Binds
    abstract fun bindAlertCursor(impl: SharedPreferencesAlertCursor): AlertCursor

    @Binds
    abstract fun bindReminderSettings(impl: AndroidReminderSettings): ReminderSettings

    companion object {
        @Provides
        @Singleton
        @ApplicationScope
        fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
