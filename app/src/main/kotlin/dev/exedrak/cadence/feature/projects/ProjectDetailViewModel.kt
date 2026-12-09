package dev.exedrak.cadence.feature.projects

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.common.attempt
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.project.ObserveProjects
import dev.exedrak.cadence.core.domain.project.ProjectOverview
import dev.exedrak.cadence.core.domain.project.ProjectTask
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import dev.exedrak.cadence.navigation.ProjectDetailDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProjectDetailEvent {
    /** Marks [task] done, or back to pending when it already was. */
    data class TaskToggled(
        val task: ProjectTask,
    ) : ProjectDetailEvent

    data object MessageShown : ProjectDetailEvent
}

sealed interface ProjectDetailUiState {
    data object Loading : ProjectDetailUiState

    data class Loaded(
        val overview: ProjectOverview,
        val updateFailed: Boolean = false,
    ) : ProjectDetailUiState

    /** The project was deleted, or could not be loaded; the screen should close. */
    data object Gone : ProjectDetailUiState
}

@HiltViewModel
class ProjectDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        observeProjects: ObserveProjects,
        private val statuses: OccurrenceStatusRepository,
    ) : ViewModel() {
        private val projectId = ProjectId(checkNotNull(savedStateHandle[ProjectDetailDestination.ARG_PROJECT_ID]))
        private val updateFailed = MutableStateFlow(false)

        val uiState: StateFlow<ProjectDetailUiState> =
            combine(observeProjects().map { all -> all.find { it.project.id == projectId } }, updateFailed) {
                overview,
                failed,
                ->
                if (overview == null) ProjectDetailUiState.Gone else ProjectDetailUiState.Loaded(overview, failed)
            }.catch { emit(ProjectDetailUiState.Gone) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    ProjectDetailUiState.Loading,
                )

        fun onEvent(event: ProjectDetailEvent) {
            when (event) {
                is ProjectDetailEvent.TaskToggled -> toggle(event.task)
                ProjectDetailEvent.MessageShown -> updateFailed.value = false
            }
        }

        private fun toggle(task: ProjectTask) {
            val key = OccurrenceKey(task.activity.id, task.activity.schedule.startDate)
            val next = if (task.isDone) OccurrenceStatus.PENDING else OccurrenceStatus.DONE
            viewModelScope.launch {
                attempt { statuses.setStatus(key, next) }.onFailure { updateFailed.value = true }
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
