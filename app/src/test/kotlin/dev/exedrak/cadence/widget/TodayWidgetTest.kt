package dev.exedrak.cadence.widget

import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.Occurrence
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.model.TimeInterval
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class TodayWidgetTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val zone = ZoneId.of("America/Bogota")

    private fun block(title: String): WidgetBlock {
        val activity =
            Activity(
                ActivityId(1),
                title,
                Schedule(RecurrenceRule.Daily, today),
                TimeBox(LocalTime.of(18, 0), Duration.ofMinutes(30)),
            )
        val start = today.atTime(18, 0).atZone(zone)
        val entry =
            AgendaEntry(
                activity,
                Occurrence(activity.id, today, TimeInterval(start, start.plusMinutes(30))),
                OccurrenceStatus.PENDING,
                hasConflict = false,
            )
        return WidgetBlock(title, "18:00 – 18:30", entry)
    }

    @Test
    fun `lists the next blocks with their times`() =
        runGlanceAppWidgetUnitTest(timeout = 30.seconds) {
            setContext(ApplicationProvider.getApplicationContext())
            provideComposable { TodayWidgetContent(listOf(block("Reading"))) }

            onNode(hasText("Up next today")).assertExists()
            onNode(hasText("Reading")).assertExists()
            onNode(hasText("18:00 – 18:30")).assertExists()
        }

    @Test
    fun `says when nothing else is planned`() =
        runGlanceAppWidgetUnitTest(timeout = 30.seconds) {
            setContext(ApplicationProvider.getApplicationContext())
            provideComposable { TodayWidgetContent(emptyList()) }

            onNode(hasText("Nothing else planned today")).assertExists()
        }
}
