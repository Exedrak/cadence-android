package dev.exedrak.cadence.feature.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.feature.editor.ColorSection
import dev.exedrak.cadence.feature.editor.DatePickerModal
import dev.exedrak.cadence.feature.editor.DeleteButton
import dev.exedrak.cadence.feature.editor.PickerRow
import dev.exedrak.cadence.feature.editor.SectionHeader
import dev.exedrak.cadence.ui.format.rememberDateFormatter

@Composable
fun ProjectEditorRoute(
    onFinish: (ProjectEditorResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProjectEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnFinish by rememberUpdatedState(onFinish)
    val messageText = state.message?.let { stringResource(it.textRes()) }

    // Show any pending message first; leave once the work is done.
    LaunchedEffect(messageText, state.result) {
        val result = state.result
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.onEvent(ProjectEditorEvent.MessageShown)
        } else if (result != null) {
            currentOnFinish(result)
        }
    }

    ProjectEditorScreen(state, viewModel::onEvent, onClose, modifier, snackbarHostState)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditorScreen(
    state: ProjectEditorUiState,
    onEvent: (ProjectEditorEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (state.isNew) R.string.project_editor_title_new else R.string.project_editor_title_edit,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(CadenceIcons.Close), stringResource(R.string.action_close))
                    }
                },
                actions = {
                    TextButton(
                        onClick = { onEvent(ProjectEditorEvent.Save) },
                        enabled = !state.isSaving && !state.isLoading,
                    ) { Text(stringResource(R.string.action_save)) }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            ProjectEditorForm(state, onEvent, Modifier.padding(padding))
        }
    }
}

@Composable
private fun ProjectEditorForm(
    state: ProjectEditorUiState,
    onEvent: (ProjectEditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    var editingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val dateFormatter = rememberDateFormatter()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        val nameError =
            when {
                ProjectFormError.BLANK_NAME in state.errors -> {
                    stringResource(R.string.error_title_blank)
                }

                ProjectFormError.NAME_TOO_LONG in state.errors -> {
                    pluralStringResource(
                        R.plurals.error_title_too_long,
                        Project.MAX_NAME_LENGTH,
                        Project.MAX_NAME_LENGTH,
                    )
                }

                else -> {
                    null
                }
            }
        OutlinedTextField(
            value = form.name,
            onValueChange = { onEvent(ProjectEditorEvent.NameChanged(it)) },
            label = { Text(stringResource(R.string.field_project_name)) },
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        ColorSection(form.color, onSelect = { onEvent(ProjectEditorEvent.ColorSelected(it)) })
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.section_dates))
            PickerRow(
                label = stringResource(R.string.field_starts_on),
                value = dateFormatter.format(form.startDate),
                onClick = { editingStart = true },
            )
            PickerRow(
                label = stringResource(R.string.field_ends_on),
                value = dateFormatter.format(form.endDate),
                onClick = { editingStart = false },
                error =
                    stringResource(R.string.error_end_before_start).takeIf {
                        ProjectFormError.END_BEFORE_START in state.errors
                    },
            )
        }
        if (!state.isNew) {
            DeleteButton(
                label = stringResource(R.string.action_delete_project),
                onDelete = { onEvent(ProjectEditorEvent.Delete) },
                confirmTitle = stringResource(R.string.delete_project_confirm_title),
                confirmBody = stringResource(R.string.delete_project_confirm_body),
            )
        }
    }

    editingStart?.let { start ->
        DatePickerModal(
            initial = if (start) form.startDate else form.endDate,
            onConfirm = { date ->
                onEvent(
                    if (start) ProjectEditorEvent.StartDateChanged(date) else ProjectEditorEvent.EndDateChanged(date),
                )
                editingStart = null
            },
            onDismiss = { editingStart = null },
        )
    }
}

private fun ProjectEditorMessage.textRes(): Int =
    when (this) {
        ProjectEditorMessage.SAVE_FAILED -> R.string.message_save_failed
        ProjectEditorMessage.DELETE_FAILED -> R.string.message_delete_failed
        ProjectEditorMessage.NOT_FOUND -> R.string.message_project_not_found
    }
