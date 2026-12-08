package dev.exedrak.cadence.feature.settings

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.update.UpdateProgress
import dev.exedrak.cadence.feature.update.UpdateEvent
import dev.exedrak.cadence.feature.update.UpdateUiState
import dev.exedrak.cadence.feature.update.previewUpdate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<UpdateEvent>()
    private val upToDate = UpdateUiState(supported = true, installedVersion = "0.2.0")

    @Test
    fun `the automatic check can be turned off and the installed version is shown`() {
        show(upToDate)

        composeRule.onNode(isToggleable()).assertIsOn().performClick()
        composeRule.onNodeWithText("0.2.0").assertExists()

        assertThat(events).containsExactly(UpdateEvent.AutoCheckChanged(false))
    }

    @Test
    fun `a manual check reports its result`() {
        show(upToDate.copy(autoCheck = false, progress = UpdateProgress.UpToDate))

        composeRule.onNode(isToggleable()).assertIsOff()
        composeRule.onNodeWithText("You have the latest version.").assertExists()
        composeRule.onNodeWithText("Check now").performClick()

        assertThat(events).containsExactly(UpdateEvent.CheckNow)
    }

    @Test
    fun `an available version shows its notes and installs`() {
        show(upToDate.copy(available = previewUpdate))

        composeRule.onNodeWithText("Cadence 0.3.0 is available").assertExists()
        composeRule.onNodeWithText("• Cadence finds and installs its own updates.", substring = true).assertExists()
        composeRule.onNodeWithText("Update").performScrollTo().performClick()

        assertThat(events).containsExactly(UpdateEvent.Install(previewUpdate))
    }

    @Test
    fun `builds that can't update themselves say so and offer no controls`() {
        show(UpdateUiState(supported = false, installedVersion = "0.2.0"))

        composeRule.onNodeWithText("This build can’t update itself", substring = true).assertExists()
        composeRule.onNodeWithText("Check now").assertDoesNotExist()
        composeRule.onNode(isToggleable()).assertDoesNotExist()
    }

    private fun show(state: UpdateUiState) {
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) { SettingsScreen(state, onEvent = { events += it }, onBack = {}) }
        }
    }
}
