package dev.exedrak.cadence.feature.projects

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.agenda.buildAgenda
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.project.ProjectTask
import dev.exedrak.cadence.core.domain.project.projectOverviews
import dev.exedrak.cadence.feature.agenda.AgendaDay
import dev.exedrak.cadence.feature.agenda.AgendaMode
import dev.exedrak.cadence.feature.agenda.AgendaScreen
import dev.exedrak.cadence.feature.agenda.AgendaSelection
import dev.exedrak.cadence.feature.agenda.AgendaUiState
import dev.exedrak.cadence.feature.editor.ActivityEditorScreen
import dev.exedrak.cadence.feature.editor.ActivityForm
import dev.exedrak.cadence.feature.editor.EditorUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class ProjectScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)
    private val launch = Project(ProjectId(1), "Launch", ActivityColor.RED, today.minusDays(2), today.plusDays(3))
    private val post = task(10, "Write the post", today)
    private val video = task(11, "Record the video", today.plusDays(1))
    private val overview =
        projectOverviews(
            listOf(launch),
            listOf(post, video),
            mapOf(OccurrenceKey(post.id, today) to OccurrenceStatus.DONE),
        ).single()

    @Test
    fun `the list shows each project's dates and progress and opens it`() {
        val opened = mutableListOf<ProjectId>()
        setContent { ProjectsScreen(ProjectsUiState.Loaded(listOf(overview), emptyList()), {}, { opened += it }) }

        composeRule.onNodeWithText("Dec 7 – Dec 12").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("1 of 2 tasks done").assertIsDisplayed()
        composeRule.onNodeWithText("Launch").performClick()

        assertThat(opened).containsExactly(launch.id)
    }

    @Test
    fun `the detail checks a task off by name`() {
        val toggled = mutableListOf<ProjectTask>()
        setContent {
            ProjectDetailScreen(
                state = ProjectDetailUiState.Loaded(overview),
                onBack = {},
                onEditProject = {},
                onAddTask = {},
                onEditTask = {},
                onToggleTask = { toggled += it },
            )
        }

        composeRule.onNodeWithContentDescription("Done: Write the post").assertIsOn()
        composeRule.onNodeWithContentDescription("Done: Record the video").performClick()

        assertThat(toggled.map { it.activity.title }).containsExactly("Record the video")
    }

    @Test
    fun `a task's editor asks for a date but not a color or a repeat`() {
        setContent {
            ActivityEditorScreen(
                EditorUiState(form = ActivityForm.newTask(launch, today), isNew = true, projectName = "Launch"),
                {},
                {},
            )
        }

        composeRule.onNodeWithText("New task").assertIsDisplayed()
        composeRule.onNodeWithText("Part of Launch").assertIsDisplayed()
        composeRule.onNodeWithText("Date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Repeats").assertDoesNotExist()
        composeRule.onNodeWithText("Color").assertDoesNotExist()
    }

    @Test
    fun `the agenda shows a project as an all-day bar that opens it`() {
        val opened = mutableListOf<ProjectId>()
        val entries = buildAgenda(listOf(post), emptyMap(), today, today, ZoneId.of("America/Bogota"))
        val state =
            AgendaUiState(
                selection = AgendaSelection(AgendaMode.DAY, today),
                today = today,
                days = listOf(AgendaDay(today, entries)),
                projects = listOf(launch),
                isLoading = false,
            )
        setContent { AgendaScreen(state, {}, {}, {}, onOpenProject = { opened += it }) }

        composeRule.onNodeWithContentDescription("Project Launch, Dec 7 – Dec 12").performClick()

        assertThat(opened).containsExactly(launch.id)
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent { CadenceTheme(dynamicColor = false, content = content) }
    }

    private fun task(
        id: Long,
        title: String,
        date: LocalDate,
    ) = Activity(
        ActivityId(id),
        title,
        Schedule(RecurrenceRule.Once, date),
        TimeBox(LocalTime.of(10, 0), Duration.ofMinutes(60)),
        color = ActivityColor.RED,
        projectId = ProjectId(1),
    )
}
