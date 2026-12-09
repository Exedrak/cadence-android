package dev.exedrak.cadence.feature.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.stats.ActivityStats
import dev.exedrak.cadence.core.domain.stats.Completion
import dev.exedrak.cadence.core.domain.stats.StatsOverview
import dev.exedrak.cadence.core.domain.stats.StatsWindow
import dev.exedrak.cadence.core.domain.stats.WeekCompletion
import dev.exedrak.cadence.ui.color.blockColors
import dev.exedrak.cadence.ui.component.CenteredMessage
import dev.exedrak.cadence.ui.format.rememberSkeletonFormatter
import kotlin.math.roundToInt

@Composable
fun StatsRoute(
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(state, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    state: StatsUiState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.nav_stats)) }) },
    ) { padding ->
        when (state) {
            StatsUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            StatsUiState.LoadFailed -> {
                CenteredMessage(stringResource(R.string.stats_load_failed), Modifier.padding(padding))
            }

            is StatsUiState.Loaded -> {
                if (state.overview.activities.isEmpty()) {
                    CenteredMessage(
                        title = stringResource(R.string.stats_empty_title),
                        body = stringResource(R.string.stats_empty_body),
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    StatsContent(state.overview, padding)
                }
            }
        }
    }
}

@Composable
private fun StatsContent(
    overview: StatsOverview,
    padding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
    ) {
        item(key = "summary") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RecentCard(overview.recent)
                WeeklyCard(overview.weeks)
            }
        }
        item(key = "streaks") {
            SectionTitle(
                stringResource(R.string.stats_streaks),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
            )
        }
        items(overview.activities, key = { it.activity.id.value }) { stats ->
            ActivityStatsRow(stats)
            HorizontalDivider()
        }
    }
}

@Composable
private fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() },
    )
}

/** The headline: share of the last 30 days' occurrences that got done. */
@Composable
private fun RecentCard(recent: Completion) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                pluralStringResource(
                    R.plurals.stats_recent_title,
                    StatsWindow.RECENT_DAYS.toInt(),
                    StatsWindow.RECENT_DAYS,
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = recent.rate?.let { percentText(it) } ?: "–",
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                text =
                    if (recent.due == 0) {
                        stringResource(R.string.stats_nothing_due)
                    } else {
                        pluralStringResource(R.plurals.stats_done_of_due, recent.due, recent.done, recent.due)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Completion per week as one series of thin bars, oldest on the left. Only the current week carries a value label;
 * screen readers get every week as text.
 */
@Composable
private fun WeeklyCard(weeks: List<WeekCompletion>) {
    val formatter = rememberSkeletonFormatter("MMMd")
    val resources = LocalResources.current
    val title = stringResource(R.string.stats_weekly_title)
    val description =
        "$title: " +
            weeks.joinToString("; ") { week ->
                val value =
                    week.completion.rate?.let { resources.getString(R.string.stats_percent, it.toPercent()) }
                        ?: resources.getString(R.string.stats_no_data)
                resources.getString(R.string.stats_week_value, formatter.format(week.start), value)
            }
    val barColor = MaterialTheme.colorScheme.primary
    val baseline = MaterialTheme.colorScheme.outlineVariant
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp).clearAndSetSemantics { contentDescription = description },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.stats_weekly_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // The current week's value, labelled directly above the chart's last bar.
            Row(Modifier.fillMaxWidth()) {
                weeks.forEachIndexed { index, week ->
                    Text(
                        text =
                            if (index ==
                                weeks.lastIndex
                            ) {
                                week.completion.rate?.let { percentText(it) } ?: ""
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Canvas(Modifier.fillMaxWidth().height(CHART_HEIGHT)) {
                drawWeeklyBars(weeks, barColor, empty, baseline)
            }
            Row(Modifier.fillMaxWidth()) {
                weeks.forEach { week ->
                    Text(
                        text = formatter.format(week.start),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawWeeklyBars(
    weeks: List<WeekCompletion>,
    barColor: Color,
    emptyColor: Color,
    baselineColor: Color,
) {
    val slot = size.width / weeks.size
    val barWidth = minOf(slot * BAR_WIDTH_SHARE, MAX_BAR_WIDTH.toPx())
    val radius = BAR_RADIUS.toPx()
    weeks.forEachIndexed { index, week ->
        val left = slot * index + (slot - barWidth) / 2
        val rate = week.completion.rate
        if (rate == null) {
            // A week with nothing due shows a short neutral stub, so it reads as "no data" rather than "0 %".
            drawRoundRect(
                emptyColor,
                Offset(left, size.height - radius * 2),
                Size(barWidth, radius * 2),
                CornerRadius(radius),
            )
        } else if (rate > 0f) {
            val height = maxOf(size.height * rate, radius * 2)
            drawPath(topRoundedBar(left, size.height - height, barWidth, height, radius), barColor)
        }
    }
    drawLine(baselineColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
}

/** A bar whose top corners are rounded and whose bottom sits square on the baseline. */
private fun topRoundedBar(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    radius: Float,
): Path =
    Path().apply {
        addRoundRect(
            RoundRect(
                left = left,
                top = top,
                right = left + width,
                bottom = top + height,
                topLeftCornerRadius = CornerRadius(radius),
                topRightCornerRadius = CornerRadius(radius),
            ),
        )
    }

@Composable
private fun ActivityStatsRow(stats: ActivityStats) {
    val accent =
        stats.activity.color
            .blockColors()
            .accent
    ListItem(
        leadingContent = { Box(Modifier.size(12.dp).background(accent, CircleShape)) },
        headlineContent = { Text(stats.activity.title) },
        supportingContent = {
            Text(
                stringResource(
                    R.string.stats_streak_line,
                    pluralStringResource(R.plurals.stats_streak, stats.streaks.current, stats.streaks.current),
                    stats.streaks.best,
                ),
            )
        },
        trailingContent = {
            Text(
                text = stats.recent.rate?.let { percentText(it) } ?: "–",
                style = MaterialTheme.typography.titleMedium,
            )
        },
        modifier = Modifier.semantics(mergeDescendants = true) {},
    )
}

@Composable
private fun percentText(rate: Float): String = stringResource(R.string.stats_percent, rate.toPercent())

private fun Float.toPercent(): Int = (this * PERCENT).roundToInt()

private const val PERCENT = 100
private const val BAR_WIDTH_SHARE = 0.5f
private val MAX_BAR_WIDTH = 24.dp
private val BAR_RADIUS = 4.dp
private val CHART_HEIGHT = 120.dp
