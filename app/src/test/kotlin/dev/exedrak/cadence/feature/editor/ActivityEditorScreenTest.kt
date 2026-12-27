package dev.exedrak.cadence.feature.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.model.ActivityColor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class ActivityEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<EditorEvent>()
    private val blankState = EditorUiState(form = ActivityForm.new(LocalDate.of(2026, 12, 7)), isNew = true)

    @Test
    fun `typing a title and tapping save sends both events`() {
        show(blankState)

        composeRule.onNodeWithText("Title").performTextInput("Workout")
        composeRule.onNodeWithText("Save").performClick()

        assertThat(events).containsExactly(EditorEvent.TitleChanged("Workout"), EditorEvent.Save).inOrder()
    }

    @Test
    fun `validation errors are shown next to their fields`() {
        show(blankState.copy(errors = setOf(FormError.BLANK_TITLE)))

        composeRule.onNodeWithText("Give it a name").assertIsDisplayed()
    }

    @Test
    fun `weekly repetition shows a chip per weekday`() {
        show(blankState.copy(form = blankState.form.copy(endDate = null).withRepeat(RepeatKind.WEEKLY)))

        composeRule.onNodeWithText("Mon").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sun").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wed").performScrollTo().performClick()

        assertThat(events).containsExactly(EditorEvent.WeekdayToggled(DayOfWeek.WEDNESDAY))
    }

    @Test
    fun `a single-day activity has no repeat choice until its range grows`() {
        show(blankState)

        composeRule.onNodeWithText("Repeats").assertDoesNotExist()
        composeRule.onNodeWithText("Only on this day", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Keep repeating with no end date").performScrollTo().performClick()

        assertThat(events).containsExactly(EditorEvent.EndDateChanged(null))
    }

    @Test
    fun `the color picker marks the current color and reports a new choice`() {
        show(blankState)

        composeRule.onNodeWithContentDescription("Teal").assertIsSelected()
        composeRule.onNodeWithContentDescription("Amber").assertIsNotSelected().performClick()

        assertThat(events).containsExactly(EditorEvent.ColorSelected(ActivityColor.AMBER))
    }

    @Test
    fun `the delete action is only offered for existing activities`() {
        show(blankState)

        composeRule.onNodeWithText("Delete activity").assertDoesNotExist()
    }

    private fun show(state: EditorUiState) {
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) {
                ActivityEditorScreen(state = state, onEvent = { events += it }, onClose = {})
            }
        }
    }
}
