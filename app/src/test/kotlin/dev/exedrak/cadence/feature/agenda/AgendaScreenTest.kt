package dev.exedrak.cadence.feature.agenda

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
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
    fun `the day timeline shows each block with its time and conflicts`() {
        show(listOf(deepWork, sync))

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        // Screen readers hear each block as one phrase: title, time range, then any warning.
        composeRule
            .onNodeWithContentDescription("Deep work, 9:00 AM to 11:00 AM, Overlaps another block")
            .assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription("Team sync, 10:00 AM to 10:30 AM, Overlaps another block")
            .assertIsDisplayed()
    }

    @Test
    fun `the timeline opens scrolled to the first block of the day`() {
        show(listOf(activity(3, "Evening run", LocalTime.of(21, 0), 45)))

        composeRule.onNodeWithContentDescription("Evening run", substring = true).assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a block can be marked done without opening it`() {
        show(listOf(deepWork))

        composeRule
            .onNodeWithContentDescription("Deep work", substring = true)
            .performCustomAccessibilityActionWithLabel("Mark as done")

        assertThat(events).containsExactly(AgendaEvent.StatusChanged(key(deepWork), OccurrenceStatus.DONE))
    }

    @Test
    fun `the week list checks an entry as done`() {
        show(listOf(deepWork), mode = AgendaMode.WEEK)

        composeRule.onNodeWithContentDescription("Done: Deep work").performClick()

        assertThat(events).containsExactly(AgendaEvent.StatusChanged(key(deepWork), OccurrenceStatus.DONE))
    }

    @Test
    fun `the actions sheet can skip this occurrence or open the editor`() {
        show(listOf(deepWork))
        val block = composeRule.onNodeWithContentDescription("Deep work", substring = true)

        block.performClick()
        composeRule.onNodeWithText("Skip this time").performClick()
        assertThat(events).containsExactly(AgendaEvent.StatusChanged(key(deepWork), OccurrenceStatus.SKIPPED))

        block.performClick()
        composeRule.onNodeWithText("Edit activity").performClick()
        assertThat(edited).containsExactly(deepWork.id)
    }

    @Test
    fun `an empty day says so`() {
        show(emptyList())

        composeRule.onNodeWithText("Nothing planned.").assertIsDisplayed()
    }

    private fun show(
        activities: List<Activity>,
        mode: AgendaMode = AgendaMode.DAY,
    ) {
        val entries = buildAgenda(activities, emptyMap(), today, today, ZoneId.of("America/Bogota"))
        val state =
            AgendaUiState(
                selection = AgendaSelection(mode, today),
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
