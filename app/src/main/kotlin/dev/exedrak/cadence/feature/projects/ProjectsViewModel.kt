package dev.exedrak.cadence.feature.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.core.domain.project.ObserveProjects
import dev.exedrak.cadence.core.domain.project.ProjectOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState

    /** Projects still running or yet to start come first; finished ones follow, most recent first. */
    data class Loaded(
        val current: List<ProjectOverview>,
        val finished: List<ProjectOverview>,
    ) : ProjectsUiState {
        val isEmpty: Boolean get() = current.isEmpty() && finished.isEmpty()
    }

    data object LoadFailed : ProjectsUiState
}

@HiltViewModel
class ProjectsViewModel
    @Inject
    constructor(
        observeProjects: ObserveProjects,
        clock: Clock,
    ) : ViewModel() {
        private val today = LocalDate.now(clock)

        val uiState: StateFlow<ProjectsUiState> =
            observeProjects()
                .map<List<ProjectOverview>, ProjectsUiState> { all ->
                    val (finished, current) = all.partition { it.project.endDate.isBefore(today) }
                    ProjectsUiState.Loaded(current, finished.sortedByDescending { it.project.endDate })
                }.catch { emit(ProjectsUiState.LoadFailed) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ProjectsUiState.Loading)

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
