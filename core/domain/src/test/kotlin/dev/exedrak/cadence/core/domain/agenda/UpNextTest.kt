package dev.exedrak.cadence.core.domain.agenda

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.testing.BOGOTA
import dev.exedrak.cadence.core.domain.testing.MONDAY
import dev.exedrak.cadence.core.domain.testing.activity
import org.junit.jupiter.api.Test
import java.time.LocalTime

class UpNextTest {
    private val early = activity(id = 1, title = "Workout", start = "07:00")
    private val running = activity(id = 2, title = "Deep work", start = "09:00")
    private val later = activity(id = 3, title = "Reading", start = "18:00")
    private val done = activity(id = 4, title = "Stand-up", start = "11:00")

    private fun entries() =
        buildAgenda(
            listOf(early, running, later, done),
            mapOf(OccurrenceKey(done.id, MONDAY) to OccurrenceStatus.DONE),
            MONDAY,
            MONDAY,
            BOGOTA,
        )

    private val at930 = MONDAY.atTime(LocalTime.of(9, 30)).atZone(BOGOTA).toInstant()

    @Test
    fun `keeps the running block and later pending ones, earliest first`() {
        assertThat(upNext(entries(), at930, limit = 5).map { it.activity.title })
            .containsExactly("Deep work", "Reading")
            .inOrder()
    }

    @Test
    fun `stops at the limit`() {
        assertThat(upNext(entries(), at930, limit = 1).map { it.activity.title }).containsExactly("Deep work")
    }

    @Test
    fun `nothing is left after the last block ends`() {
        val night = MONDAY.atTime(23, 59).atZone(BOGOTA).toInstant()

        assertThat(upNext(entries(), night, limit = 5)).isEmpty()
    }
}
