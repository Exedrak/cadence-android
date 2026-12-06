package dev.exedrak.cadence.core.domain.alerts

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.RecurrenceRule.Weekly
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.ReminderOffset.Companion.AT_START
import dev.exedrak.cadence.core.domain.model.ReminderOffset.Companion.minutesBefore
import dev.exedrak.cadence.core.domain.testing.MADRID
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.at
import org.junit.jupiter.api.Test
import java.time.DayOfWeek.FRIDAY
import java.time.Duration
import java.time.LocalDate
import java.time.DayOfWeek.MONDAY as MONDAY_OF_WEEK

class NextAlertTest {
    @Test
    fun `no reminders means no alert`() {
        assertThat(activity(reminders = emptySet()).nextAlertsAfter(at(MONDAY, "08:00"))).isEmpty()
    }

    @Test
    fun `fires at the start of today's block`() {
        val alert = activity(start = "09:00", reminders = setOf(AT_START)).nextAlertsAfter(at(MONDAY, "08:00")).single()

        assertThat(alert.triggerAt).isEqualTo(at(MONDAY, "09:00"))
        assertThat(alert.occurrenceDate).isEqualTo(MONDAY)
    }

    @Test
    fun `moves to tomorrow once today's reminder has passed`() {
        val alert = activity(start = "09:00", reminders = setOf(AT_START)).nextAlertsAfter(at(MONDAY, "09:00")).single()

        assertThat(alert.triggerAt).isEqualTo(at(MONDAY.plusDays(1), "09:00"))
    }

    @Test
    fun `picks the earliest pending offset`() {
        val activity = activity(start = "09:00", reminders = setOf(AT_START, minutesBefore(10)))

        assertThat(activity.nextAlertsAfter(at(MONDAY, "08:00")).single().offset).isEqualTo(minutesBefore(10))
        assertThat(activity.nextAlertsAfter(at(MONDAY, "08:55")).single().offset).isEqualTo(AT_START)
    }

    @Test
    fun `follows the recurrence rule`() {
        val activity =
            activity(rule = Weekly(setOf(MONDAY_OF_WEEK, FRIDAY)), start = "18:00", reminders = setOf(AT_START))

        // After Monday's block, the next one is on Friday.
        assertThat(activity.nextAlertsAfter(at(MONDAY, "19:00")).single().occurrenceDate).isEqualTo(MONDAY.plusDays(4))
    }

    @Test
    fun `a reminder can fire on the day before the block`() {
        val activity = activity(start = "00:10", reminders = setOf(minutesBefore(30)))

        val alert = activity.nextAlertsAfter(at(MONDAY, "12:00")).single()

        assertThat(alert.occurrenceDate).isEqualTo(MONDAY.plusDays(1))
        assertThat(alert.triggerAt).isEqualTo(at(MONDAY, "23:40"))
    }

    @Test
    fun `alerts of different occurrences at the same instant are all returned`() {
        // Today's block starts at 20:00, and tomorrow's 24-hour reminder also fires today at 20:00.
        val activity = activity(start = "20:00", reminders = setOf(AT_START, ReminderOffset(Duration.ofHours(24))))

        val alerts = activity.nextAlertsAfter(at(MONDAY, "19:00"))

        assertThat(alerts.map { it.occurrenceDate }).containsExactly(MONDAY, MONDAY.plusDays(1)).inOrder()
        assertThat(alerts.map { it.triggerAt }.distinct()).containsExactly(at(MONDAY, "20:00"))
    }

    @Test
    fun `no alert after the schedule has ended`() {
        val activity = activity(endDate = MONDAY, start = "09:00", reminders = setOf(AT_START))

        assertThat(activity.nextAlertsAfter(at(MONDAY, "10:00"))).isEmpty()
    }

    @Test
    fun `waits for a schedule that starts in the future`() {
        val activity = activity(startDate = MONDAY.plusDays(30), reminders = setOf(AT_START))

        assertThat(activity.nextAlertsAfter(at(MONDAY, "10:00")).single().occurrenceDate).isEqualTo(MONDAY.plusDays(30))
    }

    @Test
    fun `keeps the wall-clock time across a DST change`() {
        val springForward = LocalDate.of(2026, 3, 29)
        val activity = activity(startDate = springForward.minusDays(1), start = "07:00", reminders = setOf(AT_START))

        val alert = activity.nextAlertsAfter(at(springForward.minusDays(1), "08:00", MADRID)).single()

        assertThat(alert.triggerAt).isEqualTo(at(springForward, "07:00", MADRID))
    }
}
