package dev.exedrak.cadence.core.scheduling.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import dev.exedrak.cadence.core.scheduling.AndroidReminderNotifier
import dev.exedrak.cadence.core.scheduling.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import java.time.LocalDate
import javax.inject.Inject

/** Handles the "Done" and "Skip" buttons of a reminder notification. */
@AndroidEntryPoint
internal class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var statuses: OccurrenceStatusRepository

    @Inject @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = parse(intent) ?: return
        launchAsync(scope) {
            statuses.setStatus(action.first, action.second)
            NotificationManagerCompat
                .from(
                    context,
                ).cancel(AndroidReminderNotifier.tagOf(action.first), AndroidReminderNotifier.NOTIFICATION_ID)
        }
    }

    internal companion object {
        const val EXTRA_ACTIVITY_ID = "activity_id"
        const val EXTRA_EPOCH_DAY = "epoch_day"
        const val EXTRA_STATUS = "status"

        /** The occurrence and status carried by [intent], or `null` when it is incomplete. */
        fun parse(intent: Intent): Pair<OccurrenceKey, OccurrenceStatus>? {
            if (!intent.hasExtra(EXTRA_ACTIVITY_ID) || !intent.hasExtra(EXTRA_EPOCH_DAY)) return null
            val status =
                OccurrenceStatus.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_STATUS) } ?: return null
            val key =
                OccurrenceKey(
                    ActivityId(intent.getLongExtra(EXTRA_ACTIVITY_ID, 0)),
                    LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_EPOCH_DAY, 0)),
                )
            return key to status
        }
    }
}
