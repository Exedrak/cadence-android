package dev.exedrak.cadence.feature.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.ui.color.BlockColors
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.format.currentLocale
import dev.exedrak.cadence.ui.format.rememberSkeletonFormatter
import dev.exedrak.cadence.ui.format.shortName
import java.time.LocalDate
import java.time.YearMonth

/**
 * A month as rows of full weeks. Each day lists its blocks as small colored labels, as many as fit, then "+N".
 * Days of the neighbouring months are shown faded. Tapping a day opens it in the day view.
 */
@Composable
internal fun MonthGrid(
    month: YearMonth,
    days: List<AgendaDay>,
    today: LocalDate,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    projects: List<Project> = emptyList(),
    contentPadding: PaddingValues = PaddingValues(),
) {
    val locale = currentLocale()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxSize().padding(contentPadding)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            days.take(DAYS_IN_WEEK).forEach { day ->
                Text(
                    day.date.dayOfWeek.shortName(locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    // Each cell already names its full date for screen readers.
                    modifier = Modifier.weight(1f).clearAndSetSemantics {},
                )
            }
        }
        days.chunked(DAYS_IN_WEEK).forEach { week ->
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .drawBehind { drawLine(gridColor, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) },
            ) {
                week.forEachIndexed { index, day ->
                    MonthCell(
                        day = day,
                        // The same order every day, so a project's bar stays on one line across the week.
                        projects = projects.filter { it.isActiveOn(day.date) },
                        firstInRow = index == 0,
                        inMonth = YearMonth.from(day.date) == month,
                        isToday = day.date == today,
                        onOpen = { onOpenDay(day.date) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthCell(
    day: AgendaDay,
    projects: List<Project>,
    firstInRow: Boolean,
    inMonth: Boolean,
    isToday: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fullDate = rememberSkeletonFormatter("EEEEMMMMd").format(day.date)
    val titles = projects.map { it.name } + day.entries.map { it.activity.title }
    val description = if (titles.isEmpty()) fullDate else "$fullDate: " + titles.joinToString(", ")
    val openLabel = stringResource(R.string.a11y_open_day)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CHIP_GAP),
        modifier =
            modifier
                .clickable(onClick = onOpen)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick(label = openLabel) {
                        onOpen()
                        true
                    }
                }.padding(horizontal = 1.dp, vertical = 2.dp)
                // The neighbouring months are context, not the subject.
                .alpha(if (inMonth) 1f else OUTSIDE_MONTH_ALPHA),
    ) {
        DayNumber(day.date.dayOfMonth, isToday)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val chipHeight =
                with(LocalDensity.current) {
                    MaterialTheme.typography.labelSmall.lineHeight
                        .toDp()
                }
            val fits = ((maxHeight + CHIP_GAP) / (chipHeight + CHIP_GAP)).toInt().coerceAtLeast(0)
            // Project bars come first, then blocks. When some don't fit, the last row says how many more there are.
            val total = projects.size + day.entries.size
            val shown = if (total > fits) (fits - 1).coerceAtLeast(0) else total
            Column(verticalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
                projects.take(shown).forEach { project ->
                    MonthProjectBar(
                        project = project,
                        date = day.date,
                        showName = firstInRow || day.date == project.startDate,
                        modifier = Modifier.height(chipHeight),
                    )
                }
                day.entries.take((shown - projects.size).coerceAtLeast(0)).forEach {
                    MonthChip(it, Modifier.height(chipHeight))
                }
                val hidden = total - shown
                if (hidden > 0 && fits > 0) {
                    Text(
                        pluralStringResource(R.plurals.month_more, hidden, hidden),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 3.dp),
                    )
                }
            }
        }
    }
}

/** One day's piece of a project's bar: rounded where the project starts or ends, named at the start of a row. */
@Composable
private fun MonthProjectBar(
    project: Project,
    date: LocalDate,
    showName: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = project.color.blockColors()
    val starts = date == project.startDate
    val ends = date == project.endDate
    val shape =
        RoundedCornerShape(
            topStart = if (starts) CHIP_RADIUS else 0.dp,
            bottomStart = if (starts) CHIP_RADIUS else 0.dp,
            topEnd = if (ends) CHIP_RADIUS else 0.dp,
            bottomEnd = if (ends) CHIP_RADIUS else 0.dp,
        )
    Text(
        text = if (showName) project.name else "",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = colors.content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.container)
                .padding(horizontal = 3.dp),
    )
}

@Composable
private fun DayNumber(
    dayOfMonth: Int,
    isToday: Boolean,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(DAY_NUMBER_SIZE)
                .then(if (isToday) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
    ) {
        Text(
            "$dayOfMonth",
            style = MaterialTheme.typography.labelMedium,
            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MonthChip(
    entry: AgendaEntry,
    modifier: Modifier = Modifier,
) {
    val skipped = entry.status == OccurrenceStatus.SKIPPED
    val colors =
        if (skipped) {
            BlockColors(
                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                content = MaterialTheme.colorScheme.onSurfaceVariant,
                accent = MaterialTheme.colorScheme.outline,
            )
        } else {
            entry.activity.color.blockColors()
        }
    Text(
        text = entry.activity.title,
        style = MaterialTheme.typography.labelSmall,
        color = colors.content,
        textDecoration = if (entry.status == OccurrenceStatus.PENDING) null else TextDecoration.LineThrough,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.container, RoundedCornerShape(CHIP_RADIUS))
                .padding(horizontal = 3.dp),
    )
}

private const val DAYS_IN_WEEK = 7
private const val OUTSIDE_MONTH_ALPHA = 0.45f
private val CHIP_GAP = 2.dp
private val DAY_NUMBER_SIZE = 22.dp

private val CHIP_RADIUS = 3.dp
