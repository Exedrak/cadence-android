package dev.exedrak.cadence.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.ui.color.BlockColors
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.format.currentLocale
import dev.exedrak.cadence.ui.format.rememberSkeletonFormatter
import dev.exedrak.cadence.ui.format.rememberTimeFormatter
import dev.exedrak.cadence.ui.format.shortName
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** One day shown on a [Timeline], with the entries that touch it. */
@Immutable
internal data class TimelineColumn(
    val date: LocalDate,
    val entries: List<AgendaEntry>,
)

/**
 * Days as a 24-hour timeline, like a paper planner: hour lines, each block at its time and as tall as it lasts,
 * overlapping blocks side by side, and a line at [now] in today's column.
 *
 * One column is the day view; seven are the week view, which adds a header per day that [onOpenDay] makes
 * tappable. Opens scrolled to the current time, or to the earliest block, so the useful part of the day is on
 * screen.
 */
@Composable
internal fun Timeline(
    columns: List<TimelineColumn>,
    today: LocalDate,
    now: LocalTime?,
    onOpen: (AgendaEntry) -> Unit,
    onStatusChange: (AgendaEntry, OccurrenceStatus) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDay: ((LocalDate) -> Unit)? = null,
    projects: List<Project> = emptyList(),
    onOpenProject: (Project) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
) {
    val slotsByColumn = remember(columns) { columns.map { layoutDay(it.entries, it.date) } }
    val dense = columns.size > 1
    val todayIndex = columns.indexOfFirst { it.date == today }
    val hourFormatter = rememberSkeletonFormatter("j")
    val gutter = rememberHourGutterWidth(hourFormatter)
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    // Larger text needs taller hours, or short blocks could not show their titles.
    val hourHeight = HOUR_HEIGHT * density.fontScale.coerceAtLeast(1f)

    fun minutesToDp(minutes: Int): Dp = hourHeight * (minutes / MINUTES_PER_HOUR.toFloat())

    LaunchedEffect(columns.firstOrNull()?.date, columns.size) {
        val focus =
            now?.takeIf { todayIndex >= 0 }?.toMinuteOfDay()
                ?: slotsByColumn.flatten().minOfOrNull { it.startMinute }
                ?: DEFAULT_FOCUS_MINUTE
        val top = (focus - SCROLL_LEAD_MINUTES).coerceAtLeast(0)
        scrollState.scrollTo(with(density) { minutesToDp(top).roundToPx() })
    }

    Column(modifier) {
        if (dense) DayHeaders(columns.map { it.date }, today, gutter, onOpenDay)
        val spans = remember(projects, columns) { allDaySpans(projects, columns.map { it.date }) }
        if (spans.isNotEmpty()) AllDayBars(spans, columns.size, gutter, TRACK_END_PADDING, onOpenProject)
        Box(Modifier.verticalScroll(scrollState).padding(contentPadding)) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(hourHeight * HOURS_PER_DAY)
                    .drawBehind {
                        val left = gutter.toPx()
                        val stroke = 1.dp.toPx()
                        for (hour in 1 until HOURS_PER_DAY) {
                            val y = (hourHeight * hour).toPx()
                            drawLine(gridColor, Offset(left, y), Offset(size.width, y), strokeWidth = stroke)
                        }
                        if (dense) {
                            val dayWidth = (size.width - left - TRACK_END_PADDING.toPx()) / columns.size
                            for (day in 0..columns.size) {
                                val x = left + dayWidth * day
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                            }
                        }
                    },
            ) {
                // Midnight at the very top needs no label.
                for (hour in 1 until HOURS_PER_DAY) {
                    Text(
                        text = hourFormatter.format(LocalTime.of(hour, 0)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier =
                            Modifier
                                .offset(y = hourHeight * hour - LABEL_RAISE)
                                .width(gutter - GUTTER_GAP)
                                // The blocks already say their times; hour labels would only add noise.
                                .clearAndSetSemantics {},
                    )
                }

                val dayWidth = (maxWidth - gutter - TRACK_END_PADDING) / columns.size
                slotsByColumn.forEachIndexed { day, slots ->
                    // Later columns are drawn last, so in the week a cascaded block sits on top of the one it overlaps.
                    slots.sortedBy { it.column }.forEach { slot ->
                        // A day splits overlapping blocks side by side. A week column is too narrow for that, so
                        // each overlapping block is indented instead and keeps most of the width for its title.
                        val indent =
                            if (dense) dayWidth * CASCADE_STEP * minOf(slot.column, MAX_CASCADE) else 0.dp
                        val slotWidth = if (dense) dayWidth - indent else dayWidth / slot.columnCount
                        val slotStart = if (dense) indent else slotWidth * slot.column
                        TimelineBlock(
                            entry = slot.entry,
                            height = minutesToDp(maxOf(slot.endMinute - slot.startMinute, MIN_VISIBLE_MINUTES)),
                            dense = dense,
                            outlined = dense && slot.column > 0,
                            onOpen = { onOpen(slot.entry) },
                            onStatusChange = { onStatusChange(slot.entry, it) },
                            modifier =
                                Modifier
                                    .offset(
                                        x = gutter + dayWidth * day + slotStart,
                                        y = minutesToDp(slot.startMinute),
                                    ).width(slotWidth)
                                    .padding(end = BLOCK_GAP, bottom = BLOCK_GAP),
                        )
                    }
                }

                if (now != null && todayIndex >= 0) {
                    NowLine(
                        y = minutesToDp(now.toMinuteOfDay()),
                        start = gutter + dayWidth * todayIndex,
                        // In the week the line stays in today's column; in the day view it crosses the whole width.
                        width = if (dense) dayWidth else maxWidth - gutter,
                    )
                }
            }
        }
    }
}

/** Weekday and day number above each column; today's number is circled. */
@Composable
private fun DayHeaders(
    dates: List<LocalDate>,
    today: LocalDate,
    gutter: Dp,
    onOpenDay: ((LocalDate) -> Unit)?,
) {
    val locale = currentLocale()
    val fullDate = rememberSkeletonFormatter("EEEEMMMMd")
    val openLabel = stringResource(R.string.a11y_open_day)
    Row(Modifier.fillMaxWidth().padding(start = gutter, end = TRACK_END_PADDING, bottom = 4.dp)) {
        dates.forEach { date ->
            val isToday = date == today
            val description = fullDate.format(date)
            val colors = MaterialTheme.colorScheme
            val weekdayColor = if (isToday) colors.primary else colors.onSurfaceVariant
            val numberColor = if (isToday) colors.onPrimary else colors.onSurface
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(if (onOpenDay != null) Modifier.clickable { onOpenDay(date) } else Modifier)
                        .padding(vertical = 4.dp)
                        .clearAndSetSemantics {
                            contentDescription = description
                            heading()
                            if (onOpenDay != null) {
                                onClick(label = openLabel) {
                                    onOpenDay(date)
                                    true
                                }
                            }
                        },
            ) {
                Text(
                    date.dayOfWeek.shortName(locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = weekdayColor,
                    maxLines = 1,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .padding(top = 2.dp)
                            .size(DAY_NUMBER_SIZE)
                            .then(
                                if (isToday) {
                                    Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    Text(
                        "${date.dayOfMonth}",
                        style = MaterialTheme.typography.titleSmall,
                        color = numberColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineBlock(
    entry: AgendaEntry,
    height: Dp,
    dense: Boolean,
    outlined: Boolean,
    onOpen: () -> Unit,
    onStatusChange: (OccurrenceStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeFormatter = rememberTimeFormatter()
    val interval = entry.occurrence.interval
    val start = timeFormatter.format(interval.start)
    val end = timeFormatter.format(interval.end)
    val isDone = entry.status == OccurrenceStatus.DONE
    val isSkipped = entry.status == OccurrenceStatus.SKIPPED
    val colors =
        if (isSkipped) {
            // A skipped block keeps its place but steps back: neutral colors, so free time reads as free.
            BlockColors(
                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                content = MaterialTheme.colorScheme.onSurfaceVariant,
                accent = MaterialTheme.colorScheme.outline,
            )
        } else {
            entry.activity.color.blockColors()
        }

    val description =
        listOfNotNull(
            entry.activity.title,
            stringResource(R.string.a11y_time_range, start, end),
            stringResource(R.string.status_done).takeIf { isDone },
            stringResource(R.string.status_skipped).takeIf { isSkipped },
            stringResource(R.string.agenda_conflict).takeIf { entry.hasConflict && !isSkipped },
        ).joinToString(", ")
    val openLabel = stringResource(R.string.a11y_show_options)
    val toggleLabel = stringResource(if (isDone) R.string.action_mark_pending else R.string.action_mark_done)
    val compact = height < COMPACT_BLOCK_HEIGHT
    val tiny = height < TINY_BLOCK_HEIGHT
    val accentWidth = if (dense) DENSE_ACCENT_WIDTH else ACCENT_WIDTH

    Box(
        modifier
            .height(height)
            .clip(BlockShape)
            .background(colors.container)
            .drawBehind { drawRect(colors.accent, size = size.copy(width = accentWidth.toPx())) }
            .then(
                // A thin ring in the page color separates a cascaded block from the one beneath it.
                if (outlined) Modifier.border(1.dp, MaterialTheme.colorScheme.surface, BlockShape) else Modifier,
            ).clickable(onClick = onOpen)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = openLabel) {
                    onOpen()
                    true
                }
                customActions =
                    listOf(
                        CustomAccessibilityAction(toggleLabel) {
                            onStatusChange(if (isDone) OccurrenceStatus.PENDING else OccurrenceStatus.DONE)
                            true
                        },
                    )
            }.then(
                if (dense) {
                    Modifier.padding(start = accentWidth + 3.dp, end = 2.dp, top = 2.dp)
                } else {
                    Modifier.padding(start = accentWidth + 6.dp, end = 6.dp, top = if (compact) 0.dp else 4.dp)
                },
            ),
    ) {
        if (dense) {
            DenseBlockTitle(entry.activity.title, height, colors, crossedOut = isDone || isSkipped)
            return@Box
        }
        Column(
            verticalArrangement = if (compact) Arrangement.Center else Arrangement.Top,
            modifier = Modifier.fillMaxHeight(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isDone) {
                    Icon(
                        painterResource(CadenceIcons.Check),
                        contentDescription = null,
                        tint = colors.content,
                        modifier = Modifier.padding(end = 4.dp).size(14.dp),
                    )
                }
                Text(
                    text = if (compact) "${entry.activity.title}, $start" else entry.activity.title,
                    style = if (tiny) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                    color = colors.content,
                    textDecoration = if (isDone || isSkipped) TextDecoration.LineThrough else null,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!compact) {
                Text(
                    text = "$start – $end",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** In a narrow week column there is room for the title only: as many lines as the block's height fits. */
@Composable
private fun DenseBlockTitle(
    title: String,
    height: Dp,
    colors: BlockColors,
    crossedOut: Boolean,
) {
    val style = MaterialTheme.typography.labelSmall
    val lineHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
    Text(
        text = title,
        style = style,
        color = colors.content,
        textDecoration = if (crossedOut) TextDecoration.LineThrough else null,
        maxLines = ((height - 4.dp) / lineHeight).toInt().coerceAtLeast(1),
        overflow = TextOverflow.Ellipsis,
    )
}

/** A dot at [start] and a line [width] long at the current minute, [y] from the top. */
@Composable
private fun NowLine(
    y: Dp,
    start: Dp,
    width: Dp,
) {
    val color = MaterialTheme.colorScheme.error
    Box(
        Modifier
            .offset(x = start - NOW_DOT_SIZE / 2, y = y - NOW_DOT_SIZE / 2)
            .width(width + NOW_DOT_SIZE / 2)
            .height(NOW_DOT_SIZE)
            .drawBehind {
                val radius = NOW_DOT_SIZE.toPx() / 2
                drawCircle(color, radius, Offset(radius, radius))
                drawLine(color, Offset(radius, radius), Offset(size.width, radius), NOW_LINE_WIDTH.toPx())
            },
    )
}

/** Wide enough for the longest hour label in this locale and font size, plus a gap before the grid. */
@Composable
private fun rememberHourGutterWidth(formatter: DateTimeFormatter): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    return remember(formatter, style, density) {
        val widest =
            (1 until HOURS_PER_DAY).maxOf { hour ->
                measurer.measure(formatter.format(LocalTime.of(hour, 0)), style).size.width
            }
        with(density) { widest.toDp() } + GUTTER_GAP * 2
    }
}

private fun LocalTime.toMinuteOfDay(): Int = hour * MINUTES_PER_HOUR + minute

private const val HOURS_PER_DAY = 24
private const val MINUTES_PER_HOUR = 60
private const val DEFAULT_FOCUS_MINUTE = 8 * MINUTES_PER_HOUR
private const val SCROLL_LEAD_MINUTES = MINUTES_PER_HOUR

private val HOUR_HEIGHT = 64.dp
private val TINY_BLOCK_HEIGHT = 28.dp
private val COMPACT_BLOCK_HEIGHT = 44.dp
private val LABEL_RAISE = 8.dp
private val GUTTER_GAP = 8.dp
private val TRACK_END_PADDING = 8.dp
private val BLOCK_GAP = 2.dp
private const val CASCADE_STEP = 0.3f
private const val MAX_CASCADE = 2
private val ACCENT_WIDTH = 4.dp
private val DENSE_ACCENT_WIDTH = 3.dp
private val DAY_NUMBER_SIZE = 28.dp
private val NOW_DOT_SIZE = 10.dp
private val NOW_LINE_WIDTH = 2.dp
private val BlockShape = RoundedCornerShape(6.dp)
