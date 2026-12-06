package dev.exedrak.cadence.core.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.ZonedDateTime

class TimeIntervalTest {
    @Test
    fun `overlapping intervals are detected`() {
        val a = interval("09:00", "10:00")
        val b = interval("09:30", "10:30")

        assertThat(a.overlaps(b)).isTrue()
        assertThat(b.overlaps(a)).isTrue()
    }

    @Test
    fun `back-to-back intervals do not overlap`() {
        val a = interval("09:00", "10:00")
        val b = interval("10:00", "11:00")

        assertThat(a.overlaps(b)).isFalse()
    }

    @Test
    fun `an interval nested inside another overlaps it`() {
        assertThat(interval("09:00", "12:00").overlaps(interval("10:00", "10:15"))).isTrue()
    }

    @Test
    fun `end must be after start`() {
        assertThrows<IllegalArgumentException> { interval("10:00", "10:00") }
        assertThrows<IllegalArgumentException> { interval("10:00", "09:00") }
    }

    private fun interval(
        start: String,
        end: String,
    ) = TimeInterval(
        start = ZonedDateTime.parse("2026-12-07T$start-05:00[America/Bogota]"),
        end = ZonedDateTime.parse("2026-12-07T$end-05:00[America/Bogota]"),
    )
}
