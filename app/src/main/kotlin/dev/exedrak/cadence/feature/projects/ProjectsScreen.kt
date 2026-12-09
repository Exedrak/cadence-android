package dev.exedrak.cadence.feature.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.project.ProjectOverview
import dev.exedrak.cadence.ui.component.CenteredMessage

@Composable
fun ProjectsRoute(
    onCreateProject: () -> Unit,
    onOpenProject: (ProjectId) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProjectsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProjectsScreen(state, onCreateProject, onOpenProject, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    state: ProjectsUiState,
    onCreateProject: () -> Unit,
    onOpenProject: (ProjectId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.nav_projects)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateProject,
                icon = { Icon(painterResource(CadenceIcons.Add), contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_project)) },
            )
        },
    ) { padding ->
        when (state) {
            ProjectsUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            ProjectsUiState.LoadFailed -> {
                CenteredMessage(stringResource(R.string.projects_load_failed), Modifier.padding(padding))
            }

            is ProjectsUiState.Loaded -> {
                if (state.isEmpty) {
                    CenteredMessage(
                        title = stringResource(R.string.projects_empty_title),
                        body = stringResource(R.string.projects_empty_body),
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    ProjectList(state, onOpenProject, padding)
                }
            }
        }
    }
}

@Composable
private fun ProjectList(
    state: ProjectsUiState.Loaded,
    onOpenProject: (ProjectId) -> Unit,
    padding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        // Extra bottom space so the last card is not hidden behind the floating action button.
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
    ) {
        projectItems(state.current, onOpenProject)
        if (state.finished.isNotEmpty()) {
            item(key = "finished") {
                Text(
                    text = stringResource(R.string.projects_finished),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp).semantics { heading() },
                )
            }
            projectItems(state.finished, onOpenProject)
        }
    }
}

private fun LazyListScope.projectItems(
    projects: List<ProjectOverview>,
    onOpenProject: (ProjectId) -> Unit,
) {
    items(projects, key = { it.project.id.value }) { overview ->
        ProjectCard(overview, onClick = { onOpenProject(overview.project.id) })
    }
}
