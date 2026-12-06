package dev.exedrak.cadence.core.domain.model

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.testing.activity
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Duration

class ActivityTest {
    @ParameterizedTest
    @ValueSource(strings = ["", "   "])
    fun `rejects a blank title`(title: String) {
        assertThrows<IllegalArgumentException> { activity(title = title) }
    }

    @Test
    fun `limits the title length`() {
        assertThat(activity(title = "a".repeat(Activity.MAX_TITLE_LENGTH)).title).hasLength(80)
        assertThrows<IllegalArgumentException> { activity(title = "a".repeat(Activity.MAX_TITLE_LENGTH + 1)) }
    }

    @Test
    fun `reminder offsets go from zero to 24 hours`() {
        assertThat(ReminderOffset.AT_START.beforeStart).isEqualTo(Duration.ZERO)
        assertThat(ReminderOffset(Duration.ofHours(24)).beforeStart).isEqualTo(ReminderOffset.MAX)
        assertThrows<IllegalArgumentException> { ReminderOffset(Duration.ofMinutes(-1)) }
        assertThrows<IllegalArgumentException> { ReminderOffset(Duration.ofHours(24).plusMinutes(1)) }
    }

    @Test
    fun `a draft enforces the same title rules`() {
        val saved = activity()

        assertThrows<IllegalArgumentException> {
            ActivityDraft(title = " ", schedule = saved.schedule, timeBox = saved.timeBox)
        }
    }

    @Test
    fun `a draft becomes an activity once it has an id`() {
        val saved = activity(id = 7)
        val draft = ActivityDraft(saved.title, saved.schedule, saved.timeBox, saved.reminders)

        assertThat(draft.withId(ActivityId(7))).isEqualTo(saved)
    }
}
