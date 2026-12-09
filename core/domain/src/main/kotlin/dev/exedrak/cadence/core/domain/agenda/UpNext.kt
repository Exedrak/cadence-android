package dev.exedrak.cadence.core.domain.agenda

import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import java.time.Instant

/**
 * The pending [entries] that have not ended by [now], earliest first, at most [limit] of them. A block that is
 * running counts, so the home-screen widget shows what to do right now before what comes next.
 */
public fun upNext(
    entries: List<AgendaEntry>,
    now: Instant,
    limit: Int,
): List<AgendaEntry> =
    entries
        .filter {
            it.status == OccurrenceStatus.PENDING &&
                it.occurrence.interval.end
                    .toInstant()
                    .isAfter(now)
        }.sortedWith(compareBy<AgendaEntry> { it.occurrence.interval.start }.thenBy { it.activity.title.lowercase() })
        .take(limit)
