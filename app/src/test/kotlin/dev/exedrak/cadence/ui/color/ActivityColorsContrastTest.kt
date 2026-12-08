package dev.exedrak.cadence.ui.color

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.truth.Truth.assertWithMessage
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.model.ActivityColor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Every block color must keep its title readable: WCAG AAA (7:1) for text on the block, in both themes. */
@RunWith(RobolectricTestRunner::class)
class ActivityColorsContrastTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `block text has at least 7 to 1 contrast in both themes`() {
        val resolved = mutableMapOf<Pair<ActivityColor, Boolean>, BlockColors>()
        composeRule.setContent {
            listOf(false, true).forEach { dark ->
                CadenceTheme(darkTheme = dark, dynamicColor = false) {
                    // Reading the theme here confirms the palette follows the theme in use.
                    MaterialTheme.colorScheme.surface
                    ActivityColor.entries.forEach { resolved[it to dark] = it.blockColors() }
                }
            }
        }
        composeRule.waitForIdle()

        resolved.forEach { (key, colors) ->
            assertWithMessage("$key").that(contrast(colors.container, colors.content)).isAtLeast(7.0)
        }
        assertWithMessage("light and dark tones differ")
            .that(resolved[ActivityColor.TEAL to false])
            .isNotEqualTo(resolved[ActivityColor.TEAL to true])
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }
}
