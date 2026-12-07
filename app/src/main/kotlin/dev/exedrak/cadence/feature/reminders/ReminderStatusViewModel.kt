package dev.exedrak.cadence.feature.reminders

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.scheduling.ReminderReadiness
import dev.exedrak.cadence.core.scheduling.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The most important thing that stops reminders from working well, in order of severity. */
enum class ReminderIssue {
    /** Reminders cannot be shown at all. */
    NOTIFICATIONS_BLOCKED,

    /** Reminders may arrive a few minutes late. */
    EXACT_ALARMS_DENIED,

    /** Some devices may delay or drop reminders. Only a tip, so the user can dismiss it. */
    BATTERY_RESTRICTED,
}

sealed interface ReminderStatusEvent {
    /** The screen became visible again, possibly after the user changed a system setting. */
    data object Refresh : ReminderStatusEvent

    data object DismissBatteryTip : ReminderStatusEvent
}

/** Tells the agenda whether reminders need the user's attention. Silent when no activity has a reminder. */
@HiltViewModel
class ReminderStatusViewModel
    @Inject
    constructor(
        activities: ActivityRepository,
        private val settings: ReminderSettings,
    ) : ViewModel() {
        private val readiness = MutableStateFlow(settings.readiness())
        private val batteryTipDismissed = MutableStateFlow(settings.isBatteryTipDismissed())

        private val hasReminders =
            activities
                .observeAll()
                .map { all -> all.any { it.reminders.isNotEmpty() } }
                .distinctUntilChanged()
                // Without data there is nothing to warn about; the agenda reports load errors itself.
                .catch { emit(false) }

        val issue: StateFlow<ReminderIssue?> =
            combine(hasReminders, readiness, batteryTipDismissed) { needed, ready, dismissed ->
                if (needed) issueOf(ready, dismissed) else null
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

        fun onEvent(event: ReminderStatusEvent) {
            when (event) {
                ReminderStatusEvent.Refresh -> {
                    readiness.value = settings.readiness()
                }

                ReminderStatusEvent.DismissBatteryTip -> {
                    settings.dismissBatteryTip()
                    batteryTipDismissed.value = true
                }
            }
        }

        /** The system screen where the user can fix [issue], or `null` when there is none on this Android version. */
        fun settingsIntent(issue: ReminderIssue): Intent? =
            when (issue) {
                ReminderIssue.NOTIFICATIONS_BLOCKED -> settings.notificationSettingsIntent()
                ReminderIssue.EXACT_ALARMS_DENIED -> settings.exactAlarmSettingsIntent()
                ReminderIssue.BATTERY_RESTRICTED -> settings.batterySettingsIntent()
            }

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }

internal fun issueOf(
    readiness: ReminderReadiness,
    batteryTipDismissed: Boolean,
): ReminderIssue? =
    when {
        !readiness.notificationsAllowed -> ReminderIssue.NOTIFICATIONS_BLOCKED
        !readiness.exactAlarmsAllowed -> ReminderIssue.EXACT_ALARMS_DENIED
        !readiness.batteryUnrestricted && !batteryTipDismissed -> ReminderIssue.BATTERY_RESTRICTED
        else -> null
    }
