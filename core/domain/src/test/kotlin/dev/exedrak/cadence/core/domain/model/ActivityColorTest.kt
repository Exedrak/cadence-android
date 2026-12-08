package dev.exedrak.cadence.core.domain.model

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.testing.activity
import org.junit.jupiter.api.Test

class ActivityColorTest {
    @Test
    fun `suggests the first color when there are no activities`() {
        assertThat(ActivityColor.suggestedFor(emptyList())).isEqualTo(ActivityColor.TEAL)
    }

    @Test
    fun `suggests the first unused color in palette order`() {
        val existing =
            listOf(
                activity(id = 1).copy(color = ActivityColor.TEAL),
                activity(id = 2).copy(color = ActivityColor.INDIGO),
            )

        assertThat(ActivityColor.suggestedFor(existing)).isEqualTo(ActivityColor.BLUE)
    }

    @Test
    fun `once every color is used, suggests the least used one`() {
        val existing =
            ActivityColor.entries.mapIndexed { index, color -> activity(id = index.toLong()).copy(color = color) } +
                activity(id = 100).copy(color = ActivityColor.TEAL)

        assertThat(ActivityColor.suggestedFor(existing)).isEqualTo(ActivityColor.BLUE)
    }
}
