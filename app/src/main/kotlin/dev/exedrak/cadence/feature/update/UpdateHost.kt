package dev.exedrak.cadence.feature.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.update.UpdateFailure
import dev.exedrak.cadence.core.update.UpdateProgress

/**
 * App-wide part of updating: checks once a day when the app opens, shows download and install progress over any
 * screen, and opens the system's install confirmation when it arrives.
 */
@Composable
fun UpdateHost(viewModel: UpdateViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(UpdateEvent.AppStarted)
        onStopOrDispose { }
    }
    // The install permission is granted in system settings; continue when the user comes back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(UpdateEvent.ReturnedToApp)
        onPauseOrDispose { }
    }

    val confirmation = (state.progress as? UpdateProgress.Installing)?.confirmation
    LaunchedEffect(confirmation) {
        if (confirmation != null) {
            if (!context.tryStart(confirmation)) viewModel.onEvent(UpdateEvent.Acknowledge)
            viewModel.onEvent(UpdateEvent.ConfirmationShown)
        }
    }

    UpdateProgressDialog(
        progress = state.progress,
        onEvent = viewModel::onEvent,
        onOpenSettings = { context.tryStart(it) },
    )
}

/** A dialog for the steps that need the user's attention; nothing for the others. */
@Composable
fun UpdateProgressDialog(
    progress: UpdateProgress,
    onEvent: (UpdateEvent) -> Unit,
    onOpenSettings: (Intent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (progress) {
        is UpdateProgress.Downloading -> {
            BlockingDialog(
                title = stringResource(R.string.update_progress_title, "${progress.update.version}"),
                dismissLabel = stringResource(R.string.update_action_cancel),
                onDismiss = { onEvent(UpdateEvent.Cancel) },
                modifier = modifier,
            ) {
                val percent = (progress.fraction * 100).toInt()
                Text(stringResource(R.string.update_downloading, percent))
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
        }

        is UpdateProgress.Installing -> {
            BlockingDialog(
                title = stringResource(R.string.update_progress_title, "${progress.update.version}"),
                dismissLabel = stringResource(R.string.update_action_close),
                onDismiss = { onEvent(UpdateEvent.Acknowledge) },
                modifier = modifier,
            ) {
                Text(stringResource(R.string.update_confirm))
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
            }
        }

        is UpdateProgress.NeedsPermission -> {
            AlertDialog(
                modifier = modifier,
                onDismissRequest = { onEvent(UpdateEvent.Acknowledge) },
                title = { Text(stringResource(R.string.update_permission_title)) },
                text = { Text(stringResource(R.string.update_permission_body)) },
                confirmButton = {
                    TextButton(onClick = { onOpenSettings(progress.settings) }) {
                        Text(stringResource(R.string.update_action_allow))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(UpdateEvent.Acknowledge) }) {
                        Text(stringResource(R.string.update_action_not_now))
                    }
                },
            )
        }

        is UpdateProgress.Failed -> {
            AlertDialog(
                modifier = modifier,
                onDismissRequest = { onEvent(UpdateEvent.Acknowledge) },
                title = { Text(stringResource(R.string.update_failed_title)) },
                text = { Text(stringResource(progress.reason.messageRes())) },
                confirmButton = {
                    // A file that isn't trusted won't change by downloading it again.
                    if (progress.reason != UpdateFailure.NOT_TRUSTED) {
                        TextButton(onClick = { onEvent(UpdateEvent.Install(progress.update)) }) {
                            Text(stringResource(R.string.update_action_retry))
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(UpdateEvent.Acknowledge) }) {
                        Text(stringResource(R.string.update_action_close))
                    }
                },
            )
        }

        else -> {
            Unit
        }
    }
}

/** A dialog that only closes through its button, so a stray tap doesn't hide a running step. */
@Composable
private fun BlockingDialog(
    title: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(title) },
        text = { Column { content() } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

private fun UpdateFailure.messageRes(): Int =
    when (this) {
        UpdateFailure.DOWNLOAD -> R.string.update_failed_download
        UpdateFailure.CORRUPT -> R.string.update_failed_corrupt
        UpdateFailure.NOT_TRUSTED -> R.string.update_failed_not_trusted
        UpdateFailure.INSTALL -> R.string.update_failed_install
    }

/** Starts [intent]; `false` if this device has nothing to handle it. */
private fun Context.tryStart(intent: Intent): Boolean =
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

@Preview
@Composable
private fun DownloadingPreview() {
    CadenceTheme(dynamicColor = false) {
        UpdateProgressDialog(UpdateProgress.Downloading(previewUpdate, 0.42f), {}, {})
    }
}
