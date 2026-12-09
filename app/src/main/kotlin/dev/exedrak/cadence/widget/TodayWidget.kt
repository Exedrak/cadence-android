package dev.exedrak.cadence.widget

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.exedrak.cadence.MainActivity
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.agenda.ObserveAgenda
import dev.exedrak.cadence.core.domain.agenda.upNext
import dev.exedrak.cadence.ui.color.blockColors
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What the widget needs from the app's dependency graph. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TodayWidgetEntryPoint {
    fun observeAgenda(): ObserveAgenda

    fun clock(): Clock
}

/** One row of the widget: an activity's block, ready to draw. */
data class WidgetBlock(
    val title: String,
    val time: String,
    val entry: AgendaEntry,
)

/**
 * Home-screen widget with today's next blocks. It is redrawn when an activity or a status changes (see
 * [TodayWidgetSync]) and every half hour, which drops the blocks that have ended.
 */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val graph = EntryPointAccessors.fromApplication(context, TodayWidgetEntryPoint::class.java)
        val clock = graph.clock()
        val today = LocalDate.now(clock)
        val agenda = graph.observeAgenda()(today, today, clock.zone).first()
        val blocks = upNext(agenda.entries, clock.instant(), MAX_BLOCKS).map { it.toWidgetBlock(context) }
        provideContent {
            GlanceTheme { TodayWidgetContent(blocks) }
        }
    }

    private companion object {
        const val MAX_BLOCKS = 6
    }
}

private fun AgendaEntry.toWidgetBlock(context: Context): WidgetBlock {
    val locale = context.resources.configuration.locales[0]
    val formatter = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", locale)
    val interval = occurrence.interval
    return WidgetBlock(
        title = activity.title,
        time =
            context.getString(
                R.string.widget_time_range,
                formatter.format(interval.start),
                formatter.format(interval.end),
            ),
        entry = this,
    )
}

@Composable
internal fun TodayWidgetContent(blocks: List<WidgetBlock>) {
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(16.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
    ) {
        Text(
            text = glanceString(R.string.widget_title),
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(GlanceModifier.height(8.dp))
        if (blocks.isEmpty()) {
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = glanceString(R.string.widget_empty),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp),
                )
            }
        } else {
            LazyColumn {
                items(blocks, itemId = {
                    it.entry.key
                        .hashCode()
                        .toLong()
                }) { block ->
                    WidgetBlockRow(block)
                }
            }
        }
    }
}

@Composable
private fun WidgetBlockRow(block: WidgetBlock) {
    val color = block.entry.activity.color
    val light = color.blockColors(dark = false)
    val dark = color.blockColors(dark = true)
    Column(GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            modifier =
                GlanceModifier
                    .fillMaxWidth()
                    .background(ColorProvider(day = light.container, night = dark.container))
                    .cornerRadius(8.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                GlanceModifier
                    .width(4.dp)
                    .height(32.dp)
                    .background(ColorProvider(day = light.accent, night = dark.accent))
                    .cornerRadius(2.dp),
            ) {}
            Spacer(GlanceModifier.width(8.dp))
            Column(GlanceModifier.fillMaxHeight()) {
                val content = ColorProvider(day = light.content, night = dark.content)
                Text(
                    text = block.title,
                    maxLines = 1,
                    style = TextStyle(color = content, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
                Text(text = block.time, maxLines = 1, style = TextStyle(color = content, fontSize = 12.sp))
            }
        }
    }
}

@Composable
private fun glanceString(resId: Int): String = LocalContext.current.getString(resId)

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
