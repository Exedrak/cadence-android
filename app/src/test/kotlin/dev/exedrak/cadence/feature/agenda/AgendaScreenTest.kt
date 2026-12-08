package dev.exedrak.cadence.feature.agenda

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.agenda.buildAgenda
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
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
class AgendaScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)
    private val events = mutableListOf<AgendaEvent>()
    private val edited = mutableListOf<ActivityId>()

    private val deepWork = activity(1, "Deep work", LocalTime.of(9, 0), 120)
    private val sync = activity(2, "Team sync", LocalTime.of(10, 0), 30)

    @Test
    fun `shows today's entries with their conflicts`() {
        show(listOf(deepWork, sync))

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Deep work").assertIsDisplayed()
        composeRule.onAllNodesWithTextCount("Overlaps another block", expected = 2)
    }

    @Test
    fun `screen readers hear the time range as one phrase`() {
        show(listOf(deepWork))

        composeRule.onNodeWithContentDescription("9:00 AM to 11:00 AM").assertExists()
    }

    @Test
    fun `checking an entry marks it as done`() {
        show(listOf(deepWork))

        composeRule.onNodeWithContentDescription("Done: Deep work").performClick()

        assertThat(events).containsExactly(AgendaEvent.StatusChanged(key(deepWork), OccurrenceStatus.DONE))
    }

    @Test
    fun `the actions sheet can skip this occurrence or open the editor`() {
        show(listOf(deepWork))

        composeRule.onNodeWithText("Deep work").performClick()
        composeRule.onNodeWithText("Skip this time").performClick()
        assertThat(events).containsExactly(AgendaEvent.StatusChanged(key(deepWork), OccurrenceStatus.SKIPPED))

        composeRule.onNodeWithText("Deep work").performClick()
        composeRule.onNodeWithText("Edit activity").performClick()
        assertThat(edited).containsExactly(deepWork.id)
    }

    @Test
    fun `an empty day says so`() {
        show(emptyList())

        composeRule.onNodeWithText("Nothing planned.").assertIsDisplayed()
    }

    private fun show(activities: List<Activity>) {
        val entries = buildAgenda(activities, emptyMap(), today, today, ZoneId.of("America/Bogota"))
        val state =
            AgendaUiState(
                selection = AgendaSelection(AgendaMode.DAY, today),
                today = today,
                days = listOf(AgendaDay(today, entries)),
                isLoading = false,
            )
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) {
                AgendaScreen(
                    state = state,
                    onEvent = { events += it },
                    onCreateActivity = {},
                    onEditActivity = { edited += it },
                )
            }
        }
    }

    private fun ComposeContentTestRule.onAllNodesWithTextCount(
        text: String,
        expected: Int,
    ) {
        assertThat(onAllNodes(hasText(text)).fetchSemanticsNodes()).hasSize(expected)
    }

    private fun key(activity: Activity) = OccurrenceKey(activity.id, today)

    private fun activity(
        id: Long,
        title: String,
        start: LocalTime,
        minutes: Long,
    ) = Activity(
        ActivityId(id),
        title,
        Schedule(RecurrenceRule.Daily, today),
        TimeBox(start, Duration.ofMinutes(minutes)),
    )
}
