package dev.exedrak.cadence.feature.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.common.attempt
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.agenda.ObserveAgenda
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import javax.inject.Inject

enum class AgendaMode { DAY, WEEK, MONTH }

/** Which period the agenda shows: the [mode] and any date inside it. */
data class AgendaSelection(
    val mode: AgendaMode,
    val anchor: LocalDate,
) {
    /** The month the selection is in; the month view shows it whole. */
    val month: YearMonth get() = YearMonth.from(anchor)

    /** The first day shown. A month starts on the first day of the week that contains its 1st, so rows are full weeks. */
    fun firstDay(weekFields: WeekFields): LocalDate =
        when (mode) {
            AgendaMode.DAY -> anchor
            AgendaMode.WEEK -> anchor.startOfWeek(weekFields)
            AgendaMode.MONTH -> month.atDay(1).startOfWeek(weekFields)
        }

    /** The last day shown, inclusive. A month ends on the last day of the week that contains its last day. */
    fun lastDay(weekFields: WeekFields): LocalDate =
        when (mode) {
            AgendaMode.DAY -> anchor
            AgendaMode.WEEK -> firstDay(weekFields).plusDays(DAYS_IN_WEEK - 1)
            AgendaMode.MONTH -> month.atEndOfMonth().startOfWeek(weekFields).plusDays(DAYS_IN_WEEK - 1)
        }

    fun shifted(periods: Long): AgendaSelection =
        copy(
            anchor =
                when (mode) {
                    AgendaMode.DAY -> anchor.plusDays(periods)
                    AgendaMode.WEEK -> anchor.plusWeeks(periods)
                    AgendaMode.MONTH -> anchor.plusMonths(periods)
                },
        )

    private fun LocalDate.startOfWeek(weekFields: WeekFields): LocalDate =
        with(TemporalAdjusters.previousOrSame(weekFields.firstDayOfWeek))

    private companion object {
        const val DAYS_IN_WEEK = 7L
    }
}

/** One day of the agenda with the entries that belong to it. */
data class AgendaDay(
    val date: LocalDate,
    val entries: List<AgendaEntry>,
)

sealed interface AgendaEvent {
    data object PreviousPeriod : AgendaEvent

    data object NextPeriod : AgendaEvent

    data object GoToToday : AgendaEvent

    data class ModeChanged(
        val mode: AgendaMode,
    ) : AgendaEvent

    /** Opens [date] in the day view, from a week header or a month cell. */
    data class OpenDay(
        val date: LocalDate,
    ) : AgendaEvent

    data class StatusChanged(
        val key: OccurrenceKey,
        val status: OccurrenceStatus,
    ) : AgendaEvent

    data object MessageShown : AgendaEvent
}

enum class AgendaMessage { LOAD_FAILED, UPDATE_FAILED }

data class AgendaUiState(
    val selection: AgendaSelection,
    val today: LocalDate,
    val days: List<AgendaDay> = emptyList(),
    /** Projects whose dates overlap the period, drawn as all-day bars. */
    val projects: List<Project> = emptyList(),
    val isLoading: Boolean = true,
    val message: AgendaMessage? = null,
) {
    val isShowingToday: Boolean
        get() =
            when (selection.mode) {
                // A month grid also shows days of the months around it; only today's own month counts.
                AgendaMode.MONTH -> selection.month == YearMonth.from(today)

                else -> days.any { it.date == today } || selection.anchor == today
            }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AgendaViewModel
    @Inject
    constructor(
        private val observeAgenda: ObserveAgenda,
        private val statuses: OccurrenceStatusRepository,
        clock: Clock,
        private val weekFields: WeekFields,
    ) : ViewModel() {
        private val zone = clock.zone
        private val today = LocalDate.now(clock)
        private val selection = MutableStateFlow(AgendaSelection(AgendaMode.DAY, today))
        private val message = MutableStateFlow<AgendaMessage?>(null)

        private val content =
            selection.flatMapLatest { current ->
                val from = current.firstDay(weekFields)
                val to = current.lastDay(weekFields)
                observeAgenda(from, to, zone)
                    .map { agenda ->
                        Content(current, groupByDay(agenda.entries, from, to), agenda.projects, failed = false)
                    }.onStart { emit(Content(current, days = null, projects = emptyList(), failed = false)) }
                    .catch { emit(Content(current, days = emptyList(), projects = emptyList(), failed = true)) }
            }

        val uiState: StateFlow<AgendaUiState> =
            combine(content, message) { content, message ->
                AgendaUiState(
                    selection = content.selection,
                    today = today,
                    days = content.days.orEmpty(),
                    projects = content.projects,
                    isLoading = content.days == null,
                    message = message ?: AgendaMessage.LOAD_FAILED.takeIf { content.failed },
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = AgendaUiState(selection = selection.value, today = today),
            )

        fun onEvent(event: AgendaEvent) {
            when (event) {
                AgendaEvent.PreviousPeriod -> selection.update { it.shifted(-1) }
                AgendaEvent.NextPeriod -> selection.update { it.shifted(1) }
                AgendaEvent.GoToToday -> selection.update { it.copy(anchor = today) }
                is AgendaEvent.ModeChanged -> selection.update { it.copy(mode = event.mode) }
                is AgendaEvent.OpenDay -> selection.value = AgendaSelection(AgendaMode.DAY, event.date)
                is AgendaEvent.StatusChanged -> setStatus(event.key, event.status)
                AgendaEvent.MessageShown -> message.value = null
            }
        }

        private fun setStatus(
            key: OccurrenceKey,
            status: OccurrenceStatus,
        ) {
            viewModelScope.launch {
                attempt { statuses.setStatus(key, status) }
                    .onFailure { message.value = AgendaMessage.UPDATE_FAILED }
            }
        }

        /** `days == null` while loading. */
        private data class Content(
            val selection: AgendaSelection,
            val days: List<AgendaDay>?,
            val projects: List<Project>,
            val failed: Boolean,
        )

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
        }
    }

/**
 * One [AgendaDay] per date in `[from, to]`, empty days included. A block that started the evening before [from]
 * is shown on [from], the first day it overlaps.
 */
internal fun groupByDay(
    entries: List<AgendaEntry>,
    from: LocalDate,
    to: LocalDate,
): List<AgendaDay> {
    val byDate = entries.groupBy { maxOf(it.occurrence.date, from) }
    return generateSequence(from) { it.plusDays(1) }
        .takeWhile { !it.isAfter(to) }
        .map { date -> AgendaDay(date, byDate[date].orEmpty()) }
        .toList()
}
