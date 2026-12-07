package dev.exedrak.cadence.core.scheduling

import android.app.AlarmManager
import android.app.Application
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class AndroidAlertSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(checkNotNull(context.getSystemService<AlarmManager>()))
    private val scheduler = AndroidAlertScheduler(context)
    private val at = Instant.parse("2026-12-07T14:00:00Z")

    @After
    fun resetExactAlarmPermission() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    @Test
    fun `schedules an exact alarm that may fire in Doze when allowed`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)

        scheduler.scheduleAt(at)

        val alarm = alarms.scheduledAlarms.single()
        assertThat(alarm.triggerAtMs).isEqualTo(at.toEpochMilli())
        assertThat(alarm.type).isEqualTo(AlarmManager.RTC_WAKEUP)
        assertThat(alarm.isAllowWhileIdle).isTrue()
        assertThat(alarm.windowLengthMs).isEqualTo(ShadowAlarmManager.WINDOW_EXACT)
    }

    @Test
    fun `falls back to an inexact alarm when exact alarms are denied`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        scheduler.scheduleAt(at)

        val alarm = alarms.scheduledAlarms.single()
        assertThat(alarm.triggerAtMs).isEqualTo(at.toEpochMilli())
        assertThat(alarm.isAllowWhileIdle).isTrue()
        assertThat(alarm.windowLengthMs).isNotEqualTo(ShadowAlarmManager.WINDOW_EXACT)
    }

    @Test
    fun `keeps a single pending wake-up`() {
        scheduler.scheduleAt(at)
        scheduler.scheduleAt(at.plusSeconds(60))

        assertThat(alarms.scheduledAlarms.single().triggerAtMs).isEqualTo(at.plusSeconds(60).toEpochMilli())
    }

    @Test
    fun `cancel removes the wake-up`() {
        scheduler.scheduleAt(at)

        scheduler.cancel()

        assertThat(alarms.scheduledAlarms).isEmpty()
    }
}
