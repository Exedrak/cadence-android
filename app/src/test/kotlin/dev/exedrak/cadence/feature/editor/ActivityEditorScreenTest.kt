package dev.exedrak.cadence.feature.editor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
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
        show(blankState.copy(form = blankState.form.withRepeat(RepeatKind.WEEKLY)))

        composeRule.onNodeWithText("Mon").assertIsDisplayed()
        composeRule.onNodeWithText("Sun").assertIsDisplayed()
        composeRule.onNodeWithText("Wed").performClick()

        assertThat(events).containsExactly(EditorEvent.WeekdayToggled(DayOfWeek.WEDNESDAY))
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
