package dev.exedrak.cadence.feature.activities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.designsystem.theme.CadenceTheme
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.ui.format.scheduleSummary
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun ActivitiesRoute(
    onCreateActivity: () -> Unit,
    onOpenActivity: (ActivityId) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivitiesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ActivitiesScreen(
        state = state,
        onCreateActivity = onCreateActivity,
        onOpenActivity = onOpenActivity,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitiesScreen(
    state: ActivitiesUiState,
    onCreateActivity: () -> Unit,
    onOpenActivity: (ActivityId) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            painterResource(CadenceIcons.Settings),
                            contentDescription = stringResource(R.string.action_open_settings),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateActivity,
                icon = { Icon(painterResource(CadenceIcons.Add), contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_activity)) },
            )
        },
    ) { padding ->
        when (state) {
            ActivitiesUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            ActivitiesUiState.LoadFailed -> {
                CenteredMessage(
                    title = stringResource(R.string.activities_load_failed),
                    modifier = Modifier.padding(padding),
                )
            }

            is ActivitiesUiState.Loaded -> {
                if (state.activities.isEmpty()) {
                    CenteredMessage(
                        title = stringResource(R.string.activities_empty_title),
                        body = stringResource(R.string.activities_empty_body),
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    ActivityList(state.activities, onOpenActivity, contentPadding = padding)
                }
            }
        }
    }
}

@Composable
private fun ActivityList(
    activities: List<Activity>,
    onOpenActivity: (ActivityId) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Extra bottom space so the last row is not hidden behind the floating action button.
        contentPadding =
            PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom =
                    contentPadding.calculateBottomPadding() + 88.dp,
            ),
    ) {
        items(activities, key = { it.id.value }) { activity ->
            ListItem(
                headlineContent = { Text(activity.title) },
                supportingContent = { Text(scheduleSummary(activity)) },
                modifier = Modifier.clickable { onOpenActivity(activity.id) },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun CenteredMessage(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun ActivitiesScreenPreview() {
    val start = LocalDate.of(2026, 12, 7)
    val activities =
        listOf(
            Activity(
                ActivityId(1),
                "Deep work",
                Schedule(RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)), start),
                TimeBox(LocalTime.of(9, 0), Duration.ofMinutes(90)),
            ),
            Activity(
                ActivityId(2),
                "Workout",
                Schedule(RecurrenceRule.EveryNDays(2), start),
                TimeBox(LocalTime.of(7, 0), Duration.ofMinutes(45)),
            ),
        )
    CadenceTheme(dynamicColor = false) {
        ActivitiesScreen(ActivitiesUiState.Loaded(activities), onCreateActivity = {}, onOpenActivity = {})
    }
}
