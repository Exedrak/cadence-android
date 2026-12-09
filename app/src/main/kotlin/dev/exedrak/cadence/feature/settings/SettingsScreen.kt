package dev.exedrak.cadence.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.update.AvailableUpdate
import dev.exedrak.cadence.core.update.UpdateProgress
import dev.exedrak.cadence.feature.backup.BackupEvent
import dev.exedrak.cadence.feature.backup.BackupSection
import dev.exedrak.cadence.feature.backup.BackupViewModel
import dev.exedrak.cadence.feature.update.UpdateEvent
import dev.exedrak.cadence.feature.update.UpdateUiState
import dev.exedrak.cadence.feature.update.UpdateViewModel
import dev.exedrak.cadence.feature.update.previewUpdate
import dev.exedrak.cadence.feature.update.releaseNotesText

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UpdateViewModel = hiltViewModel(),
    backupViewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val backupState by backupViewModel.uiState.collectAsStateWithLifecycle()
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
            uri?.let { backupViewModel.onEvent(BackupEvent.Export(it)) }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { backupViewModel.onEvent(BackupEvent.RestorePicked(it)) }
        }
    SettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        backup = {
            BackupSection(
                state = backupState,
                onExport = { exportLauncher.launch(backupViewModel.suggestedFileName()) },
                // Some file providers label JSON as plain text or binary, so those are offered too.
                onPickRestore = {
                    restoreLauncher.launch(
                        arrayOf(BACKUP_MIME_TYPE, "text/plain", "application/octet-stream"),
                    )
                },
                onEvent = backupViewModel::onEvent,
            )
        },
        modifier = modifier,
    )
}

private const val BACKUP_MIME_TYPE = "application/json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: UpdateUiState,
    onEvent: (UpdateEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backup: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(CadenceIcons.ArrowBack),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.settings_section_updates))
            if (state.supported) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_auto_check)) },
                    supportingContent = { Text(stringResource(R.string.settings_auto_check_body)) },
                    // The whole row toggles; the switch only shows the state.
                    trailingContent = { Switch(checked = state.autoCheck, onCheckedChange = null) },
                    modifier =
                        Modifier.toggleable(
                            value = state.autoCheck,
                            role = Role.Switch,
                            onValueChange = { onEvent(UpdateEvent.AutoCheckChanged(it)) },
                        ),
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_installed_version)) },
                supportingContent = { Text(state.installedVersion ?: "—") },
            )
            if (!state.supported) {
                Text(
                    stringResource(R.string.settings_updates_unsupported),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else if (state.available != null) {
                AvailableUpdateCard(state.available, onUpdate = { onEvent(UpdateEvent.Install(state.available)) })
            } else {
                CheckNowRow(state.progress, onCheck = { onEvent(UpdateEvent.CheckNow) })
            }
            SectionTitle(stringResource(R.string.settings_section_backup))
            backup()
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun AvailableUpdateCard(
    update: AvailableUpdate,
    onUpdate: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.update_available_title, "${update.version}"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (update.notes.isNotBlank()) {
                Text(stringResource(R.string.settings_whats_new), style = MaterialTheme.typography.labelLarge)
                Text(releaseNotesText(update.notes), style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = onUpdate, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.update_action_update))
            }
        }
    }
}

@Composable
private fun CheckNowRow(
    progress: UpdateProgress,
    onCheck: () -> Unit,
) {
    val checking = progress == UpdateProgress.Checking
    val status =
        when (progress) {
            UpdateProgress.Checking -> stringResource(R.string.settings_checking)
            UpdateProgress.UpToDate -> stringResource(R.string.settings_up_to_date)
            UpdateProgress.CheckFailed -> stringResource(R.string.settings_check_failed)
            else -> null
        }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onCheck, enabled = !checking) {
            Text(stringResource(R.string.settings_check_now))
        }
        if (status != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                // Announced when it changes, so screen reader users hear the result of the check.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                if (checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        if (progress == UpdateProgress.CheckFailed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    CadenceTheme(dynamicColor = false) {
        SettingsScreen(
            state = UpdateUiState(supported = true, installedVersion = "0.2.0", available = previewUpdate),
            onEvent = {},
            onBack = {},
        )
    }
}
