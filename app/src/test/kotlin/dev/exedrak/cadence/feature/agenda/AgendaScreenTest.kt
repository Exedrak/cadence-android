package dev.exedrak.cadence.feature.agenda

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import java.time.temporal.WeekFields
import java.util.Locale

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
    fun `the week shows every day's blocks in columns and a day header opens that day`() {
        showWeek(listOf(deepWork, sync))

        // The US week runs Sunday Dec 6 to Saturday Dec 12; the activity starts on Wednesday Dec 9.
        composeRule.onAllNodesWithContentDescription("Deep work", substring = true).assertCountEquals(4)
        composeRule.onNodeWithContentDescription("Friday, December 11").performClick()

        assertThat(events).containsExactly(AgendaEvent.OpenDay(LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun `the month lists each day's blocks and a day opens it`() {
        showMonth(listOf(deepWork, sync))

        composeRule.onNodeWithText("December 2026").assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription("Wednesday, December 9: Deep work, Team sync")
            .assertIsDisplayed()
            .performClick()

        assertThat(events).containsExactly(AgendaEvent.OpenDay(today))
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

    private fun show(activities: List<Activity>) = showPeriod(activities, AgendaMode.DAY)

    private fun showWeek(activities: List<Activity>) = showPeriod(activities, AgendaMode.WEEK)

    private fun showMonth(activities: List<Activity>) = showPeriod(activities, AgendaMode.MONTH)

    private fun showPeriod(
        activities: List<Activity>,
        mode: AgendaMode,
    ) {
        val selection = AgendaSelection(mode, today)
        val weekFields = WeekFields.of(Locale.US)
        val days =
            generateSequence(selection.firstDay(weekFields)) { it.plusDays(1) }
                .takeWhile { !it.isAfter(selection.lastDay(weekFields)) }
                .map { date ->
                    AgendaDay(date, buildAgenda(activities, emptyMap(), date, date, ZoneId.of("America/Bogota")))
                }.toList()
        val state = AgendaUiState(selection = selection, today = today, days = days, isLoading = false)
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
