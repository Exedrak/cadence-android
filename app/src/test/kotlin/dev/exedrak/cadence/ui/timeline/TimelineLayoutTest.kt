package dev.exedrak.cadence.ui.timeline

import com.google.common.truth.Truth.assertThat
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
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class TimelineLayoutTest {
    private val day = LocalDate.of(2026, 12, 9)
    private val zone = ZoneId.of("America/Bogota")

    @Test
    fun `separate blocks each take the full width`() {
        val slots = layoutDay(listOf(entry(1, "09:00", 60), entry(2, "11:00", 30)), day)

        assertThat(slots.map { Triple(it.startMinute, it.endMinute, it.columnCount) })
            .containsExactly(Triple(540, 600, 1), Triple(660, 690, 1))
            .inOrder()
    }

    @Test
    fun `back to back blocks do not share the width`() {
        val slots = layoutDay(listOf(entry(1, "09:00", 60), entry(2, "10:00", 60)), day)

        assertThat(slots.map { it.columnCount }).containsExactly(1, 1)
    }

    @Test
    fun `overlapping blocks sit side by side and the whole group shares one column count`() {
        // A long block with two short ones inside it that don't overlap each other: two columns, not three.
        val slots =
            layoutDay(listOf(entry(1, "09:00", 120), entry(2, "09:30", 30), entry(3, "10:15", 30)), day)
                .associateBy { it.entry.activity.id.value }

        assertThat(slots.getValue(1).column).isEqualTo(0)
        assertThat(slots.getValue(2).column).isEqualTo(1)
        assertThat(slots.getValue(3).column).isEqualTo(1)
        assertThat(slots.values.map { it.columnCount }.toSet()).containsExactly(2)
    }

    @Test
    fun `a chain of overlaps reuses freed columns`() {
        val slots =
            layoutDay(listOf(entry(1, "09:00", 60), entry(2, "09:30", 60), entry(3, "10:00", 60)), day)
                .associateBy { it.entry.activity.id.value }

        assertThat(slots.mapValues { it.value.column }).containsExactly(1L, 0, 2L, 1, 3L, 0)
        assertThat(slots.values.map { it.columnCount }.toSet()).containsExactly(2)
    }

    @Test
    fun `a very short block keeps room for its title`() {
        // 10:30 to 10:35 is drawn as tall as 15 minutes, so the 10:40 block must sit beside it.
        val slots =
            layoutDay(listOf(entry(1, "10:30", 5), entry(2, "10:40", 30)), day)
                .associateBy { it.entry.activity.id.value }

        assertThat(slots.getValue(1).endMinute).isEqualTo(635)
        assertThat(slots.mapValues { it.value.column }).containsExactly(1L, 0, 2L, 1)
    }

    @Test
    fun `a block that crosses midnight is clipped to each day`() {
        val lateNight = entry(1, "23:00", 120)

        assertThat(layoutDay(listOf(lateNight), day).single().let { it.startMinute to it.endMinute })
            .isEqualTo(1380 to MINUTES_PER_DAY)
        assertThat(layoutDay(listOf(lateNight), day.plusDays(1)).single().let { it.startMinute to it.endMinute })
            .isEqualTo(0 to 60)
    }

    @Test
    fun `a block ending exactly at midnight is not shown on the next day`() {
        val untilMidnight = entry(1, "23:00", 60)

        assertThat(layoutDay(listOf(untilMidnight), day).single().endMinute).isEqualTo(MINUTES_PER_DAY)
        assertThat(layoutDay(listOf(untilMidnight), day.plusDays(1))).isEmpty()
    }

    private fun entry(
        id: Long,
        start: String,
        minutes: Long,
    ): AgendaEntry {
        val activity =
            Activity(
                ActivityId(id),
                "Activity $id",
                Schedule(RecurrenceRule.Daily, day),
                TimeBox(LocalTime.parse(start), Duration.ofMinutes(minutes)),
            )
        val begin = LocalDateTime.of(day, LocalTime.parse(start)).atZone(zone)
        return AgendaEntry(
            activity = activity,
            occurrence = Occurrence(activity.id, day, TimeInterval(begin, begin.plusMinutes(minutes))),
            status = OccurrenceStatus.PENDING,
            hasConflict = false,
        )
    }
}
