package dev.exedrak.cadence.core.scheduling

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.alerts.DueReminder
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.TimeInterval
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class AndroidReminderNotifierTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = shadowOf(checkNotNull(context.getSystemService<NotificationManager>()))
    private val notifier = AndroidReminderNotifier(context)

    private fun reminder(
        activityId: Long = 1,
        offset: ReminderOffset = ReminderOffset.AT_START,
    ): DueReminder {
        // Tomorrow, so the notification's timeout is positive whatever the test clock says.
        val start =
            ZonedDateTime
                .now(ZoneId.systemDefault())
                .plusDays(1)
                .withHour(9)
                .withMinute(0)
        return DueReminder(
            key = OccurrenceKey(ActivityId(activityId), start.toLocalDate()),
            title = "Workout",
            interval = TimeInterval(start, start.plusHours(1)),
            offset = offset,
        )
    }

    private fun allowNotifications() = shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `shows a reminder with done and skip actions on the reminders channel`() {
        allowNotifications()

        notifier.show(reminder())

        val notification = notifications.allNotifications.single()
        assertThat(notification.channelId).isEqualTo(AndroidReminderNotifier.CHANNEL_ID)
        assertThat(notification.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Workout")
        assertThat(notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).startsWith("Starting now")
        assertThat(notification.actions.map { it.title.toString() }).containsExactly("Done", "Skip").inOrder()
        assertThat(
            context.getSystemService<NotificationManager>()?.getNotificationChannel(AndroidReminderNotifier.CHANNEL_ID),
        ).isNotNull()
    }

    @Test
    fun `an earlier reminder says the block is coming up`() {
        allowNotifications()

        notifier.show(reminder(offset = ReminderOffset.minutesBefore(10)))

        val text =
            notifications.allNotifications
                .single()
                .extras
                .getCharSequence(Notification.EXTRA_TEXT)
                .toString()
        assertThat(text).startsWith("Coming up")
    }

    @Test
    fun `a newer reminder for the same occurrence replaces the older one`() {
        allowNotifications()

        notifier.show(reminder(offset = ReminderOffset.minutesBefore(10)))
        notifier.show(reminder())
        notifier.show(reminder(activityId = 2))

        assertThat(notifications.allNotifications).hasSize(2)
    }

    @Test
    fun `shows nothing without the notification permission`() {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notifier.show(reminder())

        assertThat(notifications.allNotifications).isEmpty()
    }
}
