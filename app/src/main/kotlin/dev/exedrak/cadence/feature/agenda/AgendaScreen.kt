package dev.exedrak.cadence.feature.agenda

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.agenda.buildAgenda
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.feature.reminders.ReminderStatusBanner
import dev.exedrak.cadence.feature.update.UpdateBanner
import dev.exedrak.cadence.ui.format.relativeDayText
import dev.exedrak.cadence.ui.format.rememberSkeletonFormatter
import dev.exedrak.cadence.ui.format.rememberTimeFormatter
import dev.exedrak.cadence.ui.timeline.DayTimeline
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable
fun AgendaRoute(
    onCreateActivity: () -> Unit,
    onEditActivity: (ActivityId) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AgendaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val now by rememberCurrentMinute()
    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = state.message?.let { stringResource(it.textRes()) }

    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            viewModel.onEvent(AgendaEvent.MessageShown)
        }
    }

    AgendaScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onCreateActivity = onCreateActivity,
        onEditActivity = onEditActivity,
        modifier = modifier,
        now = now,
        snackbarHostState = snackbarHostState,
        banner = {
            Column {
                UpdateBanner(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                ReminderStatusBanner(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
    state: AgendaUiState,
    onEvent: (AgendaEvent) -> Unit,
    onCreateActivity: () -> Unit,
    onEditActivity: (ActivityId) -> Unit,
    modifier: Modifier = Modifier,
    now: LocalDateTime? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    banner: @Composable () -> Unit = {},
) {
    // Saved as plain values so the sheet survives configuration changes.
    var selectedActivityId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected =
        state.days
            .asSequence()
            .flatMap { it.entries }
            .firstOrNull {
                it.key.activityId.value == selectedActivityId && it.key.date.toEpochDay() == selectedEpochDay
            }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(periodTitle(state)) },
                actions = {
                    IconButton(onClick = { onEvent(AgendaEvent.PreviousPeriod) }) {
                        Icon(
                            painterResource(CadenceIcons.ChevronLeft),
                            contentDescription = stringResource(R.string.action_previous_period),
                        )
                    }
                    if (!state.isShowingToday) {
                        TextButton(onClick = { onEvent(AgendaEvent.GoToToday) }) {
                            Text(stringResource(R.string.action_go_to_today))
                        }
                    }
                    IconButton(onClick = { onEvent(AgendaEvent.NextPeriod) }) {
                        Icon(
                            painterResource(CadenceIcons.ChevronRight),
                            contentDescription = stringResource(R.string.action_next_period),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateActivity) {
                Icon(
                    painterResource(CadenceIcons.Add),
                    contentDescription = stringResource(R.string.action_new_activity),
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ModeSelector(
                mode = state.selection.mode,
                onModeChange = { onEvent(AgendaEvent.ModeChanged(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            banner()
            val onOpen = { entry: AgendaEntry ->
                selectedActivityId = entry.key.activityId.value
                selectedEpochDay = entry.key.date.toEpochDay()
            }
            val day = state.days.firstOrNull()
            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (state.selection.mode == AgendaMode.DAY && day != null) {
                if (day.entries.isEmpty()) EmptyDayText(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                DayTimeline(
                    date = day.date,
                    entries = day.entries,
                    now = now?.takeIf { it.toLocalDate() == day.date }?.toLocalTime(),
                    onOpen = onOpen,
                    onStatusChange = { entry, status -> onEvent(AgendaEvent.StatusChanged(entry.key, status)) },
                    contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                    state.days.forEach { day ->
                        agendaDay(
                            day = day,
                            showHeader = state.selection.mode == AgendaMode.WEEK,
                            today = state.today,
                            onEvent = onEvent,
                            onOpen = onOpen,
                        )
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        OccurrenceActionsSheet(
            entry = entry,
            today = state.today,
            onStatusChange = { onEvent(AgendaEvent.StatusChanged(entry.key, it)) },
            onEditActivity = { onEditActivity(entry.activity.id) },
            onDismiss = {
                selectedActivityId = null
                selectedEpochDay = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSelector(
    mode: AgendaMode,
    onModeChange: (AgendaMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        AgendaMode.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = mode == option,
                onClick = { onModeChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, AgendaMode.entries.size),
            ) {
                Text(
                    stringResource(
                        if (option ==
                            AgendaMode.DAY
                        ) {
                            R.string.agenda_mode_day
                        } else {
                            R.string.agenda_mode_week
                        },
                    ),
                )
            }
        }
    }
}

private fun LazyListScope.agendaDay(
    day: AgendaDay,
    showHeader: Boolean,
    today: LocalDate,
    onEvent: (AgendaEvent) -> Unit,
    onOpen: (AgendaEntry) -> Unit,
) {
    if (showHeader) {
        item(key = "header-${day.date}") {
            Text(
                text = relativeDayText(day.date, today),
                style = MaterialTheme.typography.titleSmall,
                color =
                    if (day.date ==
                        today
                    ) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                modifier =
                    Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                        .semantics { heading() },
            )
        }
    }
    if (day.entries.isEmpty()) {
        item(key = "empty-${day.date}") {
            EmptyDayText(Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
    items(day.entries, key = { "${it.key.activityId.value}-${it.key.date}" }) { entry ->
        AgendaEntryRow(
            entry = entry,
            onDoneChange = { done ->
                onEvent(
                    AgendaEvent.StatusChanged(entry.key, if (done) OccurrenceStatus.DONE else OccurrenceStatus.PENDING),
                )
            },
            onClick = { onOpen(entry) },
        )
    }
}

@Composable
private fun EmptyDayText(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.agenda_empty_day),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** The local date and time, updated at the start of every minute for the timeline's now-line. */
@Composable
private fun rememberCurrentMinute(): State<LocalDateTime> =
    produceState(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)) {
        while (true) {
            val current = LocalDateTime.now()
            val nextMinute = current.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(Duration.between(current, nextMinute).toMillis())
            value = nextMinute
        }
    }

@Composable
private fun AgendaEntryRow(
    entry: AgendaEntry,
    onDoneChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeFormatter = rememberTimeFormatter()
    val interval = entry.occurrence.interval
    val isSkipped = entry.status == OccurrenceStatus.SKIPPED
    val colors = MaterialTheme.colorScheme
    val doneLabel = stringResource(R.string.status_done)
    val timeColumnWidth = rememberTimeColumnWidth(timeFormatter)
    val supporting =
        when {
            entry.status == OccurrenceStatus.DONE -> stringResource(R.string.status_done)
            isSkipped -> stringResource(R.string.status_skipped)
            entry.hasConflict -> stringResource(R.string.agenda_conflict)
            else -> null
        }

    val start = timeFormatter.format(interval.start)
    val end = timeFormatter.format(interval.end)
    val timeRangeDescription = stringResource(R.string.a11y_time_range, start, end)

    ListItem(
        modifier = modifier.clickable(onClickLabel = stringResource(R.string.a11y_show_options), onClick = onClick),
        leadingContent = {
            // Read as "9:00 AM to 11:00 AM" instead of two unrelated times.
            Column(
                Modifier.width(timeColumnWidth).clearAndSetSemantics { contentDescription = timeRangeDescription },
                horizontalAlignment = Alignment.End,
            ) {
                Text(start, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                Text(
                    end,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        headlineContent = {
            Text(
                text = entry.activity.title,
                textDecoration = if (entry.status == OccurrenceStatus.DONE) TextDecoration.LineThrough else null,
                color = if (isSkipped) colors.onSurfaceVariant else colors.onSurface,
            )
        },
        supportingContent =
            supporting?.let {
                {
                    Text(
                        text = it,
                        color =
                            if (entry.hasConflict && entry.status == OccurrenceStatus.PENDING) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            },
        trailingContent = {
            Checkbox(
                checked = entry.status == OccurrenceStatus.DONE,
                onCheckedChange = onDoneChange,
                modifier = Modifier.semantics { contentDescription = "$doneLabel: ${entry.activity.title}" },
            )
        },
    )
}

@Composable
private fun periodTitle(state: AgendaUiState): String {
    val first = state.days.firstOrNull()?.date ?: state.selection.anchor
    val last = state.days.lastOrNull()?.date ?: state.selection.anchor
    val shortDate = rememberSkeletonFormatter("MMMd")
    return when (state.selection.mode) {
        AgendaMode.DAY -> relativeDayText(first, state.today)
        AgendaMode.WEEK -> stringResource(R.string.week_range, shortDate.format(first), shortDate.format(last))
    }
}

private fun AgendaMessage.textRes(): Int =
    when (this) {
        AgendaMessage.LOAD_FAILED -> R.string.agenda_load_failed
        AgendaMessage.UPDATE_FAILED -> R.string.agenda_update_failed
    }

@PreviewLightDark
@Composable
private fun AgendaScreenPreview() {
    val today = LocalDate.of(2026, 12, 9)

    fun activity(
        id: Long,
        title: String,
        start: LocalTime,
        minutes: Long,
    ) = Activity(
        ActivityId(id),
        title,
        Schedule(RecurrenceRule.Daily, today),
        TimeBox(start, Duration.ofMinutes(minutes)),
    )
    val activities =
        listOf(
            activity(1, "Workout", LocalTime.of(7, 0), 45).copy(color = ActivityColor.ORANGE),
            activity(2, "Deep work", LocalTime.of(9, 0), 120).copy(color = ActivityColor.BLUE),
            activity(3, "Team sync", LocalTime.of(10, 30), 30).copy(color = ActivityColor.PURPLE),
        )
    val entries =
        buildAgenda(
            activities,
            mapOf(OccurrenceKey(ActivityId(1), today) to OccurrenceStatus.DONE),
            today,
            today,
            ZoneId.of("America/Bogota"),
        )
    CadenceTheme(dynamicColor = false) {
        AgendaScreen(
            state =
                AgendaUiState(
                    selection = AgendaSelection(AgendaMode.DAY, today),
                    today = today,
                    days = listOf(AgendaDay(today, entries)),
                    isLoading = false,
                ),
            onEvent = {},
            onCreateActivity = {},
            onEditActivity = {},
            now = today.atTime(9, 40),
        )
    }
}

/**
 * A width that fits any start time in this format and font size, so titles line up whether a row starts at
 * 9:00 AM or 10:30 AM.
 */
@Composable
private fun rememberTimeColumnWidth(formatter: DateTimeFormatter): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    return remember(formatter, style, density) {
        // Two-digit hours are the widest; "AM" and "PM" differ in width, so measure both halves of the day.
        val widest =
            listOf(LocalTime.of(10, 58), LocalTime.of(22, 58)).maxOf { time ->
                measurer.measure(formatter.format(time), style).size.width
            }
        with(density) { widest.toDp() }
    }
}
