package dev.exedrak.cadence.feature.reminders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class ReminderStatusCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var fixes = 0
    private var dismissals = 0

    private fun show(issue: ReminderIssue) {
        composeRule.setContent {
            CadenceTheme { ReminderStatusCard(issue = issue, onFix = { fixes++ }, onDismiss = { dismissals++ }) }
        }
    }

    @Test
    fun `blocked notifications cannot be dismissed`() {
        show(ReminderIssue.NOTIFICATIONS_BLOCKED)

        composeRule.onNodeWithText("Reminders are off").assertIsDisplayed()
        composeRule.onNodeWithText("Not now").assertDoesNotExist()
        composeRule.onNodeWithText("Allow").performClick()

        assertThat(fixes).isEqualTo(1)
    }

    @Test
    fun `the battery tip offers settings or not now`() {
        show(ReminderIssue.BATTERY_RESTRICTED)

        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText("Open settings").performClick()

        assertThat(dismissals).isEqualTo(1)
        assertThat(fixes).isEqualTo(1)
    }
}
