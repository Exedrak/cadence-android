package dev.exedrak.cadence.feature.update

import androidx.compose.ui.text.font.FontWeight
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun `changelog markdown becomes plain text with bullets and bold headings`() {
        val notes =
            "\nInstalls over 0.2.0.\n\n### Added\n\n- Cadence updates itself.\n  - Nested `item` with a " +
                "[link](https://example.com).\n- **Settings** screen.\n\n"

        val text = releaseNotesText(notes)

        assertThat(text.text).isEqualTo(
            "Installs over 0.2.0.\n\nAdded\n• Cadence updates itself.\n  • Nested item with a link.\n• Settings screen.",
        )
        val bold = text.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertThat(text.text.substring(bold.start, bold.end)).isEqualTo("Added")
    }
}
