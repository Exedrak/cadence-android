package dev.exedrak.cadence.feature.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.project.ProjectOverview
import dev.exedrak.cadence.core.domain.project.ProjectTask
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.format.dateRangeText
import dev.exedrak.cadence.ui.format.scheduleSummary

@Composable
fun ProjectDetailRoute(
    onBack: () -> Unit,
    onEditProject: (ProjectId) -> Unit,
    onAddTask: (ProjectId) -> Unit,
    onEditTask: (ActivityId) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProjectDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentOnBack by rememberUpdatedState(onBack)
    val failedText = stringResource(R.string.agenda_update_failed)

    // A deleted project has nothing left to show.
    LaunchedEffect(state) {
        when (val current = state) {
            ProjectDetailUiState.Gone -> {
                currentOnBack()
            }

            is ProjectDetailUiState.Loaded -> {
                if (current.updateFailed) {
                    snackbarHostState.showSnackbar(failedText)
                    viewModel.onEvent(ProjectDetailEvent.MessageShown)
                }
            }

            ProjectDetailUiState.Loading -> {
                Unit
            }
        }
    }

    ProjectDetailScreen(
        state = state,
        onBack = onBack,
        onEditProject = onEditProject,
        onAddTask = onAddTask,
        onEditTask = onEditTask,
        onToggleTask = { viewModel.onEvent(ProjectDetailEvent.TaskToggled(it)) },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    state: ProjectDetailUiState,
    onBack: () -> Unit,
    onEditProject: (ProjectId) -> Unit,
    onAddTask: (ProjectId) -> Unit,
    onEditTask: (ActivityId) -> Unit,
    onToggleTask: (ProjectTask) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val overview = (state as? ProjectDetailUiState.Loaded)?.overview
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(overview?.project?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(CadenceIcons.ArrowBack), stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (overview != null) {
                        IconButton(onClick = { onEditProject(overview.project.id) }) {
                            Icon(painterResource(CadenceIcons.Edit), stringResource(R.string.action_edit_project))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (overview != null) {
                ExtendedFloatingActionButton(
                    onClick = { onAddTask(overview.project.id) },
                    icon = { Icon(painterResource(CadenceIcons.Add), contentDescription = null) },
                    text = { Text(stringResource(R.string.action_new_task)) },
                )
            }
        },
    ) { padding ->
        if (overview == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            ProjectDetailContent(overview, onEditTask, onToggleTask, padding)
        }
    }
}

@Composable
private fun ProjectDetailContent(
    overview: ProjectOverview,
    onEditTask: (ActivityId) -> Unit,
    onToggleTask: (ProjectTask) -> Unit,
    padding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 88.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = dateRangeText(overview.project.startDate, overview.project.endDate),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProjectProgress(overview)
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
        }
        if (overview.tasks.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.project_tasks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(overview.tasks, key = { it.activity.id.value }) { task ->
            TaskRow(task, onEdit = { onEditTask(task.activity.id) }, onToggle = { onToggleTask(task) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun TaskRow(
    task: ProjectTask,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
) {
    val skipped = task.status == OccurrenceStatus.SKIPPED
    val summary = scheduleSummary(task.activity)
    val accent =
        task.activity.color
            .blockColors()
            .accent
    val titleColor = if (skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val checkboxLabel = "${stringResource(R.string.status_done)}: ${task.activity.title}"
    ListItem(
        leadingContent = {
            Checkbox(
                checked = task.isDone,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = accent),
                modifier = Modifier.semantics { contentDescription = checkboxLabel },
            )
        },
        headlineContent = {
            Text(
                text = task.activity.title,
                textDecoration = if (task.isDone || skipped) TextDecoration.LineThrough else null,
                color = titleColor,
            )
        },
        supportingContent = {
            val skippedText = stringResource(R.string.status_skipped)
            Text(if (skipped) stringResource(R.string.summary_separator, summary, skippedText) else summary)
        },
        modifier = Modifier.clickable(onClick = onEdit),
    )
}
