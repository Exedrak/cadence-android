package dev.exedrak.cadence.core.domain.repository

import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Stores what happened to individual occurrences (done or skipped). */
public interface OccurrenceStatusRepository {
    /** Non-pending statuses of occurrences dated in `[from, toInclusive]`, re-emitted on every change. */
    public fun observeBetween(
        from: LocalDate,
        toInclusive: LocalDate,
    ): Flow<Map<OccurrenceKey, OccurrenceStatus>>

    /** Records [status] for [key]. Setting [OccurrenceStatus.PENDING] forgets any stored status. */
    public suspend fun setStatus(
        key: OccurrenceKey,
        status: OccurrenceStatus,
    )
}
