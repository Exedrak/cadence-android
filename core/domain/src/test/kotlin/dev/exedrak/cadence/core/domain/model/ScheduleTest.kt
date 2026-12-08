package dev.exedrak.cadence.core.domain.model

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.RecurrenceRule.Daily
import dev.exedrak.cadence.core.domain.model.RecurrenceRule.EveryNDays
import dev.exedrak.cadence.core.domain.model.RecurrenceRule.Weekly
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate

class ScheduleTest {
    // 2026-12-07 is a Monday.
    private val monday = LocalDate.of(2026, 12, 7)

    @Nested
    inner class DailyRule {
        private val schedule = Schedule(rule = Daily, startDate = monday)

        @Test
        fun `occurs every day from the start date`() {
            assertThat(schedule.datesBetween(monday, monday.plusDays(3)).toList())
                .containsExactly(monday, monday.plusDays(1), monday.plusDays(2), monday.plusDays(3))
                .inOrder()
        }

        @Test
        fun `does not occur before the start date`() {
            assertThat(schedule.occursOn(monday.minusDays(1))).isFalse()
            assertThat(schedule.nextDateOnOrAfter(monday.minusDays(10))).isEqualTo(monday)
        }
    }

    @Nested
    inner class WeeklyRule {
        private val schedule = Schedule(rule = Weekly(setOf(MONDAY, WEDNESDAY, FRIDAY)), startDate = monday)

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource(
            "2026-12-07, 2026-12-07", // Monday itself
            "2026-12-08, 2026-12-09", // Tuesday -> Wednesday
            "2026-12-12, 2026-12-14", // Saturday -> next Monday
        )
        fun `finds the next matching weekday`(
            from: LocalDate,
            expected: LocalDate,
        ) {
            assertThat(schedule.nextDateOnOrAfter(from)).isEqualTo(expected)
        }

        @Test
        fun `only occurs on the chosen weekdays`() {
            assertThat(schedule.occursOn(monday.plusDays(1))).isFalse()
            assertThat(schedule.occursOn(monday.plusDays(2))).isTrue()
        }

        @Test
        fun `rejects an empty set of days`() {
            assertThrows<IllegalArgumentException> { Weekly(emptySet()) }
        }
    }

    @Nested
    inner class EveryNDaysRule {
        private val schedule = Schedule(rule = EveryNDays(3), startDate = monday)

        @Test
        fun `is anchored to the start date`() {
            assertThat(schedule.datesBetween(monday, monday.plusDays(9)).toList())
                .containsExactly(monday, monday.plusDays(3), monday.plusDays(6), monday.plusDays(9))
                .inOrder()
        }

        @Test
        fun `skips the days in between`() {
            assertThat(schedule.occursOn(monday.plusDays(1))).isFalse()
            assertThat(schedule.nextDateOnOrAfter(monday.plusDays(1))).isEqualTo(monday.plusDays(3))
        }

        @Test
        fun `keeps its rhythm across month ends and leap days`() {
            val leap = Schedule(rule = EveryNDays(2), startDate = LocalDate.of(2028, 2, 27))

            assertThat(leap.datesBetween(LocalDate.of(2028, 2, 27), LocalDate.of(2028, 3, 3)).toList())
                .containsExactly(
                    LocalDate.of(2028, 2, 27),
                    LocalDate.of(2028, 2, 29),
                    LocalDate.of(2028, 3, 2),
                ).inOrder()
        }

        @Test
        fun `is fast for dates far in the future`() {
            val farAway = monday.plusYears(50)

            val next = schedule.nextDateOnOrAfter(farAway)

            assertThat(next).isAtLeast(farAway)
            assertThat(next).isLessThan(farAway.plusDays(3))
        }

        @Test
        fun `rejects intervals outside 1 to 365 days`() {
            assertThrows<IllegalArgumentException> { EveryNDays(0) }
            assertThrows<IllegalArgumentException> { EveryNDays(366) }
        }
    }

    @Nested
    inner class Bounds {
        private val schedule = Schedule(rule = Daily, startDate = monday, endDate = monday.plusDays(2))

        @Test
        fun `does not occur after the end date`() {
            assertThat(schedule.occursOn(monday.plusDays(2))).isTrue()
            assertThat(schedule.occursOn(monday.plusDays(3))).isFalse()
            assertThat(schedule.nextDateOnOrAfter(monday.plusDays(3))).isNull()
        }

        @Test
        fun `stops listing dates at the end date`() {
            assertThat(schedule.datesBetween(monday, monday.plusDays(30)).toList()).hasSize(3)
        }

        @Test
        fun `rejects an end date before the start date`() {
            assertThrows<IllegalArgumentException> {
                Schedule(rule = Daily, startDate = monday, endDate = monday.minusDays(1))
            }
        }

        @Test
        fun `an empty range yields no dates`() {
            assertThat(schedule.datesBetween(monday.plusDays(1), monday).toList()).isEmpty()
        }
    }

    @Nested
    inner class OnceRule {
        private val schedule = Schedule(RecurrenceRule.Once, startDate = LocalDate.of(2026, 12, 9))

        @Test
        fun `occurs only on its start date`() {
            assertThat(schedule.datesBetween(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).toList())
                .containsExactly(LocalDate.of(2026, 12, 9))
            assertThat(schedule.nextDateOnOrAfter(LocalDate.of(2026, 12, 10))).isNull()
        }

        @Test
        fun `rejects an end date after its only day`() {
            assertThrows<IllegalArgumentException> {
                Schedule(RecurrenceRule.Once, LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 10))
            }
        }
    }
}
