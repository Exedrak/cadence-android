package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.repository.OccurrenceStatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/** In-memory [OccurrenceStatusRepository] for tests. Set [failure] to make writes throw it. */
public class FakeOccurrenceStatusRepository : OccurrenceStatusRepository {
    private val statuses = MutableStateFlow<Map<OccurrenceKey, OccurrenceStatus>>(emptyMap())

    public var failure: Throwable? = null

    public val stored: Map<OccurrenceKey, OccurrenceStatus> get() = statuses.value

    override fun observeBetween(
        from: LocalDate,
        toInclusive: LocalDate,
    ): Flow<Map<OccurrenceKey, OccurrenceStatus>> =
        statuses.map { all -> all.filterKeys { !it.date.isBefore(from) && !it.date.isAfter(toInclusive) } }

    override suspend fun setStatus(
        key: OccurrenceKey,
        status: OccurrenceStatus,
    ) {
        failure?.let { throw it }
        statuses.update { if (status == OccurrenceStatus.PENDING) it - key else it + (key to status) }
    }
}
