package dev.exedrak.cadence.feature.stats

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.stats.statsOverview
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.WeekFields
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class StatsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 9)
    private val workout =
        Activity(
            ActivityId(1),
            "Workout",
            Schedule(RecurrenceRule.Daily, today.minusDays(9)),
            TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
        )

    @Test
    fun `shows the recent completion, the weekly chart as text and each activity's streak`() {
        // Done on the 6 days before today, missed the 3 before that.
        val statuses = (1L..6L).associate { OccurrenceKey(workout.id, today.minusDays(it)) to OccurrenceStatus.DONE }
        val overview = statsOverview(listOf(workout), statuses, today, WeekFields.of(Locale.US))
        composeRule.setContent { CadenceTheme(dynamicColor = false) { StatsScreen(StatsUiState.Loaded(overview)) } }

        composeRule.onNodeWithText("67%").assertIsDisplayed()
        composeRule.onNodeWithText("6 of 9 done").assertIsDisplayed()
        composeRule
            // Nov 30 to Dec 2 were missed and Dec 3 to 5 done; this week so far is all done.
            .onNodeWithContentDescription("week of Nov 29, 50%; week of Dec 6, 100%", substring = true)
            .assertExists()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Streak of 6 · best 6"))
        composeRule.onNodeWithText("Streak of 6 · best 6").assertIsDisplayed()
    }

    @Test
    fun `with no recurring activity it explains how to get stats`() {
        val overview = statsOverview(emptyList(), emptyMap(), today, WeekFields.of(Locale.US))
        composeRule.setContent { CadenceTheme(dynamicColor = false) { StatsScreen(StatsUiState.Loaded(overview)) } }

        composeRule.onNodeWithText("No stats yet").assertIsDisplayed()
    }
}
