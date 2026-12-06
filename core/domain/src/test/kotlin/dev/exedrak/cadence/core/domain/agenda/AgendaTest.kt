package dev.exedrak.cadence.core.domain.agenda

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule.EveryNDays
import dev.exedrak.cadence.core.domain.model.RecurrenceRule.Weekly
import dev.exedrak.cadence.core.domain.testing.BOGOTA
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import dev.exedrak.cadence.core.domain.testing.at
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.DayOfWeek.TUESDAY

class AgendaTest {
    @Test
    fun `lists the occurrences of an activity in a range`() {
        val gym = activity(rule = EveryNDays(2), start = "07:00")

        val occurrences = gym.occurrencesBetween(MONDAY, MONDAY.plusDays(4), BOGOTA)

        assertThat(occurrences.map { it.date }).containsExactly(MONDAY, MONDAY.plusDays(2), MONDAY.plusDays(4))
        assertThat(occurrences.first().interval.start).isEqualTo(at(MONDAY, "07:00"))
    }

    @Test
    fun `a day agenda is sorted by start time and skips activities that do not occur that day`() {
        val reading = activity(id = 1, start = "21:00")
        val standup = activity(id = 2, start = "09:30", minutes = 15)
        val tuesdaysOnly = activity(id = 3, rule = Weekly(setOf(TUESDAY)))

        val agenda = agendaFor(listOf(reading, standup, tuesdaysOnly), MONDAY, BOGOTA)

        assertThat(agenda.map { it.activityId }).containsExactly(ActivityId(2), ActivityId(1)).inOrder()
    }

    @Test
    fun `a block running past midnight also shows on the next day`() {
        val nightShift = activity(start = "23:00", minutes = 120, startDate = MONDAY, endDate = MONDAY)

        assertThat(agendaFor(listOf(nightShift), MONDAY, BOGOTA)).hasSize(1)
        assertThat(agendaFor(listOf(nightShift), MONDAY.plusDays(1), BOGOTA).single().date).isEqualTo(MONDAY)
        assertThat(agendaFor(listOf(nightShift), MONDAY.plusDays(2), BOGOTA)).isEmpty()
    }

    @Test
    fun `a week agenda covers every day of the range`() {
        val daily = activity()

        assertThat(agendaBetween(listOf(daily), MONDAY, MONDAY.plusDays(6), BOGOTA)).hasSize(7)
    }

    @Test
    fun `an inverted range is rejected`() {
        assertThrows<IllegalArgumentException> {
            agendaBetween(listOf(activity()), MONDAY, MONDAY.minusDays(1), BOGOTA)
        }
    }

    @Test
    fun `overlapping time boxes are reported as conflicts`() {
        val deepWork = activity(id = 1, start = "09:00", minutes = 120)
        val meeting = activity(id = 2, start = "10:00", minutes = 30)
        val lunch = activity(id = 3, start = "11:00", minutes = 60)

        val conflicts = findConflicts(agendaFor(listOf(lunch, meeting, deepWork), MONDAY, BOGOTA))

        assertThat(conflicts.map { it.first.activityId to it.second.activityId })
            .containsExactly(ActivityId(1) to ActivityId(2))
    }

    @Test
    fun `back-to-back time boxes are not conflicts`() {
        val first = activity(id = 1, start = "09:00", minutes = 60)
        val second = activity(id = 2, start = "10:00", minutes = 60)

        assertThat(findConflicts(agendaFor(listOf(first, second), MONDAY, BOGOTA))).isEmpty()
    }
}
