package dev.exedrak.cadence.core.domain.stats

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus.DONE
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus.SKIPPED
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.task
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

class StatsTest {
    /** A Wednesday, two weeks after the activities start. */
    private val today = MONDAY.plusDays(16)
    private val daily = activity(id = 1, title = "Workout", startDate = MONDAY)

    private fun Activity.statuses(
        vararg byDaysAgo: Pair<Long, OccurrenceStatus>,
    ): Map<OccurrenceKey, OccurrenceStatus> =
        byDaysAgo.associate { (daysAgo, status) -> OccurrenceKey(id, today.minusDays(daysAgo)) to status }

    @Test
    fun `the current streak counts back from yesterday while today is still pending`() {
        val statuses = daily.statuses(1L to DONE, 2L to DONE, 3L to DONE, 4L to DONE)

        assertThat(daily.streaks(statuses, today)).isEqualTo(Streaks(current = 4, best = 4))
    }

    @Test
    fun `doing today extends the streak`() {
        val statuses = daily.statuses(0L to DONE, 1L to DONE)

        assertThat(daily.streaks(statuses, today).current).isEqualTo(2)
    }

    @Test
    fun `a missed day ends the streak but the best one is remembered`() {
        // Five done, one missed (5 days ago), then four done.
        val statuses =
            daily.statuses(
                *((1L..4L).map { it to DONE } + (6L..10L).map { it to DONE }).toTypedArray(),
            )

        assertThat(daily.streaks(statuses, today)).isEqualTo(Streaks(current = 4, best = 5))
    }

    @Test
    fun `a skipped day neither breaks nor extends a streak`() {
        val statuses = daily.statuses(1L to DONE, 2L to SKIPPED, 3L to DONE)

        assertThat(daily.streaks(statuses, today)).isEqualTo(Streaks(current = 2, best = 2))
    }

    @Test
    fun `only scheduled days count`() {
        val mondays = activity(id = 2, rule = RecurrenceRule.Weekly(setOf(DayOfWeek.MONDAY)), startDate = MONDAY)
        val statuses =
            listOf(MONDAY, MONDAY.plusWeeks(1), MONDAY.plusWeeks(2)).associate {
                OccurrenceKey(mondays.id, it) to DONE
            }

        assertThat(mondays.streaks(statuses, today).current).isEqualTo(3)
    }

    @Test
    fun `completion leaves out skipped occurrences and today's pending one`() {
        val statuses = daily.statuses(1L to DONE, 2L to SKIPPED, 3L to DONE)

        // 4 days ago was missed, 3 done, 2 skipped, 1 done, and today is still pending.
        val completion = daily.completion(statuses, today.minusDays(4), today, today)

        assertThat(completion).isEqualTo(Completion(done = 2, due = 3))
        assertThat(completion.rate).isWithin(0.001f).of(2f / 3)
    }

    @Test
    fun `nothing due has no rate`() {
        assertThat(daily.completion(emptyMap(), today, today, today).rate).isNull()
        assertThat(daily.completion(emptyMap(), today.plusDays(1), today.plusDays(7), today)).isEqualTo(Completion.NONE)
    }

    @Test
    fun `the overview ranks by current streak, skips project tasks and lays out the last eight weeks`() {
        val reading = activity(id = 3, title = "Reading", startDate = MONDAY)
        val step = task(id = 4, projectId = 1, date = today.minusDays(1))
        val statuses = daily.statuses(1L to DONE) + reading.statuses(1L to DONE, 2L to DONE)

        val overview = statsOverview(listOf(daily, reading, step), statuses, today, WeekFields.of(Locale.UK))

        assertThat(overview.activities.map { it.activity.title }).containsExactly("Reading", "Workout").inOrder()
        assertThat(overview.weeks).hasSize(StatsWindow.WEEKS)
        assertThat(overview.weeks.last().start).isEqualTo(LocalDate.of(2026, 12, 21))
        // This week, Monday and Tuesday were due for both activities; three of the four were done.
        assertThat(overview.weeks.last().completion).isEqualTo(Completion(done = 3, due = 4))
        assertThat(overview.weeks.first().completion).isEqualTo(Completion.NONE)
    }
}
