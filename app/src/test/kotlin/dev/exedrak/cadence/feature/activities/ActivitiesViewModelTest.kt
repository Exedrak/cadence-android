package dev.exedrak.cadence.feature.activities

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class ActivitiesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeActivityRepository()

    @Test
    fun `emits the stored activities and follows changes`() =
        runTest {
            val viewModel = ActivitiesViewModel(repository)

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(ActivitiesUiState.Loaded(emptyList()))

                repository.create(
                    ActivityDraft(
                        title = "Workout",
                        schedule = Schedule(RecurrenceRule.Daily, LocalDate.of(2026, 12, 7)),
                        timeBox = TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
                    ),
                )

                val loaded = awaitItem() as ActivitiesUiState.Loaded
                assertThat(loaded.activities.map { it.title }).containsExactly("Workout")
            }
        }
}
