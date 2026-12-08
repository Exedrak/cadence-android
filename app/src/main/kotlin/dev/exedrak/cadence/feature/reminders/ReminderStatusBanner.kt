package dev.exedrak.cadence.feature.reminders

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.ui.permission.rememberNotificationPermissionRequest

/** Shows what keeps reminders from working, if anything, with a button that leads to the fix. */
@Composable
fun ReminderStatusBanner(
    modifier: Modifier = Modifier,
    viewModel: ReminderStatusViewModel = hiltViewModel(),
) {
    val issue by viewModel.issue.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Settings are changed outside the app, so check again whenever the screen comes back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(ReminderStatusEvent.Refresh)
        onPauseOrDispose { }
    }

    val requestNotifications =
        rememberNotificationPermissionRequest { granted ->
            // Denied without a dialog (or denied for good): only the system settings can turn it back on.
            if (!granted) context.openSettings(viewModel.settingsIntent(ReminderIssue.NOTIFICATIONS_BLOCKED))
            viewModel.onEvent(ReminderStatusEvent.Refresh)
        }

    issue?.let { current ->
        ReminderStatusCard(
            issue = current,
            onFix = {
                if (current == ReminderIssue.NOTIFICATIONS_BLOCKED) {
                    requestNotifications()
                } else {
                    context.openSettings(viewModel.settingsIntent(current))
                }
            },
            onDismiss = { viewModel.onEvent(ReminderStatusEvent.DismissBatteryTip) },
            modifier = modifier,
        )
    }
}

/** Stateless card for one [issue]. Only the battery tip can be dismissed. */
@Composable
fun ReminderStatusCard(
    issue: ReminderIssue,
    onFix: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copy = issue.copy()
    val colors =
        if (issue == ReminderIssue.NOTIFICATIONS_BLOCKED) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        } else {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        }
    Card(modifier = modifier.fillMaxWidth(), colors = colors) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
            Text(
                stringResource(copy.title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(copy.body),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (issue == ReminderIssue.BATTERY_RESTRICTED) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.reminders_action_not_now)) }
                }
                TextButton(onClick = onFix) { Text(stringResource(copy.action)) }
            }
        }
    }
}

private data class IssueCopy(
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    @param:StringRes val action: Int,
)

private fun ReminderIssue.copy(): IssueCopy =
    when (this) {
        ReminderIssue.NOTIFICATIONS_BLOCKED -> {
            IssueCopy(
                R.string.reminders_blocked_title,
                R.string.reminders_blocked_body,
                R.string.reminders_action_allow,
            )
        }

        ReminderIssue.EXACT_ALARMS_DENIED -> {
            IssueCopy(
                R.string.reminders_inexact_title,
                R.string.reminders_inexact_body,
                R.string.reminders_action_allow,
            )
        }

        ReminderIssue.BATTERY_RESTRICTED -> {
            IssueCopy(
                R.string.reminders_battery_title,
                R.string.reminders_battery_body,
                R.string.reminders_action_settings,
            )
        }
    }

/** Opens [intent], falling back to the app's details screen if this device has no such settings screen. */
private fun Context.openSettings(intent: Intent?) {
    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
    try {
        startActivity(intent ?: fallback)
    } catch (_: ActivityNotFoundException) {
        startActivity(fallback)
    }
}

@Preview
@Composable
private fun ReminderStatusCardPreview() {
    CadenceTheme {
        ReminderStatusCard(issue = ReminderIssue.EXACT_ALARMS_DENIED, onFix = {}, onDismiss = {})
    }
}
