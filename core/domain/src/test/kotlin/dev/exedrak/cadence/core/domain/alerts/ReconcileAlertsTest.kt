package dev.exedrak.cadence.core.domain.alerts

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ReminderOffset.Companion.AT_START
import dev.exedrak.cadence.core.domain.model.ReminderOffset.Companion.minutesBefore
import dev.exedrak.cadence.core.domain.testing.BOGOTA
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.domain.testing.FakeAlertCursor
import dev.exedrak.cadence.core.domain.testing.FakeAlertScheduler
import dev.exedrak.cadence.core.domain.testing.FakeOccurrenceStatusRepository
import dev.exedrak.cadence.core.domain.testing.FakeReminderNotifier
import dev.exedrak.cadence.core.domain.testing.MADRID
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.MutableClock
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.at
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ReconcileAlertsTest {
    private val activities = FakeActivityRepository()
    private val statuses = FakeOccurrenceStatusRepository()
    private val scheduler = FakeAlertScheduler()
    private val notifier = FakeReminderNotifier()
    private val cursor = FakeAlertCursor()
    private val clock = MutableClock(at(MONDAY, "08:00").toInstant(), BOGOTA)
    private val reconcile = ReconcileAlerts(activities, statuses, scheduler, notifier, cursor) { clock }

    private suspend fun addWorkout() =
        activity(title = "Workout", start = "09:00", reminders = setOf(minutesBefore(10), AT_START)).let {
            activities.create(ActivityDraft(it.title, it.schedule, it.timeBox, it.reminders))
        }

    private fun moveTo(time: String) = clock.moveTo(at(MONDAY, time).toInstant())

    @Test
    fun `schedules the earliest upcoming alert`() =
        runTest {
            addWorkout()

            val next = reconcile()

            assertThat(next).isEqualTo(at(MONDAY, "08:50").toInstant())
            assertThat(scheduler.scheduledAt).isEqualTo(next)
        }

    @Test
    fun `cancels the wake-up when no reminder is left`() =
        runTest {
            val workout = addWorkout()
            reconcile()

            activities.delete(workout.id)
            reconcile()

            assertThat(scheduler.scheduledAt).isNull()
        }

    @Test
    fun `the first run does not show past reminders`() =
        runTest {
            addWorkout()
            moveTo("08:55")

            reconcile()

            assertThat(notifier.shown).isEmpty()
            assertThat(scheduler.scheduledAt).isEqualTo(at(MONDAY, "09:00").toInstant())
        }

    @Test
    fun `the wake-up shows the reminder and moves on to the next one`() =
        runTest {
            addWorkout()
            reconcile()

            moveTo("08:50")
            reconcile()

            assertThat(notifier.shown.single().offset).isEqualTo(minutesBefore(10))
            assertThat(scheduler.scheduledAt).isEqualTo(at(MONDAY, "09:00").toInstant())
        }

    @Test
    fun `a late wake-up catches up once per occurrence`() =
        runTest {
            addWorkout()
            reconcile()

            // An inexact alarm, or a reboot, wakes the app only at 09:20, while the block is still running.
            moveTo("09:20")
            reconcile()
            reconcile()

            assertThat(notifier.shown.map { it.offset }).containsExactly(AT_START)
            assertThat(scheduler.scheduledAt).isEqualTo(at(MONDAY.plusDays(1), "08:50").toInstant())
        }

    @Test
    fun `a skipped occurrence stays silent but the schedule goes on`() =
        runTest {
            val workout = addWorkout()
            reconcile()
            statuses.setStatus(OccurrenceKey(workout.id, MONDAY), OccurrenceStatus.SKIPPED)

            moveTo("09:00")
            reconcile()

            assertThat(notifier.shown).isEmpty()
            assertThat(scheduler.scheduledAt).isEqualTo(at(MONDAY.plusDays(1), "08:50").toInstant())
        }

    @Test
    fun `after an edit, past reminders are not shown`() =
        runTest {
            reconcile()
            moveTo("08:55")

            // The user creates the activity at 08:55; its 08:50 reminder must not pop up.
            addWorkout()
            reconcile(deliverDue = false)
            moveTo("09:00")
            reconcile()

            assertThat(notifier.shown.map { it.offset }).containsExactly(AT_START)
        }

    @Test
    fun `follows a time-zone change`() =
        runTest {
            addWorkout()
            reconcile()

            // Same instant, now in Madrid (UTC+1): 08:00 in Bogotá is 14:00 in Madrid.
            clock.moveTo(clock.now, MADRID)
            val next = reconcile()

            assertThat(next).isEqualTo(at(MONDAY.plusDays(1), "08:50", MADRID).toInstant())
        }
}
