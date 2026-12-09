package dev.exedrak.cadence.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.common.attempt
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.repository.ActivityRepository
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import dev.exedrak.cadence.navigation.ActivityEditorDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** Every user interaction the editor screen can send. */
sealed interface EditorEvent {
    data class TitleChanged(
        val title: String,
    ) : EditorEvent

    data class RepeatChanged(
        val kind: RepeatKind,
    ) : EditorEvent

    data class WeekdayToggled(
        val day: DayOfWeek,
    ) : EditorEvent

    data class IntervalChanged(
        val days: Int,
    ) : EditorEvent

    data class StartTimeChanged(
        val time: LocalTime,
    ) : EditorEvent

    data class DurationChanged(
        val minutes: Int,
    ) : EditorEvent

    data class StartDateChanged(
        val date: LocalDate,
    ) : EditorEvent

    data class EndDateChanged(
        val date: LocalDate?,
    ) : EditorEvent

    data class ReminderToggled(
        val minutes: Int,
    ) : EditorEvent

    data class ColorSelected(
        val color: ActivityColor,
    ) : EditorEvent

    data object Save : EditorEvent

    data object Delete : EditorEvent

    data object MessageShown : EditorEvent
}

/** One-off feedback for the user, cleared with [EditorEvent.MessageShown]. */
enum class EditorMessage { SAVE_FAILED, DELETE_FAILED, NOT_FOUND }

data class EditorUiState(
    val form: ActivityForm,
    val isNew: Boolean,
    /** Name of the project a task belongs to; `null` for a standalone activity. */
    val projectName: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    /** Errors are only shown after the first save attempt, then kept up to date while editing. */
    val errors: Set<FormError> = emptySet(),
    val message: EditorMessage? = null,
    /** True once the activity was saved or deleted; the screen should close. */
    val isFinished: Boolean = false,
)

@HiltViewModel
class ActivityEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: ActivityRepository,
        private val projects: ProjectRepository,
        clock: Clock,
    ) : ViewModel() {
        private val activityId: ActivityId? =
            savedStateHandle.get<Long>(ActivityEditorDestination.ARG_ACTIVITY_ID)?.let(::ActivityId)

        /** Set when creating a task of a project. */
        private val newTaskProjectId: ProjectId? =
            savedStateHandle.get<Long>(ActivityEditorDestination.ARG_PROJECT_ID)?.let(::ProjectId)

        private val today = LocalDate.now(clock)

        private val _uiState =
            MutableStateFlow(
                EditorUiState(
                    form = ActivityForm.new(today = today),
                    isNew = activityId == null,
                    isLoading = activityId != null || newTaskProjectId != null,
                ),
            )
        val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

        private var hasTriedToSave = false

        /** Set once the user picks a color, so the suggestion below never overrides their choice. */
        private var colorChosen = false

        init {
            when {
                activityId != null -> load(activityId)
                newTaskProjectId != null -> startTask(newTaskProjectId)
                else -> suggestColor()
            }
        }

        /** A new activity starts with the least-used color, so blocks are easy to tell apart in the calendar. */
        private fun suggestColor() {
            viewModelScope.launch {
                val existing = attempt { repository.observeAll().first() }.getOrNull() ?: return@launch
                if (!colorChosen) updateForm { copy(color = ActivityColor.suggestedFor(existing)) }
            }
        }

        fun onEvent(event: EditorEvent) {
            when (event) {
                is EditorEvent.TitleChanged -> {
                    updateForm { copy(title = event.title) }
                }

                is EditorEvent.RepeatChanged -> {
                    updateForm { withRepeat(event.kind) }
                }

                is EditorEvent.WeekdayToggled -> {
                    updateForm { withWeekdayToggled(event.day) }
                }

                is EditorEvent.IntervalChanged -> {
                    updateForm { withIntervalDays(event.days) }
                }

                is EditorEvent.StartTimeChanged -> {
                    updateForm { copy(startTime = event.time) }
                }

                is EditorEvent.DurationChanged -> {
                    updateForm { withDurationMinutes(event.minutes) }
                }

                is EditorEvent.StartDateChanged -> {
                    updateForm { copy(startDate = event.date) }
                }

                is EditorEvent.EndDateChanged -> {
                    updateForm { copy(endDate = event.date) }
                }

                is EditorEvent.ReminderToggled -> {
                    updateForm { withReminderToggled(event.minutes) }
                }

                is EditorEvent.ColorSelected -> {
                    colorChosen = true
                    updateForm { copy(color = event.color) }
                }

                EditorEvent.Save -> {
                    save()
                }

                EditorEvent.Delete -> {
                    delete()
                }

                EditorEvent.MessageShown -> {
                    _uiState.update { it.copy(message = null) }
                }
            }
        }

        private fun load(id: ActivityId) {
            viewModelScope.launch {
                val activity = attempt { repository.get(id) }.getOrNull()
                val project = activity?.projectId?.let { attempt { projects.get(it) }.getOrNull() }
                _uiState.update { state ->
                    if (activity == null) {
                        state.copy(isLoading = false, message = EditorMessage.NOT_FOUND, isFinished = true)
                    } else {
                        val form = ActivityForm.from(activity)
                        state.copy(
                            isLoading = false,
                            // A task is shown in its project's current color.
                            form = project?.let { form.copy(color = it.color) } ?: form,
                            projectName = project?.name,
                        )
                    }
                }
            }
        }

        private fun startTask(projectId: ProjectId) {
            viewModelScope.launch {
                val project = attempt { projects.get(projectId) }.getOrNull()
                _uiState.update { state ->
                    if (project == null) {
                        state.copy(isLoading = false, message = EditorMessage.NOT_FOUND, isFinished = true)
                    } else {
                        state.copy(
                            isLoading = false,
                            form = ActivityForm.newTask(project, today),
                            projectName = project.name,
                        )
                    }
                }
            }
        }

        private fun updateForm(change: ActivityForm.() -> ActivityForm) {
            _uiState.update { state ->
                val form = state.form.change()
                state.copy(form = form, errors = if (hasTriedToSave) form.errorsOrEmpty() else emptySet())
            }
        }

        private fun save() {
            val state = _uiState.value
            if (state.isSaving || state.isLoading) return
            hasTriedToSave = true
            when (val validation = state.form.validate()) {
                is FormValidation.Invalid -> _uiState.update { it.copy(errors = validation.errors) }
                is FormValidation.Valid -> persist(validation)
            }
        }

        private fun persist(validation: FormValidation.Valid) {
            _uiState.update { it.copy(isSaving = true, errors = emptySet()) }
            viewModelScope.launch {
                val saved =
                    attempt {
                        if (activityId == null) {
                            repository.create(validation.draft)
                            true
                        } else {
                            repository.update(validation.draft.withId(activityId))
                        }
                    }
                _uiState.update { state ->
                    saved.fold(
                        onSuccess = { found ->
                            if (found) {
                                state.copy(isSaving = false, isFinished = true)
                            } else {
                                state.copy(isSaving = false, message = EditorMessage.NOT_FOUND, isFinished = true)
                            }
                        },
                        onFailure = { state.copy(isSaving = false, message = EditorMessage.SAVE_FAILED) },
                    )
                }
            }
        }

        private fun delete() {
            val id = activityId ?: return
            viewModelScope.launch {
                val result = attempt { repository.delete(id) }
                _uiState.update { state ->
                    if (result.isSuccess) {
                        state.copy(isFinished = true)
                    } else {
                        state.copy(message = EditorMessage.DELETE_FAILED)
                    }
                }
            }
        }
    }

private fun ActivityForm.errorsOrEmpty(): Set<FormError> = (validate() as? FormValidation.Invalid)?.errors.orEmpty()
