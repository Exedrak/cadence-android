package dev.exedrak.cadence.feature.projects

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.project.ObserveProjects
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.domain.testing.FakeOccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.testing.FakeProjectRepository
import dev.exedrak.cadence.navigation.ProjectDetailDestination
import dev.exedrak.cadence.navigation.ProjectEditorDestination
import dev.exedrak.cadence.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ProjectViewModelsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 7)
    private val clock = Clock.fixed(Instant.parse("2026-12-07T15:00:00Z"), ZoneId.of("America/Bogota"))
    private val activities = FakeActivityRepository()
    private val statuses = FakeOccurrenceStatusRepository()
    private val projects = FakeProjectRepository(activities = activities)
    private val observeProjects = ObserveProjects(projects, activities, statuses)

    @Test
    fun `a new project runs two weeks from today and creating it reports its id`() =
        runTest {
            val editor = ProjectEditorViewModel(SavedStateHandle(), projects, clock)
            assertThat(editor.uiState.value.form.startDate).isEqualTo(today)
            assertThat(editor.uiState.value.form.endDate).isEqualTo(today.plusDays(13))

            editor.onEvent(ProjectEditorEvent.Save)
            assertThat(editor.uiState.value.errors).containsExactly(ProjectFormError.BLANK_NAME)

            editor.onEvent(ProjectEditorEvent.NameChanged("  Launch  "))
            editor.onEvent(ProjectEditorEvent.Save)

            val created = projects.stored.single()
            assertThat(created.name).isEqualTo("Launch")
            assertThat(editor.uiState.value.result).isEqualTo(ProjectEditorResult.Created(created.id))
        }

    @Test
    fun `moving the start keeps the project's length`() {
        val form = ProjectForm(startDate = today, endDate = today.plusDays(4))

        val moved = form.withStartDate(today.plusDays(10))

        assertThat(moved.endDate).isEqualTo(today.plusDays(14))
    }

    @Test
    fun `deleting a project removes its tasks`() =
        runTest {
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, today, today.plusDays(3)))
            activities.create(task(launch.id))
            val editor =
                ProjectEditorViewModel(
                    SavedStateHandle(mapOf(ProjectEditorDestination.ARG_PROJECT_ID to launch.id.value)),
                    projects,
                    clock,
                )
            assertThat(editor.uiState.value.form.name).isEqualTo("Launch")

            editor.onEvent(ProjectEditorEvent.Delete)

            assertThat(editor.uiState.value.result).isEqualTo(ProjectEditorResult.Deleted)
            assertThat(projects.stored).isEmpty()
            assertThat(activities.stored).isEmpty()
        }

    @Test
    fun `checking a task off marks it done and moves the progress`() =
        runTest {
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, today, today.plusDays(3)))
            val step = activities.create(task(launch.id))
            val detail =
                ProjectDetailViewModel(
                    SavedStateHandle(mapOf(ProjectDetailDestination.ARG_PROJECT_ID to launch.id.value)),
                    observeProjects,
                    statuses,
                )
            detail.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
            val loaded = detail.uiState.value as ProjectDetailUiState.Loaded

            detail.onEvent(ProjectDetailEvent.TaskToggled(loaded.overview.tasks.single()))

            assertThat(statuses.observeBetween(today, today.plusDays(3)).first())
                .containsExactly(OccurrenceKey(step.id, today.plusDays(1)), OccurrenceStatus.DONE)
            assertThat((detail.uiState.value as ProjectDetailUiState.Loaded).overview.done).isEqualTo(1)
        }

    @Test
    fun `the detail closes once its project is gone`() =
        runTest {
            val launch = projects.create(ProjectDraft("Launch", ActivityColor.RED, today, today.plusDays(3)))
            val detail =
                ProjectDetailViewModel(
                    SavedStateHandle(mapOf(ProjectDetailDestination.ARG_PROJECT_ID to launch.id.value)),
                    observeProjects,
                    statuses,
                )
            detail.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            projects.delete(launch.id)

            assertThat(detail.uiState.value).isEqualTo(ProjectDetailUiState.Gone)
        }

    @Test
    fun `finished projects are listed after the current ones`() =
        runTest {
            projects.create(ProjectDraft("Done", ActivityColor.RED, today.minusDays(20), today.minusDays(1)))
            projects.create(ProjectDraft("Running", ActivityColor.BLUE, today.minusDays(2), today.plusDays(2)))
            val list = ProjectsViewModel(observeProjects, clock)
            list.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            val state = list.uiState.value as ProjectsUiState.Loaded
            assertThat(state.current.map { it.project.name }).containsExactly("Running")
            assertThat(state.finished.map { it.project.name }).containsExactly("Done")
        }

    private fun task(projectId: ProjectId) =
        ActivityDraft(
            title = "Write the post",
            schedule = Schedule(RecurrenceRule.Once, today.plusDays(1)),
            timeBox = TimeBox(LocalTime.of(10, 0), Duration.ofMinutes(60)),
            projectId = projectId,
        )
}
