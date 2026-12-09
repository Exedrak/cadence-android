package dev.exedrak.cadence.feature.agenda

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.agenda.ObserveAgenda
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.domain.testing.FakeOccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.testing.FakeProjectRepository
import dev.exedrak.cadence.testing.MainDispatcherRule
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields

class AgendaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // Wednesday 2026-12-09, 10:00 in Bogotá.
    private val wednesday = LocalDate.of(2026, 12, 9)
    private val clock = Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), ZoneId.of("America/Bogota"))
    private val mondayFirst = WeekFields.of(DayOfWeek.MONDAY, 1)
    private val activities = FakeActivityRepository()
    private val projects = FakeProjectRepository()
    private val statuses = FakeOccurrenceStatusRepository()

    @Test
    fun `starts on today's day view`() =
        runTest {
            createActivity("Workout", RecurrenceRule.Daily)
            val viewModel = observed(agendaViewModel())

            val state = viewModel.uiState.value
            assertThat(state.isLoading).isFalse()
            assertThat(state.days.map { it.date }).containsExactly(wednesday)
            assertThat(
                state.days
                    .single()
                    .entries
                    .map { it.activity.title },
            ).containsExactly("Workout")
        }

    @Test
    fun `moves between days and back to today`() =
        runTest {
            val viewModel = observed(agendaViewModel())

            viewModel.onEvent(AgendaEvent.NextPeriod)
            assertThat(
                viewModel.uiState.value.days
                    .single()
                    .date,
            ).isEqualTo(wednesday.plusDays(1))

            viewModel.onEvent(AgendaEvent.PreviousPeriod)
            viewModel.onEvent(AgendaEvent.PreviousPeriod)
            assertThat(
                viewModel.uiState.value.days
                    .single()
                    .date,
            ).isEqualTo(wednesday.minusDays(1))

            viewModel.onEvent(AgendaEvent.GoToToday)
            assertThat(
                viewModel.uiState.value.days
                    .single()
                    .date,
            ).isEqualTo(wednesday)
        }

    @Test
    fun `the week view covers the locale's week, empty days included`() =
        runTest {
            createActivity("Gym", RecurrenceRule.Weekly(setOf(DayOfWeek.FRIDAY)))
            val viewModel = observed(agendaViewModel())

            viewModel.onEvent(AgendaEvent.ModeChanged(AgendaMode.WEEK))

            val days = viewModel.uiState.value.days
            assertThat(days.map { it.date.dayOfWeek }).containsExactlyElementsIn(DayOfWeek.entries).inOrder()
            assertThat(days.first().date).isEqualTo(LocalDate.of(2026, 12, 7))
            assertThat(
                days.filter { it.entries.isNotEmpty() }.map { it.date.dayOfWeek },
            ).containsExactly(DayOfWeek.FRIDAY)
        }

    @Test
    fun `the month view covers whole weeks around the month and moves by months`() =
        runTest {
            val viewModel = observed(agendaViewModel())

            viewModel.onEvent(AgendaEvent.ModeChanged(AgendaMode.MONTH))

            // December 2026 starts on a Tuesday and ends on a Thursday: Monday Nov 30 to Sunday Jan 3.
            val days = viewModel.uiState.value.days
            assertThat(days.first().date).isEqualTo(LocalDate.of(2026, 11, 30))
            assertThat(days.last().date).isEqualTo(LocalDate.of(2027, 1, 3))
            assertThat(days).hasSize(35)
            assertThat(viewModel.uiState.value.isShowingToday).isTrue()

            viewModel.onEvent(AgendaEvent.NextPeriod)
            assertThat(viewModel.uiState.value.selection.month).isEqualTo(YearMonth.of(2027, 1))
            // January's grid still shows the last days of December, but today's month is not on screen.
            assertThat(viewModel.uiState.value.isShowingToday).isFalse()
        }

    @Test
    fun `opening a day from the week or month shows it in the day view`() =
        runTest {
            val viewModel = observed(agendaViewModel())
            viewModel.onEvent(AgendaEvent.ModeChanged(AgendaMode.MONTH))

            viewModel.onEvent(AgendaEvent.OpenDay(LocalDate.of(2026, 12, 24)))

            val state = viewModel.uiState.value
            assertThat(state.selection).isEqualTo(AgendaSelection(AgendaMode.DAY, LocalDate.of(2026, 12, 24)))
            assertThat(state.days.map { it.date }).containsExactly(LocalDate.of(2026, 12, 24))
        }

    @Test
    fun `marking an occurrence done updates the agenda`() =
        runTest {
            val workout = createActivity("Workout", RecurrenceRule.Daily)
            val viewModel = observed(agendaViewModel())
            val key = OccurrenceKey(workout.id, wednesday)

            viewModel.onEvent(AgendaEvent.StatusChanged(key, OccurrenceStatus.DONE))

            assertThat(statuses.stored).containsExactly(key, OccurrenceStatus.DONE)
            assertThat(
                viewModel.uiState.value.days
                    .single()
                    .entries
                    .single()
                    .status,
            ).isEqualTo(OccurrenceStatus.DONE)
        }

    @Test
    fun `a failed update is reported and can be dismissed`() =
        runTest {
            val workout = createActivity("Workout", RecurrenceRule.Daily)
            val viewModel = observed(agendaViewModel())
            statuses.failure = IOException("disk full")

            viewModel.onEvent(AgendaEvent.StatusChanged(OccurrenceKey(workout.id, wednesday), OccurrenceStatus.SKIPPED))
            assertThat(viewModel.uiState.value.message).isEqualTo(AgendaMessage.UPDATE_FAILED)

            viewModel.onEvent(AgendaEvent.MessageShown)
            assertThat(viewModel.uiState.value.message).isNull()
        }

    @Test
    fun `the agenda lists the projects that overlap the period`() =
        runTest {
            projects.create(ProjectDraft("Launch", ActivityColor.RED, wednesday.minusDays(3), wednesday))
            projects.create(ProjectDraft("Later", ActivityColor.BLUE, wednesday.plusDays(1), wednesday.plusDays(4)))
            val viewModel = observed(agendaViewModel())

            assertThat(
                viewModel.uiState.value.projects
                    .map { it.name },
            ).containsExactly("Launch")
        }

    private suspend fun createActivity(
        title: String,
        rule: RecurrenceRule,
    ) = activities.create(
        ActivityDraft(
            title = title,
            schedule = Schedule(rule, wednesday.minusDays(7)),
            timeBox = TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
        ),
    )

    private fun agendaViewModel() =
        AgendaViewModel(ObserveAgenda(activities, statuses, projects), statuses, clock, mondayFirst)

    /** `uiState` only runs while collected (WhileSubscribed), as on screen; the collector stops with the test. */
    private fun TestScope.observed(viewModel: AgendaViewModel): AgendaViewModel =
        viewModel.apply { uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler)) }
}
