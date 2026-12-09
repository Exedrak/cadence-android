package dev.exedrak.cadence.feature.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.project.ProjectOverview
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.format.dateRangeText

/** "2 of 5 tasks done", or "No tasks yet". */
@Composable
internal fun progressText(overview: ProjectOverview): String =
    if (overview.tasks.isEmpty()) {
        stringResource(R.string.project_no_tasks)
    } else {
        pluralStringResource(R.plurals.project_progress, overview.total, overview.done, overview.total)
    }

/** A bar showing [ProjectOverview.progress] in the project's color, with the counts below it. */
@Composable
internal fun ProjectProgress(
    overview: ProjectOverview,
    modifier: Modifier = Modifier,
) {
    val colors = overview.project.color.blockColors()
    val text = progressText(overview)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = text },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LinearProgressIndicator(
            progress = { overview.progress },
            color = colors.accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth().height(6.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** One project in the list: its color, name, dates and progress. */
@Composable
internal fun ProjectCard(
    overview: ProjectOverview,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = overview.project.color.blockColors()
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(colors.accent))
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = overview.project.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dateRangeText(overview.project.startDate, overview.project.endDate),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ProjectProgress(overview, Modifier.padding(top = 8.dp))
            }
        }
    }
}
