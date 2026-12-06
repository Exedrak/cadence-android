package dev.exedrak.cadence.core.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class TimeBoxTest {
    private val bogota = ZoneId.of("America/Bogota")
    private val madrid = ZoneId.of("Europe/Madrid")

    @Test
    fun `resolves start and end on a regular day`() {
        val timeBox = TimeBox(start = LocalTime.of(7, 0), duration = Duration.ofMinutes(45))

        val interval = timeBox.on(LocalDate.of(2026, 12, 7), bogota)

        assertThat(interval.start).isEqualTo(zoned("2026-12-07T07:00-05:00[America/Bogota]"))
        assertThat(interval.end).isEqualTo(zoned("2026-12-07T07:45-05:00[America/Bogota]"))
    }

    @Test
    fun `a time box can run past midnight`() {
        val timeBox = TimeBox(start = LocalTime.of(23, 0), duration = Duration.ofHours(2))

        val interval = timeBox.on(LocalDate.of(2026, 12, 31), bogota)

        assertThat(interval.end).isEqualTo(zoned("2027-01-01T01:00-05:00[America/Bogota]"))
    }

    @Test
    fun `start inside a spring-forward gap is moved forward by the gap length`() {
        // 2026-03-29: clocks in Madrid jump from 02:00 to 03:00.
        val timeBox = TimeBox(start = LocalTime.of(2, 30), duration = Duration.ofMinutes(30))

        val interval = timeBox.on(LocalDate.of(2026, 3, 29), madrid)

        assertThat(interval.start).isEqualTo(zoned("2026-03-29T03:30+02:00[Europe/Madrid]"))
    }

    @Test
    fun `start inside a fall-back overlap uses the earlier offset`() {
        // 2026-10-25: clocks in Madrid go back from 03:00 to 02:00, so 02:30 happens twice.
        val timeBox = TimeBox(start = LocalTime.of(2, 30), duration = Duration.ofMinutes(30))

        val interval = timeBox.on(LocalDate.of(2026, 10, 25), madrid)

        assertThat(interval.start.offset.totalSeconds).isEqualTo(Duration.ofHours(2).seconds.toInt())
    }

    @Test
    fun `duration is elapsed time, even across a DST change`() {
        val timeBox = TimeBox(start = LocalTime.of(1, 0), duration = Duration.ofHours(3))

        val interval = timeBox.on(LocalDate.of(2026, 3, 29), madrid)

        assertThat(Duration.between(interval.start, interval.end)).isEqualTo(Duration.ofHours(3))
        assertThat(interval.end.toLocalTime()).isEqualTo(LocalTime.of(5, 0))
    }

    @ParameterizedTest
    @ValueSource(longs = [0, -1, 24 * 60 + 1])
    fun `rejects durations outside 1 minute to 24 hours`(minutes: Long) {
        assertThrows<IllegalArgumentException> {
            TimeBox(start = LocalTime.NOON, duration = Duration.ofMinutes(minutes))
        }
    }

    @Test
    fun `accepts exactly 24 hours`() {
        val timeBox = TimeBox(start = LocalTime.MIDNIGHT, duration = TimeBox.MAX_DURATION)

        assertThat(timeBox.duration).isEqualTo(Duration.ofHours(24))
    }

    private fun zoned(text: String): ZonedDateTime = ZonedDateTime.parse(text)
}
