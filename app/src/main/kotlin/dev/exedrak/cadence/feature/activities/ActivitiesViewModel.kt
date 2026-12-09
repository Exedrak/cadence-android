package dev.exedrak.cadence.feature.activities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface ActivitiesUiState {
    data object Loading : ActivitiesUiState

    data class Loaded(
        val activities: List<Activity>,
    ) : ActivitiesUiState

    data object LoadFailed : ActivitiesUiState
}

@HiltViewModel
class ActivitiesViewModel
    @Inject
    constructor(
        repository: ActivityRepository,
    ) : ViewModel() {
        val uiState: StateFlow<ActivitiesUiState> =
            repository
                .observeAll()
                // Project tasks are listed in their project, not here.
                .map<List<Activity>, ActivitiesUiState> { all ->
                    ActivitiesUiState.Loaded(
                        all.filter {
                            it.projectId ==
                                null
                        },
                    )
                }.catch { emit(ActivitiesUiState.LoadFailed) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ActivitiesUiState.Loading)

        private companion object {
            /** Keeps the upstream alive across configuration changes. */
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
