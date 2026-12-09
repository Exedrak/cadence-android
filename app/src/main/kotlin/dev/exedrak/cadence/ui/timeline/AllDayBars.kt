package dev.exedrak.cadence.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.format.dateRangeText
import java.time.LocalDate

/**
 * A project's bar over the visible days: from column [first] to [last] inclusive. [startsHere] and [endsHere] say
 * whether the project begins and ends inside the view, so a bar cut by the edge of the view has square ends.
 */
@Immutable
internal data class AllDaySpan(
    val project: Project,
    val first: Int,
    val last: Int,
    val startsHere: Boolean,
    val endsHere: Boolean,
)

/** One span per project whose dates overlap [dates], in the given order. [dates] are consecutive days. */
internal fun allDaySpans(
    projects: List<Project>,
    dates: List<LocalDate>,
): List<AllDaySpan> {
    if (dates.isEmpty()) return emptyList()
    val firstDate = dates.first()
    val lastDate = dates.last()
    return projects
        .filter { !it.endDate.isBefore(firstDate) && !it.startDate.isAfter(lastDate) }
        .map { project ->
            AllDaySpan(
                project = project,
                first = dates.indexOf(maxOf(project.startDate, firstDate)),
                last = dates.indexOf(minOf(project.endDate, lastDate)),
                startsHere = !project.startDate.isBefore(firstDate),
                endsHere = !project.endDate.isAfter(lastDate),
            )
        }
}

/**
 * Projects as all-day bars above the hours, one row each, lined up with [columnCount] day columns that start after
 * [gutter]. Shows at most [MAX_BAR_ROWS] rows and counts the rest.
 */
@Composable
internal fun AllDayBars(
    spans: List<AllDaySpan>,
    columnCount: Int,
    gutter: Dp,
    endPadding: Dp,
    onOpenProject: (Project) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = if (spans.size > MAX_BAR_ROWS) spans.take(MAX_BAR_ROWS - 1) else spans
    BoxWithConstraints(modifier.fillMaxWidth().padding(start = gutter, end = endPadding, bottom = 4.dp)) {
        val dayWidth = maxWidth / columnCount
        Column(verticalArrangement = Arrangement.spacedBy(BAR_GAP)) {
            shown.forEach { span ->
                ProjectBar(
                    span = span,
                    onOpen = { onOpenProject(span.project) },
                    modifier =
                        Modifier
                            .padding(start = dayWidth * span.first)
                            .width(dayWidth * (span.last - span.first + 1)),
                )
            }
            val hidden = spans.size - shown.size
            if (hidden > 0) {
                Text(
                    pluralStringResource(R.plurals.month_more, hidden, hidden),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProjectBar(
    span: AllDaySpan,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = span.project.color.blockColors()
    val description =
        stringResource(
            R.string.a11y_project_bar,
            span.project.name,
            dateRangeText(span.project.startDate, span.project.endDate),
        )
    val openLabel = stringResource(R.string.a11y_open_project)
    val shape =
        RoundedCornerShape(
            topStart = if (span.startsHere) BAR_RADIUS else 0.dp,
            bottomStart = if (span.startsHere) BAR_RADIUS else 0.dp,
            topEnd = if (span.endsHere) BAR_RADIUS else 0.dp,
            bottomEnd = if (span.endsHere) BAR_RADIUS else 0.dp,
        )
    Text(
        text = span.project.name,
        style = MaterialTheme.typography.labelMedium,
        color = colors.content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .padding(end = 2.dp)
                .height(BAR_HEIGHT)
                .clip(shape)
                .background(colors.container)
                .clickable(onClick = onOpen)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick(label = openLabel) {
                        onOpen()
                        true
                    }
                }.wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = 6.dp),
    )
}

private const val MAX_BAR_ROWS = 3
private val BAR_HEIGHT = 22.dp
private val BAR_GAP = 2.dp
private val BAR_RADIUS = 6.dp
