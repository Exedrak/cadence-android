package dev.exedrak.cadence.feature.projects

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.exedrak.cadence.common.attempt
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectDraft
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.repository.ProjectRepository
import dev.exedrak.cadence.navigation.ProjectEditorDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

enum class ProjectFormError { BLANK_NAME, NAME_TOO_LONG, END_BEFORE_START }

/** Editable state of the project editor; may be invalid while the user types. */
data class ProjectForm(
    val name: String = "",
    val color: ActivityColor = ActivityColor.DEFAULT,
    val startDate: LocalDate,
    val endDate: LocalDate,
) {
    fun errors(): Set<ProjectFormError> =
        buildSet {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) add(ProjectFormError.BLANK_NAME)
            if (trimmed.length > Project.MAX_NAME_LENGTH) add(ProjectFormError.NAME_TOO_LONG)
            if (endDate.isBefore(startDate)) add(ProjectFormError.END_BEFORE_START)
        }

    fun toDraft(): ProjectDraft = ProjectDraft(name.trim(), color, startDate, endDate)

    /** Moving the start keeps the project's length, so the end is never left before it. */
    fun withStartDate(date: LocalDate): ProjectForm =
        copy(
            startDate = date,
            endDate =
                endDate.plusDays(
                    java.time.temporal.ChronoUnit.DAYS
                        .between(startDate, date),
                ),
        )

    companion object {
        /** A new project runs two weeks from today by default. */
        const val DEFAULT_LENGTH_DAYS = 13L

        fun from(project: Project): ProjectForm =
            ProjectForm(project.name, project.color, project.startDate, project.endDate)
    }
}

sealed interface ProjectEditorEvent {
    data class NameChanged(
        val name: String,
    ) : ProjectEditorEvent

    data class ColorSelected(
        val color: ActivityColor,
    ) : ProjectEditorEvent

    data class StartDateChanged(
        val date: LocalDate,
    ) : ProjectEditorEvent

    data class EndDateChanged(
        val date: LocalDate,
    ) : ProjectEditorEvent

    data object Save : ProjectEditorEvent

    data object Delete : ProjectEditorEvent

    data object MessageShown : ProjectEditorEvent
}

enum class ProjectEditorMessage { SAVE_FAILED, DELETE_FAILED, NOT_FOUND }

/** How the editor finished, so the caller knows where to go next. */
sealed interface ProjectEditorResult {
    data class Created(
        val id: ProjectId,
    ) : ProjectEditorResult

    data object Saved : ProjectEditorResult

    data object Deleted : ProjectEditorResult

    data object Missing : ProjectEditorResult
}

data class ProjectEditorUiState(
    val form: ProjectForm,
    val isNew: Boolean,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errors: Set<ProjectFormError> = emptySet(),
    val message: ProjectEditorMessage? = null,
    val result: ProjectEditorResult? = null,
)

@HiltViewModel
class ProjectEditorViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: ProjectRepository,
        clock: Clock,
    ) : ViewModel() {
        private val projectId: ProjectId? =
            savedStateHandle.get<Long>(ProjectEditorDestination.ARG_PROJECT_ID)?.let(::ProjectId)

        private val _uiState =
            LocalDate.now(clock).let { today ->
                MutableStateFlow(
                    ProjectEditorUiState(
                        form =
                            ProjectForm(
                                startDate = today,
                                endDate = today.plusDays(ProjectForm.DEFAULT_LENGTH_DAYS),
                            ),
                        isNew = projectId == null,
                        isLoading = projectId != null,
                    ),
                )
            }
        val uiState: StateFlow<ProjectEditorUiState> = _uiState.asStateFlow()

        private var hasTriedToSave = false
        private var colorChosen = false

        init {
            if (projectId == null) suggestColor() else load(projectId)
        }

        fun onEvent(event: ProjectEditorEvent) {
            when (event) {
                is ProjectEditorEvent.NameChanged -> {
                    updateForm { copy(name = event.name) }
                }

                is ProjectEditorEvent.ColorSelected -> {
                    colorChosen = true
                    updateForm { copy(color = event.color) }
                }

                is ProjectEditorEvent.StartDateChanged -> {
                    updateForm { withStartDate(event.date) }
                }

                is ProjectEditorEvent.EndDateChanged -> {
                    updateForm { copy(endDate = event.date) }
                }

                ProjectEditorEvent.Save -> {
                    save()
                }

                ProjectEditorEvent.Delete -> {
                    delete()
                }

                ProjectEditorEvent.MessageShown -> {
                    _uiState.update { it.copy(message = null) }
                }
            }
        }

        /** A new project starts with the color its siblings use least, so bars are easy to tell apart. */
        private fun suggestColor() {
            viewModelScope.launch {
                val existing = attempt { repository.observeAll().first() }.getOrNull() ?: return@launch
                val uses = existing.groupingBy { it.color }.eachCount()
                val suggested = ActivityColor.entries.minBy { uses[it] ?: 0 }
                if (!colorChosen) updateForm { copy(color = suggested) }
            }
        }

        private fun load(id: ProjectId) {
            viewModelScope.launch {
                val project = attempt { repository.get(id) }.getOrNull()
                _uiState.update { state ->
                    if (project == null) {
                        state.copy(
                            isLoading = false,
                            message = ProjectEditorMessage.NOT_FOUND,
                            result = ProjectEditorResult.Missing,
                        )
                    } else {
                        state.copy(isLoading = false, form = ProjectForm.from(project))
                    }
                }
            }
        }

        private fun updateForm(change: ProjectForm.() -> ProjectForm) {
            _uiState.update { state ->
                val form = state.form.change()
                state.copy(form = form, errors = if (hasTriedToSave) form.errors() else emptySet())
            }
        }

        private fun save() {
            val state = _uiState.value
            if (state.isSaving || state.isLoading) return
            hasTriedToSave = true
            val errors = state.form.errors()
            if (errors.isNotEmpty()) {
                _uiState.update { it.copy(errors = errors) }
                return
            }
            _uiState.update { it.copy(isSaving = true, errors = emptySet()) }
            viewModelScope.launch {
                val draft = state.form.toDraft()
                val outcome =
                    attempt {
                        if (projectId == null) {
                            ProjectEditorResult.Created(repository.create(draft).id)
                        } else if (repository.update(draft.withId(projectId))) {
                            ProjectEditorResult.Saved
                        } else {
                            ProjectEditorResult.Missing
                        }
                    }
                _uiState.update { current ->
                    outcome.fold(
                        onSuccess = { result ->
                            current.copy(
                                isSaving = false,
                                result = result,
                                message =
                                    ProjectEditorMessage.NOT_FOUND.takeIf {
                                        result == ProjectEditorResult.Missing
                                    },
                            )
                        },
                        onFailure = { current.copy(isSaving = false, message = ProjectEditorMessage.SAVE_FAILED) },
                    )
                }
            }
        }

        private fun delete() {
            val id = projectId ?: return
            viewModelScope.launch {
                val deleted = attempt { repository.delete(id) }
                _uiState.update { state ->
                    if (deleted.isSuccess) {
                        state.copy(result = ProjectEditorResult.Deleted)
                    } else {
                        state.copy(message = ProjectEditorMessage.DELETE_FAILED)
                    }
                }
            }
        }
    }
