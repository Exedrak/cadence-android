package dev.exedrak.cadence.feature.editor

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class ActivityFormTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val form = ActivityForm.new(today = monday).copy(title = "Workout")

    @Test
    fun `a new form starts today at the default time with an at-start reminder`() {
        val blank = ActivityForm.new(today = monday)

        assertThat(blank.startDate).isEqualTo(monday)
        assertThat(blank.startTime).isEqualTo(LocalTime.of(9, 0))
        assertThat(blank.reminderMinutes).containsExactly(0)
    }

    @Test
    fun `a valid form becomes a draft with a trimmed title`() {
        val draft = form.copy(title = "  Workout  ").validDraft()

        assertThat(draft.title).isEqualTo("Workout")
        assertThat(draft.schedule.rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(draft.timeBox.duration).isEqualTo(Duration.ofMinutes(30))
        assertThat(draft.reminders).containsExactly(ReminderOffset.AT_START)
    }

    @Test
    fun `each repeat kind maps to its recurrence rule`() {
        val form = form.copy(endDate = null)
        assertThat(
            form
                .withRepeat(RepeatKind.WEEKLY)
                .validDraft()
                .schedule.rule,
        ).isEqualTo(RecurrenceRule.Weekly(setOf(MONDAY)))
        assertThat(
            form
                .withRepeat(RepeatKind.EVERY_N_DAYS)
                .withIntervalDays(3)
                .validDraft()
                .schedule.rule,
        ).isEqualTo(RecurrenceRule.EveryNDays(3))
    }

    @Test
    fun `reports every problem at once`() {
        val invalid =
            form.copy(
                title = " ",
                repeat = RepeatKind.WEEKLY,
                weekdays = emptySet(),
                endDate = monday.minusDays(1),
            )

        assertThat(invalid.errors()).containsExactly(
            FormError.BLANK_TITLE,
            FormError.NO_WEEKDAY,
            FormError.END_BEFORE_START,
        )
    }

    @Test
    fun `rejects titles longer than the domain allows`() {
        assertThat(form.copy(title = "a".repeat(Activity.MAX_TITLE_LENGTH + 1)).errors())
            .containsExactly(FormError.TITLE_TOO_LONG)
    }

    @Test
    fun `weekdays left empty only matter for weekly activities`() {
        assertThat(form.copy(weekdays = emptySet()).validate()).isInstanceOf(FormValidation.Valid::class.java)
    }

    @Test
    fun `numeric setters clamp to the allowed range`() {
        assertThat(form.withDurationMinutes(0).durationMinutes).isEqualTo(ActivityForm.MIN_DURATION_MINUTES)
        assertThat(form.withDurationMinutes(10_000).durationMinutes).isEqualTo(24 * 60)
        assertThat(form.withIntervalDays(1).intervalDays).isEqualTo(2)
        assertThat(form.withIntervalDays(1_000).intervalDays).isEqualTo(RecurrenceRule.EveryNDays.MAX_INTERVAL)
    }

    @Test
    fun `toggles add and remove weekdays and reminders`() {
        val toggled = form.withWeekdayToggled(FRIDAY).withReminderToggled(10).withReminderToggled(0)

        assertThat(toggled.weekdays).containsExactly(FRIDAY)
        assertThat(toggled.reminderMinutes).containsExactly(10)
        assertThat(toggled.withWeekdayToggled(FRIDAY).weekdays).isEmpty()
    }

    @Test
    fun `an existing activity survives a round trip through the form`() {
        val original =
            form
                .withRepeat(RepeatKind.WEEKLY)
                .withWeekdayToggled(FRIDAY)
                .copy(endDate = monday.plusMonths(1), startTime = LocalTime.of(18, 15), durationMinutes = 95)
                .withReminderToggled(15)
                .validDraft()
                .withId(ActivityId(5))

        assertThat(ActivityForm.from(original).validDraft().withId(ActivityId(5))).isEqualTo(original)
    }

    private fun ActivityForm.validDraft() = (validate() as FormValidation.Valid).draft

    private fun ActivityForm.errors() = (validate() as FormValidation.Invalid).errors

    @Test
    fun `a new activity happens only on its day`() {
        val draft = form.withRepeat(RepeatKind.WEEKLY).validDraft()

        assertThat(form.isSingleDay).isTrue()
        assertThat(draft.schedule.startDate).isEqualTo(monday)
        assertThat(draft.schedule.endDate).isEqualTo(monday)
        // A narrowed range happens on its day, whatever repeat had been chosen.
        assertThat(draft.schedule.rule).isEqualTo(RecurrenceRule.Daily)
    }

    @Test
    fun `moving the start keeps the length of the range`() {
        val week = form.copy(endDate = monday.plusDays(6)).withStartDate(monday.plusDays(10))

        assertThat(week.startDate).isEqualTo(monday.plusDays(10))
        assertThat(week.endDate).isEqualTo(monday.plusDays(16))
        assertThat(form.copy(endDate = null).withStartDate(monday.plusDays(3)).endDate).isNull()
    }
}
