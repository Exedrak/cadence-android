package dev.exedrak.cadence.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.core.domain.stats.ObserveStats
import dev.exedrak.cadence.core.domain.stats.StatsOverview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.WeekFields
import javax.inject.Inject

sealed interface StatsUiState {
    data object Loading : StatsUiState

    data class Loaded(
        val overview: StatsOverview,
    ) : StatsUiState

    data object LoadFailed : StatsUiState
}

@HiltViewModel
class StatsViewModel
    @Inject
    constructor(
        observeStats: ObserveStats,
        clock: Clock,
        weekFields: WeekFields,
    ) : ViewModel() {
        val uiState: StateFlow<StatsUiState> =
            observeStats(LocalDate.now(clock), weekFields)
                .map<StatsOverview, StatsUiState>(StatsUiState::Loaded)
                .catch { emit(StatsUiState.LoadFailed) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StatsUiState.Loading)

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }
