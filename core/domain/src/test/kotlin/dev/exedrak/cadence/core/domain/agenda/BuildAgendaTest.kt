package dev.exedrak.cadence.core.domain.agenda

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.testing.BOGOTA
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import org.junit.jupiter.api.Test

class BuildAgendaTest {
    private val deepWork = activity(id = 1, start = "09:00", minutes = 120)
    private val meeting = activity(id = 2, start = "10:00", minutes = 30)
    private val lunch = activity(id = 3, start = "12:00", minutes = 60)

    @Test
    fun `occurrences without a stored status are pending`() {
        val agenda = buildAgenda(listOf(lunch), emptyMap(), MONDAY, MONDAY, BOGOTA)

        assertThat(agenda.single().status).isEqualTo(OccurrenceStatus.PENDING)
        assertThat(agenda.single().activity).isEqualTo(lunch)
    }

    @Test
    fun `stored statuses apply to their own date only`() {
        val statuses = mapOf(OccurrenceKey(ActivityId(3), MONDAY) to OccurrenceStatus.DONE)

        val agenda = buildAgenda(listOf(lunch), statuses, MONDAY, MONDAY.plusDays(1), BOGOTA)

        assertThat(agenda.map { it.status }).containsExactly(OccurrenceStatus.DONE, OccurrenceStatus.PENDING).inOrder()
    }

    @Test
    fun `overlapping entries are flagged as conflicts`() {
        val agenda = buildAgenda(listOf(deepWork, meeting, lunch), emptyMap(), MONDAY, MONDAY, BOGOTA)

        assertThat(
            agenda.filter { it.hasConflict }.map { it.activity.id },
        ).containsExactly(ActivityId(1), ActivityId(2))
    }

    @Test
    fun `a skipped occurrence frees its time and no longer conflicts`() {
        val statuses = mapOf(OccurrenceKey(ActivityId(2), MONDAY) to OccurrenceStatus.SKIPPED)

        val agenda = buildAgenda(listOf(deepWork, meeting), statuses, MONDAY, MONDAY, BOGOTA)

        assertThat(agenda.none { it.hasConflict }).isTrue()
        assertThat(agenda.map { it.status }).contains(OccurrenceStatus.SKIPPED)
    }
}
