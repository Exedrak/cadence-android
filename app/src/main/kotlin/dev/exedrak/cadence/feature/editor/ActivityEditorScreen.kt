package dev.exedrak.cadence.feature.editor

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.color.nameRes
import dev.exedrak.cadence.ui.format.currentLocale
import dev.exedrak.cadence.ui.format.durationText
import dev.exedrak.cadence.ui.format.intervalText
import dev.exedrak.cadence.ui.format.rememberDateFormatter
import dev.exedrak.cadence.ui.format.rememberOrderedWeekdays
import dev.exedrak.cadence.ui.format.rememberTimeFormatter
import dev.exedrak.cadence.ui.format.reminderText
import dev.exedrak.cadence.ui.format.shortName
import dev.exedrak.cadence.ui.permission.rememberNotificationPermissionRequest
import java.time.LocalDate

private val DURATION_PRESETS = listOf(15, 30, 45, 60, 90)

/** The choices for a standalone activity; [RepeatKind.ONCE] is reserved for project tasks. */
private val RECURRING_KINDS = RepeatKind.entries - RepeatKind.ONCE

@Composable
fun ActivityEditorRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnClose by rememberUpdatedState(onClose)
    val messageText = state.message?.let { stringResource(it.textRes()) }

    // Show any pending message first; close once the work is done (saved, deleted or not found).
    LaunchedEffect(messageText, state.isFinished) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.onEvent(EditorEvent.MessageShown)
        } else if (state.isFinished) {
            currentOnClose()
        }
    }

    // Ask for notifications in context: when the user adds a reminder, not on first launch.
    val requestNotifications = rememberNotificationPermissionRequest()
    ActivityEditorScreen(
        state = state,
        onEvent = { event ->
            if (event is EditorEvent.ReminderToggled && event.minutes !in state.form.reminderMinutes) {
                requestNotifications()
            }
            viewModel.onEvent(event)
        },
        onClose = onClose,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityEditorScreen(
    state: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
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
                            when {
                                state.form.isTask && state.isNew -> R.string.task_editor_title_new
                                state.form.isTask -> R.string.task_editor_title_edit
                                state.isNew -> R.string.editor_title_new
                                else -> R.string.editor_title_edit
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            painterResource(CadenceIcons.Close),
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { onEvent(EditorEvent.Save) },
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
            EditorForm(
                state = state,
                onEvent = onEvent,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun EditorForm(
    state: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        TitleField(state.form.title, state.errors, onEvent)
        state.projectName?.let { ProjectLine(it) }
        // A task takes its project's color and happens once, so it has neither a color nor a repeat choice.
        if (!state.form.isTask) ColorSection(state.form.color, onSelect = { onEvent(EditorEvent.ColorSelected(it)) })
        // The dates come first: they say which days the activity can appear on at all.
        DatesSection(state.form, state.errors, onEvent)
        // Repeating only means something across several days.
        if (!state.form.isTask && !state.form.isSingleDay) RepeatSection(state.form, state.errors, onEvent)
        TimeBlockSection(state.form, onEvent)
        RemindersSection(state.form, onEvent)
        if (!state.isNew) {
            DeleteButton(
                label =
                    stringResource(
                        if (state.form.isTask) R.string.action_delete_task else R.string.action_delete_activity,
                    ),
                onDelete = { onEvent(EditorEvent.Delete) },
            )
        }
    }
}

@Composable
private fun TitleField(
    title: String,
    errors: Set<FormError>,
    onEvent: (EditorEvent) -> Unit,
) {
    val error =
        when {
            FormError.BLANK_TITLE in errors -> {
                stringResource(R.string.error_title_blank)
            }

            FormError.TITLE_TOO_LONG in errors -> {
                pluralStringResource(
                    R.plurals.error_title_too_long,
                    Activity.MAX_TITLE_LENGTH,
                    Activity.MAX_TITLE_LENGTH,
                )
            }

            else -> {
                null
            }
        }
    OutlinedTextField(
        value = title,
        onValueChange = { onEvent(EditorEvent.TitleChanged(it)) },
        label = { Text(stringResource(R.string.field_title)) },
        singleLine = true,
        isError = error != null,
        supportingText = { Text(error ?: "${title.trim().length} / ${Activity.MAX_TITLE_LENGTH}") },
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RepeatSection(
    form: ActivityForm,
    errors: Set<FormError>,
    onEvent: (EditorEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.section_repeat))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            RECURRING_KINDS.forEachIndexed { index, kind ->
                SegmentedButton(
                    selected = form.repeat == kind,
                    onClick = { onEvent(EditorEvent.RepeatChanged(kind)) },
                    shape = SegmentedButtonDefaults.itemShape(index, RECURRING_KINDS.size),
                ) { Text(stringResource(kind.labelRes())) }
            }
        }
        when (form.repeat) {
            RepeatKind.ONCE, RepeatKind.DAILY -> {
                Unit
            }

            RepeatKind.WEEKLY -> {
                val locale = currentLocale()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rememberOrderedWeekdays().forEach { day ->
                        FilterChip(
                            selected = day in form.weekdays,
                            onClick = { onEvent(EditorEvent.WeekdayToggled(day)) },
                            label = { Text(day.shortName(locale)) },
                        )
                    }
                }
                if (FormError.NO_WEEKDAY in errors) ErrorText(stringResource(R.string.error_no_weekday))
            }

            RepeatKind.EVERY_N_DAYS -> {
                Stepper(
                    value = intervalText(form.intervalDays),
                    onDecrease = { onEvent(EditorEvent.IntervalChanged(form.intervalDays - 1)) },
                    onIncrease = { onEvent(EditorEvent.IntervalChanged(form.intervalDays + 1)) },
                    canDecrease = form.intervalDays > ActivityForm.MIN_INTERVAL_DAYS,
                    canIncrease = form.intervalDays < RecurrenceRule.EveryNDays.MAX_INTERVAL,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeBlockSection(
    form: ActivityForm,
    onEvent: (EditorEvent) -> Unit,
) {
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val timeFormatter = rememberTimeFormatter()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.section_time_block))
        PickerRow(
            label = stringResource(R.string.field_starts_at),
            value = timeFormatter.format(form.startTime),
            onClick = { showTimePicker = true },
        )
        Text(stringResource(R.string.field_duration), style = MaterialTheme.typography.bodyLarge)
        Stepper(
            value = durationText(form.durationMinutes),
            onDecrease = {
                onEvent(
                    EditorEvent.DurationChanged(form.durationMinutes - ActivityForm.DURATION_STEP_MINUTES),
                )
            },
            onIncrease = {
                onEvent(
                    EditorEvent.DurationChanged(form.durationMinutes + ActivityForm.DURATION_STEP_MINUTES),
                )
            },
            canDecrease = form.durationMinutes > ActivityForm.MIN_DURATION_MINUTES,
            canIncrease = form.durationMinutes < ActivityForm.MAX_DURATION_MINUTES,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DURATION_PRESETS.forEach { minutes ->
                FilterChip(
                    selected = form.durationMinutes == minutes,
                    onClick = { onEvent(EditorEvent.DurationChanged(minutes)) },
                    label = { Text(durationText(minutes)) },
                )
            }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initial = form.startTime,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
            onConfirm = {
                onEvent(EditorEvent.StartTimeChanged(it))
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

private enum class DateField { START, END }

@Composable
private fun DatesSection(
    form: ActivityForm,
    errors: Set<FormError>,
    onEvent: (EditorEvent) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<DateField?>(null) }
    val dateFormatter = rememberDateFormatter()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.section_dates))
        PickerRow(
            label =
                stringResource(
                    if (form.repeat ==
                        RepeatKind.ONCE
                    ) {
                        R.string.field_date
                    } else {
                        R.string.field_starts_on
                    },
                ),
            value = dateFormatter.format(form.startDate),
            onClick = { editing = DateField.START },
        )
        // A one-off task has a single date.
        if (form.repeat != RepeatKind.ONCE) {
            EndDateFields(form, errors, onEditEnd = { editing = DateField.END }, onEvent = onEvent)
        }
        if (form.isSingleDay) {
            Text(
                stringResource(R.string.dates_single_day_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    editing?.let { field ->
        DatePickerModal(
            initial = if (field == DateField.START) form.startDate else form.endDate ?: form.startDate,
            onConfirm = { date: LocalDate ->
                onEvent(
                    if (field ==
                        DateField.START
                    ) {
                        EditorEvent.StartDateChanged(date)
                    } else {
                        EditorEvent.EndDateChanged(date)
                    },
                )
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun EndDateFields(
    form: ActivityForm,
    errors: Set<FormError>,
    onEditEnd: () -> Unit,
    onEvent: (EditorEvent) -> Unit,
) {
    val dateFormatter = rememberDateFormatter()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        form.endDate?.let { endDate ->
            PickerRow(
                label = stringResource(R.string.field_ends_on),
                value = dateFormatter.format(endDate),
                onClick = onEditEnd,
                error =
                    if (FormError.END_BEFORE_START in
                        errors
                    ) {
                        stringResource(R.string.error_end_before_start)
                    } else {
                        null
                    },
            )
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = form.endDate == null,
                        role = Role.Switch,
                        // Turning the end back on starts from a single day, the narrowest choice.
                        onValueChange = { noEnd ->
                            onEvent(EditorEvent.EndDateChanged(if (noEnd) null else form.startDate))
                        },
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.field_no_end_date),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            // The whole row toggles; the switch only shows the state.
            Switch(checked = form.endDate == null, onCheckedChange = null)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemindersSection(
    form: ActivityForm,
    onEvent: (EditorEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(stringResource(R.string.section_reminders))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActivityForm.REMINDER_CHOICES.forEach { minutes ->
                FilterChip(
                    selected = minutes in form.reminderMinutes,
                    onClick = { onEvent(EditorEvent.ReminderToggled(minutes)) },
                    label = { Text(reminderText(minutes)) },
                )
            }
        }
    }
}

@Composable
private fun ProjectLine(name: String) {
    Text(
        text = stringResource(R.string.task_of_project, name),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun RepeatKind.labelRes(): Int =
    when (this) {
        RepeatKind.ONCE -> R.string.repeat_once
        RepeatKind.DAILY -> R.string.repeat_daily
        RepeatKind.WEEKLY -> R.string.repeat_weekly
        RepeatKind.EVERY_N_DAYS -> R.string.repeat_every_n_days
    }

private fun EditorMessage.textRes(): Int =
    when (this) {
        EditorMessage.SAVE_FAILED -> R.string.message_save_failed
        EditorMessage.DELETE_FAILED -> R.string.message_delete_failed
        EditorMessage.NOT_FOUND -> R.string.message_not_found
    }

@PreviewLightDark
@Composable
private fun ActivityEditorScreenPreview() {
    CadenceTheme(dynamicColor = false) {
        ActivityEditorScreen(
            state =
                EditorUiState(
                    form =
                        ActivityForm
                            .new(
                                LocalDate.of(2026, 12, 7),
                            ).copy(title = "Deep work")
                            .withRepeat(RepeatKind.WEEKLY),
                    isNew = false,
                ),
            onEvent = {},
            onClose = {},
        )
    }
}
