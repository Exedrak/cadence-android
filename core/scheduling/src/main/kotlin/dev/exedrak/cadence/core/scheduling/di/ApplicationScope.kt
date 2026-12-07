package dev.exedrak.cadence.core.scheduling.di

import javax.inject.Qualifier

/** A coroutine scope that lives as long as the process, for work that must outlive any screen. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
public annotation class ApplicationScope
