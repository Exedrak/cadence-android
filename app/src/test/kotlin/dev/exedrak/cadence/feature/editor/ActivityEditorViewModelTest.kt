package dev.exedrak.cadence.feature.editor

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.domain.testing.FakeProjectRepository
import dev.exedrak.cadence.navigation.ActivityEditorDestination
import dev.exedrak.cadence.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ActivityEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val clock = Clock.fixed(Instant.parse("2026-12-07T15:00:00Z"), ZoneId.of("America/Bogota"))
    private val repository = FakeActivityRepository()
    private val projects = FakeProjectRepository(activities = repository)

    @Test
    fun `a new activity starts from a blank form dated today`() {
        val state = newEditor().uiState.value

        assertThat(state.isNew).isTrue()
        assertThat(state.isLoading).isFalse()
        assertThat(state.form.startDate).isEqualTo(today)
    }

    @Test
    fun `a new activity suggests the least used color, and the chosen one is saved`() =
        runTest {
            repository.create(draft("Read").copy(color = ActivityColor.TEAL))
            val viewModel = newEditor()

            assertThat(viewModel.uiState.value.form.color).isEqualTo(ActivityColor.BLUE)

            viewModel.onEvent(EditorEvent.TitleChanged("Workout"))
            viewModel.onEvent(EditorEvent.ColorSelected(ActivityColor.AMBER))
            viewModel.onEvent(EditorEvent.Save)

            assertThat(repository.stored.last().color).isEqualTo(ActivityColor.AMBER)
        }

    @Test
    fun `an existing activity keeps its own color`() =
        runTest {
            val id = repository.create(draft("Read").copy(color = ActivityColor.PINK)).id

            assertThat(
                editorFor(id)
                    .uiState.value.form.color,
            ).isEqualTo(ActivityColor.PINK)
        }

    @Test
    fun `errors stay hidden until the first save attempt, then track every edit`() {
        val viewModel = newEditor()
        assertThat(viewModel.uiState.value.errors).isEmpty()

        viewModel.onEvent(EditorEvent.Save)
        assertThat(viewModel.uiState.value.errors).containsExactly(FormError.BLANK_TITLE)
        assertThat(repository.stored).isEmpty()

        viewModel.onEvent(EditorEvent.TitleChanged("Workout"))
        assertThat(viewModel.uiState.value.errors).isEmpty()
    }

    @Test
    fun `saving a valid new activity creates it and finishes`() {
        val viewModel = newEditor()

        viewModel.onEvent(EditorEvent.TitleChanged("Workout"))
        viewModel.onEvent(EditorEvent.EndDateChanged(null))
        viewModel.onEvent(EditorEvent.RepeatChanged(RepeatKind.EVERY_N_DAYS))
        viewModel.onEvent(EditorEvent.IntervalChanged(3))
        viewModel.onEvent(EditorEvent.Save)

        assertThat(viewModel.uiState.value.isFinished).isTrue()
        val saved = repository.stored.single()
        assertThat(saved.title).isEqualTo("Workout")
        assertThat(saved.schedule.rule).isEqualTo(RecurrenceRule.EveryNDays(3))
    }

    @Test
    fun `an existing activity is loaded into the form and updated in place`() =
        runTest {
            val existing = repository.create(draft("Reading"))
            val viewModel = editorFor(existing.id)
            assertThat(viewModel.uiState.value.form.title).isEqualTo("Reading")
            assertThat(viewModel.uiState.value.isNew).isFalse()

            viewModel.onEvent(EditorEvent.TitleChanged("Reading before bed"))
            viewModel.onEvent(EditorEvent.DurationChanged(45))
            viewModel.onEvent(EditorEvent.Save)

            val updated = repository.stored.single()
            assertThat(updated.id).isEqualTo(existing.id)
            assertThat(updated.title).isEqualTo("Reading before bed")
            assertThat(updated.timeBox.duration).isEqualTo(Duration.ofMinutes(45))
        }

    @Test
    fun `opening an activity that no longer exists reports it and closes`() {
        val state = editorFor(ActivityId(404)).uiState.value

        assertThat(state.message).isEqualTo(EditorMessage.NOT_FOUND)
        assertThat(state.isFinished).isTrue()
    }

    @Test
    fun `a storage failure keeps the form open with an error message`() {
        val viewModel = newEditor()
        repository.failure = IOException("disk full")

        viewModel.onEvent(EditorEvent.TitleChanged("Workout"))
        viewModel.onEvent(EditorEvent.Save)

        assertThat(viewModel.uiState.value.message).isEqualTo(EditorMessage.SAVE_FAILED)
        assertThat(viewModel.uiState.value.isFinished).isFalse()
        assertThat(viewModel.uiState.value.isSaving).isFalse()

        viewModel.onEvent(EditorEvent.MessageShown)
        assertThat(viewModel.uiState.value.message).isNull()
    }

    @Test
    fun `deleting an existing activity removes it and finishes`() =
        runTest {
            val existing = repository.create(draft("Reading"))
            val viewModel = editorFor(existing.id)

            viewModel.onEvent(EditorEvent.Delete)

            assertThat(repository.stored).isEmpty()
            assertThat(viewModel.uiState.value.isFinished).isTrue()
        }

    @Test
    fun `a new task happens once, in its project's color, on today when the project is running`() =
        runTest {
            val launch =
                projects.create(
                    ProjectDraft("Launch", ActivityColor.RED, today.minusDays(2), today.plusDays(5)),
                )
            val viewModel = newTaskEditor(launch.id)

            val form = viewModel.uiState.value.form
            assertThat(viewModel.uiState.value.projectName).isEqualTo("Launch")
            assertThat(form.isTask).isTrue()
            assertThat(form.repeat).isEqualTo(RepeatKind.ONCE)
            assertThat(form.color).isEqualTo(ActivityColor.RED)
            assertThat(form.startDate).isEqualTo(today)

            viewModel.onEvent(EditorEvent.TitleChanged("Write the post"))
            viewModel.onEvent(EditorEvent.Save)

            val saved = repository.stored.single()
            assertThat(saved.projectId).isEqualTo(launch.id)
            assertThat(saved.schedule).isEqualTo(Schedule(RecurrenceRule.Once, today))
        }

    @Test
    fun `a task of a project that has not started yet defaults to its first day`() =
        runTest {
            val later =
                projects.create(
                    ProjectDraft("Move", ActivityColor.BLUE, today.plusDays(10), today.plusDays(20)),
                )

            assertThat(
                newTaskEditor(later.id)
                    .uiState.value.form.startDate,
            ).isEqualTo(today.plusDays(10))
        }

    @Test
    fun `an existing task opens with its project's name and current color`() =
        runTest {
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, today, today.plusDays(5)))
            val task =
                repository.create(
                    ActivityDraft(
                        title = "Write the post",
                        schedule = Schedule(RecurrenceRule.Once, today.plusDays(1)),
                        timeBox = TimeBox(LocalTime.of(10, 0), Duration.ofMinutes(60)),
                        color = ActivityColor.GREEN,
                        projectId = launch.id,
                    ),
                )

            val state = editorFor(task.id).uiState.value

            assertThat(state.projectName).isEqualTo("Launch")
            assertThat(state.form.color).isEqualTo(ActivityColor.RED)
            assertThat(state.form.repeat).isEqualTo(RepeatKind.ONCE)
        }

    private fun newEditor() = ActivityEditorViewModel(SavedStateHandle(), repository, projects, clock)

    private fun newTaskEditor(projectId: ProjectId) =
        ActivityEditorViewModel(
            SavedStateHandle(mapOf(ActivityEditorDestination.ARG_PROJECT_ID to projectId.value)),
            repository,
            projects,
            clock,
        )

    private fun editorFor(id: ActivityId) =
        ActivityEditorViewModel(
            SavedStateHandle(mapOf(ActivityEditorDestination.ARG_ACTIVITY_ID to id.value)),
            repository,
            projects,
            clock,
        )

    private fun draft(title: String) =
        ActivityDraft(
            title = title,
            schedule = Schedule(RecurrenceRule.Daily, today),
            timeBox = TimeBox(LocalTime.of(21, 0), Duration.ofMinutes(30)),
        )
}
