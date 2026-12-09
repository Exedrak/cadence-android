package dev.exedrak.cadence.feature.backup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.exedrak.cadence.R

/**
 * Settings rows to back up and restore. [onExport] and [onPickRestore] open the system file picker; a picked file is
 * only restored after the user confirms the dialog.
 */
@Composable
fun BackupSection(
    state: BackupUiState,
    onExport: () -> Unit,
    onPickRestore: () -> Unit,
    onEvent: (BackupEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val working = state.progress == BackupProgress.Working
    Column(modifier) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.backup_export)) },
            supportingContent = { Text(stringResource(R.string.backup_export_body)) },
            modifier = Modifier.clickable(enabled = !working, role = Role.Button, onClick = onExport),
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.backup_restore)) },
            supportingContent = { Text(stringResource(R.string.backup_restore_body)) },
            modifier = Modifier.clickable(enabled = !working, role = Role.Button, onClick = onPickRestore),
        )
        progressText(state.progress)?.let { (text, isError) ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                // Announced when it changes, so screen reader users hear how it went.
                modifier =
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    if (state.pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { onEvent(BackupEvent.CancelRestore) },
            title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.backup_restore_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { onEvent(BackupEvent.ConfirmRestore) }) {
                    Text(stringResource(R.string.backup_restore_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(BackupEvent.CancelRestore) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

/** The message for [progress] and whether it is an error, or `null` when there is nothing to say. */
@Composable
private fun progressText(progress: BackupProgress): Pair<String, Boolean>? =
    when (progress) {
        BackupProgress.Idle -> {
            null
        }

        BackupProgress.Working -> {
            stringResource(R.string.backup_working) to false
        }

        BackupProgress.Exported -> {
            stringResource(R.string.backup_exported) to false
        }

        is BackupProgress.Restored -> {
            val projects =
                pluralStringResource(R.plurals.backup_restored_projects, progress.projects, progress.projects)
            pluralStringResource(R.plurals.backup_restored, progress.activities, progress.activities, projects) to false
        }

        BackupProgress.NotABackup -> {
            stringResource(R.string.backup_not_a_backup) to true
        }

        BackupProgress.NewerVersion -> {
            stringResource(R.string.backup_newer_version) to true
        }

        BackupProgress.FileFailed -> {
            stringResource(R.string.backup_file_failed) to true
        }
    }
