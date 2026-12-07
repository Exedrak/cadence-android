package dev.exedrak.cadence.feature.reminders

import android.content.Intent
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.testing.FakeActivityRepository
import dev.exedrak.cadence.core.scheduling.ReminderReadiness
import dev.exedrak.cadence.core.scheduling.ReminderSettings
import dev.exedrak.cadence.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class ReminderStatusViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val activities = FakeActivityRepository()
    private val settings = FakeReminderSettings()

    private suspend fun addActivity(reminders: Set<ReminderOffset>) {
        activities.create(
            ActivityDraft(
                title = "Workout",
                schedule = Schedule(RecurrenceRule.Daily, LocalDate.of(2026, 12, 7)),
                timeBox = TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
                reminders = reminders,
            ),
        )
    }

    @Test
    fun `stays silent while no activity has a reminder`() =
        runTest {
            settings.readiness = ReminderReadiness(false, false, false)
            addActivity(reminders = emptySet())

            ReminderStatusViewModel(activities, settings).issue.test {
                assertThat(awaitItem()).isNull()
                expectNoEvents()
            }
        }

    @Test
    fun `reports the most severe issue and clears it after the user fixes it`() =
        runTest {
            settings.readiness =
                ReminderReadiness(notificationsAllowed = false, exactAlarmsAllowed = false, batteryUnrestricted = true)
            addActivity(reminders = setOf(ReminderOffset.AT_START))
            val viewModel = ReminderStatusViewModel(activities, settings)

            viewModel.issue.test {
                assertThat(expectMostRecentItem()).isEqualTo(ReminderIssue.NOTIFICATIONS_BLOCKED)

                settings.readiness = settings.readiness.copy(notificationsAllowed = true)
                viewModel.onEvent(ReminderStatusEvent.Refresh)
                assertThat(awaitItem()).isEqualTo(ReminderIssue.EXACT_ALARMS_DENIED)

                settings.readiness = settings.readiness.copy(exactAlarmsAllowed = true)
                viewModel.onEvent(ReminderStatusEvent.Refresh)
                assertThat(awaitItem()).isNull()
            }
        }

    @Test
    fun `the battery tip can be dismissed for good`() =
        runTest {
            settings.readiness =
                ReminderReadiness(notificationsAllowed = true, exactAlarmsAllowed = true, batteryUnrestricted = false)
            addActivity(reminders = setOf(ReminderOffset.AT_START))
            val viewModel = ReminderStatusViewModel(activities, settings)

            viewModel.issue.test {
                assertThat(expectMostRecentItem()).isEqualTo(ReminderIssue.BATTERY_RESTRICTED)

                viewModel.onEvent(ReminderStatusEvent.DismissBatteryTip)

                assertThat(awaitItem()).isNull()
            }
            assertThat(settings.isBatteryTipDismissed()).isTrue()
            assertThat(ReminderStatusViewModel(activities, settings).issue.value).isNull()
        }
}

private class FakeReminderSettings : ReminderSettings {
    var readiness =
        ReminderReadiness(notificationsAllowed = true, exactAlarmsAllowed = true, batteryUnrestricted = true)
    private var batteryTipDismissed = false

    override fun readiness(): ReminderReadiness = readiness

    override fun exactAlarmSettingsIntent(): Intent? = null

    override fun notificationSettingsIntent(): Intent = Intent()

    override fun batterySettingsIntent(): Intent = Intent()

    override fun isBatteryTipDismissed(): Boolean = batteryTipDismissed

    override fun dismissBatteryTip() {
        batteryTipDismissed = true
    }
}
