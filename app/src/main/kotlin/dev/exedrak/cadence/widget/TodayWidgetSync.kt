package dev.exedrak.cadence.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import dev.exedrak.cadence.core.scheduling.di.ApplicationScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Redraws the home-screen widget whenever an activity, a project or an occurrence status changes. */
@Singleton
class TodayWidgetSync
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val activities: ActivityRepository,
        private val statuses: OccurrenceStatusRepository,
        private val projects: ProjectRepository,
        private val clock: Clock,
        @param:ApplicationScope private val scope: CoroutineScope,
    ) {
        private var started = false

        /** Call once from `Application.onCreate`. */
        fun start() {
            if (started) return
            started = true
            val today = LocalDate.now(clock)
            scope.launch {
                combine(
                    activities.observeAll(),
                    statuses.observeBetween(today.minusDays(1), today.plusDays(1)),
                    projects.observeAll(),
                ) { all, byKey, allProjects -> Triple(all, byKey, allProjects) }
                    .distinctUntilChanged()
                    // The first value is what the widget already shows.
                    .drop(1)
                    .collect { redraw() }
            }
        }

        private suspend fun redraw() {
            try {
                TodayWidget().updateAll(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not update the widget", e)
            }
        }

        private companion object {
            const val TAG = "TodayWidgetSync"
        }
    }
