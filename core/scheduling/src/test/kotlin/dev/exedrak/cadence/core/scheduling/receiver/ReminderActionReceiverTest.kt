package dev.exedrak.cadence.core.scheduling.receiver

import android.content.Intent
import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class ReminderActionReceiverTest {
    private val date = LocalDate.of(2026, 12, 7)

    private fun intent(status: String? = OccurrenceStatus.DONE.name) =
        Intent()
            .putExtra(ReminderActionReceiver.EXTRA_ACTIVITY_ID, 4L)
            .putExtra(ReminderActionReceiver.EXTRA_EPOCH_DAY, date.toEpochDay())
            .putExtra(ReminderActionReceiver.EXTRA_STATUS, status)

    @Test
    fun `reads the occurrence and the status`() {
        assertThat(ReminderActionReceiver.parse(intent()))
            .isEqualTo(OccurrenceKey(ActivityId(4), date) to OccurrenceStatus.DONE)
    }

    @Test
    fun `ignores an incomplete or unknown action`() {
        assertThat(ReminderActionReceiver.parse(Intent())).isNull()
        assertThat(ReminderActionReceiver.parse(intent(status = null))).isNull()
        assertThat(ReminderActionReceiver.parse(intent(status = "LATER"))).isNull()
    }
}
