package dev.exedrak.cadence.core.domain.alerts

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.ReminderOffset.Companion.AT_START
import dev.exedrak.cadence.core.domain.model.ReminderOffset.Companion.minutesBefore
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.at
import org.junit.jupiter.api.Test
import java.time.Duration

class DueRemindersTest {
    private val workout =
        activity(id = 1, title = "Workout", start = "09:00", reminders = setOf(AT_START, minutesBefore(10)))

    @Test
    fun `alertsBetween excludes the lower bound and includes the upper one`() {
        val alerts = workout.alertsBetween(after = at(MONDAY, "08:50"), upTo = at(MONDAY, "09:00"))

        assertThat(alerts.map { it.offset }).containsExactly(AT_START)
    }

    @Test
    fun `alertsBetween finds a 24-hour reminder for tomorrow`() {
        val early = activity(start = "07:00", reminders = setOf(ReminderOffset(Duration.ofHours(24))))

        val alerts = early.alertsBetween(after = at(MONDAY, "06:00"), upTo = at(MONDAY, "08:00"))

        assertThat(alerts.map { it.occurrenceDate }).containsExactly(MONDAY.plusDays(1))
    }

    @Test
    fun `an empty or inverted window has no alerts`() {
        assertThat(workout.alertsBetween(at(MONDAY, "09:00"), at(MONDAY, "09:00"))).isEmpty()
        assertThat(workout.alertsBetween(at(MONDAY, "10:00"), at(MONDAY, "08:00"))).isEmpty()
    }

    @Test
    fun `shows a due reminder with its occurrence`() {
        val due = dueReminders(listOf(workout), emptyMap(), at(MONDAY, "08:45"), at(MONDAY, "08:51")).single()

        assertThat(due.key).isEqualTo(OccurrenceKey(ActivityId(1), MONDAY))
        assertThat(due.title).isEqualTo("Workout")
        assertThat(due.interval.start).isEqualTo(at(MONDAY, "09:00"))
        assertThat(due.offset).isEqualTo(minutesBefore(10))
    }

    @Test
    fun `one reminder per occurrence, the most recent one`() {
        val due = dueReminders(listOf(workout), emptyMap(), at(MONDAY, "08:00"), at(MONDAY, "09:05")).single()

        assertThat(due.offset).isEqualTo(AT_START)
    }

    @Test
    fun `done and skipped occurrences stay silent`() {
        val tuesday = MONDAY.plusDays(1)
        val statuses =
            mapOf(
                OccurrenceKey(workout.id, MONDAY) to OccurrenceStatus.DONE,
                OccurrenceKey(workout.id, tuesday) to OccurrenceStatus.SKIPPED,
            )

        assertThat(dueReminders(listOf(workout), statuses, at(MONDAY, "08:00"), at(MONDAY, "09:30"))).isEmpty()
        assertThat(dueReminders(listOf(workout), statuses, at(tuesday, "08:00"), at(tuesday, "09:30"))).isEmpty()
    }

    @Test
    fun `occurrences that have ended stay silent`() {
        // The block runs 09:00–10:00; catching up at 10:00 is too late.
        assertThat(dueReminders(listOf(workout), emptyMap(), at(MONDAY, "08:00"), at(MONDAY, "10:00"))).isEmpty()
    }

    @Test
    fun `sorted by occurrence start`() {
        val reading = activity(id = 2, title = "Reading", start = "08:30", reminders = setOf(AT_START))

        val due = dueReminders(listOf(workout, reading), emptyMap(), at(MONDAY, "08:00"), at(MONDAY, "09:00"))

        assertThat(due.map { it.title }).containsExactly("Reading", "Workout").inOrder()
    }
}
