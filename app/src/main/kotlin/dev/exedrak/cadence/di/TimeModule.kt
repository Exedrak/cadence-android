package dev.exedrak.cadence.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.temporal.WeekFields
import java.util.Locale

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    /** Not a singleton: each consumer gets the zone in effect when it is created, so time-zone changes apply. */
    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()

    /** Week boundaries (first day of the week) for the user's locale. */
    @Provides
    fun provideWeekFields(): WeekFields = WeekFields.of(Locale.getDefault())
}
