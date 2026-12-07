package dev.exedrak.cadence.core.scheduling

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateUtils
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.exedrak.cadence.core.domain.alerts.DueReminder
import dev.exedrak.cadence.core.domain.alerts.ReminderNotifier
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.scheduling.receiver.ReminderActionReceiver
import java.time.Duration
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Shows each reminder as a notification on the reminders channel.
 *
 * One notification per occurrence: a newer reminder for the same block replaces the older one. It offers
 * "Done" and "Skip" actions and disappears by itself when the block ends.
 */
internal class AndroidReminderNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : ReminderNotifier {
        private val manager = NotificationManagerCompat.from(context)

        override fun show(reminder: DueReminder) {
            if (!canPostNotifications()) return
            ensureChannel(context)

            val start = reminder.interval.start
            val end = reminder.interval.end
            val text =
                if (reminder.offset.beforeStart.isZero) {
                    context.getString(
                        R.string.reminder_starting_now,
                        formatTime(start, withDay = false),
                        formatTime(end, withDay = false),
                    )
                } else {
                    context.getString(
                        R.string.reminder_starts_at,
                        formatTime(start, withDay = !isToday(start)),
                        formatTime(end, withDay = false),
                    )
                }
            val untilEnd = Duration.between(ZonedDateTime.now(start.zone), end).toMillis()

            val notification =
                NotificationCompat
                    .Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(reminder.title)
                    .setContentText(text)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setWhen(start.toInstant().toEpochMilli())
                    .setShowWhen(true)
                    .setAutoCancel(true)
                    .setTimeoutAfter(untilEnd.coerceAtLeast(1))
                    .setContentIntent(openAppIntent())
                    .addAction(
                        0,
                        context.getString(R.string.reminder_action_done),
                        statusIntent(reminder.key, OccurrenceStatus.DONE),
                    ).addAction(
                        0,
                        context.getString(R.string.reminder_action_skip),
                        statusIntent(reminder.key, OccurrenceStatus.SKIPPED),
                    ).build()

            try {
                manager.notify(tagOf(reminder.key), NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // Permission revoked between the check and the call: nothing to show.
            }
        }

        private fun canPostNotifications(): Boolean {
            val granted =
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            return granted && manager.areNotificationsEnabled()
        }

        private fun formatTime(
            time: ZonedDateTime,
            withDay: Boolean,
        ): String {
            val flags =
                DateUtils.FORMAT_SHOW_TIME or
                    if (withDay) DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY else 0
            return DateUtils.formatDateTime(context, time.toInstant().toEpochMilli(), flags)
        }

        private fun isToday(time: ZonedDateTime): Boolean =
            time.toLocalDate() == ZonedDateTime.now(time.zone).toLocalDate()

        private fun openAppIntent(): PendingIntent? =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
                PendingIntent.getActivity(
                    context,
                    0,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

        private fun statusIntent(
            key: OccurrenceKey,
            status: OccurrenceStatus,
        ): PendingIntent {
            val intent =
                Intent(context, ReminderActionReceiver::class.java)
                    // The data URI makes each occurrence and action a distinct PendingIntent.
                    .setData(
                        "cadence://occurrence/${key.activityId.value}/${key.date.toEpochDay()}/${status.name}".toUri(),
                    ).putExtra(ReminderActionReceiver.EXTRA_ACTIVITY_ID, key.activityId.value)
                    .putExtra(ReminderActionReceiver.EXTRA_EPOCH_DAY, key.date.toEpochDay())
                    .putExtra(ReminderActionReceiver.EXTRA_STATUS, status.name)
            return PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        internal companion object {
            const val CHANNEL_ID = "reminders"
            const val NOTIFICATION_ID = 1

            /** Notifications are tagged per occurrence, so a newer reminder replaces an older one. */
            fun tagOf(key: OccurrenceKey): String = "occurrence:${key.activityId.value}:${key.date.toEpochDay()}"

            /** Creates or updates the reminders channel. Safe to call repeatedly; it also refreshes the localized name. */
            fun ensureChannel(context: Context) {
                val channel =
                    NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.reminder_channel_name),
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply { description = context.getString(R.string.reminder_channel_description) }
                checkNotNull(
                    context.getSystemService(NotificationManager::class.java),
                ).createNotificationChannel(channel)
            }
        }
    }
