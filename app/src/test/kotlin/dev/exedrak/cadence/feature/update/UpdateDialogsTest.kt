package dev.exedrak.cadence.feature.update

import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.update.UpdateFailure
import dev.exedrak.cadence.core.update.UpdateProgress
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class UpdateDialogsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<UpdateEvent>()
    private val opened = mutableListOf<Intent>()

    @Test
    fun `the banner offers the new version and can be closed`() {
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) {
                UpdateBannerCard(
                    update = previewUpdate,
                    onUpdate = { events += UpdateEvent.Install(previewUpdate) },
                    onLater = { events += UpdateEvent.Dismiss(previewUpdate) },
                )
            }
        }

        composeRule.onNodeWithText("Cadence 0.3.0 is available").assertExists()
        composeRule.onNodeWithText("Later").performClick()
        composeRule.onNodeWithText("Update").performClick()

        assertThat(events)
            .containsExactly(UpdateEvent.Dismiss(previewUpdate), UpdateEvent.Install(previewUpdate))
            .inOrder()
    }

    @Test
    fun `a download shows its progress and can be cancelled`() {
        show(UpdateProgress.Downloading(previewUpdate, 0.42f))

        composeRule.onNodeWithText("Updating to 0.3.0").assertExists()
        composeRule.onNodeWithText("Downloading… 42%").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()

        assertThat(events).containsExactly(UpdateEvent.Cancel)
    }

    @Test
    fun `without the permission the dialog leads to the system setting`() {
        val settings = Intent("allow")
        show(UpdateProgress.NeedsPermission(previewUpdate, settings))

        composeRule.onNodeWithText("Allow").performClick()

        assertThat(opened).containsExactly(settings)
    }

    @Test
    fun `a failed download can be retried but an untrusted file cannot`() {
        show(UpdateProgress.Failed(previewUpdate, UpdateFailure.DOWNLOAD))
        composeRule.onNodeWithText("Try again").performClick()
        assertThat(events).containsExactly(UpdateEvent.Install(previewUpdate))
    }

    @Test
    fun `an untrusted file explains why and offers no retry`() {
        show(UpdateProgress.Failed(previewUpdate, UpdateFailure.NOT_TRUSTED))

        composeRule.onNodeWithText("isn’t a valid Cadence update", substring = true).assertExists()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
    }

    private fun show(progress: UpdateProgress) {
        composeRule.setContent {
            CadenceTheme(dynamicColor = false) {
                UpdateProgressDialog(progress, onEvent = { events += it }, onOpenSettings = { opened += it })
            }
        }
    }
}
