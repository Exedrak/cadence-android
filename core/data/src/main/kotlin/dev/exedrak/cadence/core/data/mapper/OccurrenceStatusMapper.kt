package dev.exedrak.cadence.core.data.mapper

import dev.exedrak.cadence.core.data.local.OccurrenceStatusEntity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import java.time.LocalDate

/** Stable values of the `status` column. Never change an existing value: it is persisted. */
internal object OccurrenceStatusCodes {
    const val DONE = "done"
    const val SKIPPED = "skipped"
}

internal fun OccurrenceStatusEntity.toKey(): OccurrenceKey =
    OccurrenceKey(ActivityId(activityId), LocalDate.ofEpochDay(epochDay))

internal fun OccurrenceStatusEntity.toStatus(): OccurrenceStatus =
    when (status) {
        OccurrenceStatusCodes.DONE -> OccurrenceStatus.DONE

        OccurrenceStatusCodes.SKIPPED -> OccurrenceStatus.SKIPPED

        else -> throw CorruptDataException(
            "Occurrence of activity $activityId on day $epochDay has unknown status '$status'",
        )
    }

/** Row for [status], or `null` for [OccurrenceStatus.PENDING], which is never stored. */
internal fun OccurrenceKey.toEntity(status: OccurrenceStatus): OccurrenceStatusEntity? {
    val code =
        when (status) {
            OccurrenceStatus.PENDING -> return null
            OccurrenceStatus.DONE -> OccurrenceStatusCodes.DONE
            OccurrenceStatus.SKIPPED -> OccurrenceStatusCodes.SKIPPED
        }
    return OccurrenceStatusEntity(activityId = activityId.value, epochDay = date.toEpochDay(), status = code)
}
