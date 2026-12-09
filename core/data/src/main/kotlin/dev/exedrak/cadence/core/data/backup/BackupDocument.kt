package dev.exedrak.cadence.core.data.backup

import kotlinx.serialization.Serializable

/**
 * The backup file format. It is independent of the Room schema and readable by people: dates and times are ISO 8601,
 * rules, colors and statuses are the same stable codes the database uses. Bump [CURRENT_VERSION] on any change a
 * previous version could not read.
 */
@Serializable
internal data class BackupDocument(
    val format: String = FORMAT,
    val version: Int = CURRENT_VERSION,
    val exportedAt: String,
    val projects: List<BackupProject> = emptyList(),
    val activities: List<BackupActivity> = emptyList(),
    val statuses: List<BackupStatus> = emptyList(),
) {
    companion object {
        const val FORMAT = "cadence-backup"
        const val CURRENT_VERSION = 1
    }
}

@Serializable
internal data class BackupProject(
    val id: Long,
    val name: String,
    val color: String,
    val startDate: String,
    val endDate: String,
)

@Serializable
internal data class BackupActivity(
    val id: Long,
    val title: String,
    val rule: String,
    /** ISO day names (`MONDAY`…) for weekly rules. */
    val weekdays: List<String> = emptyList(),
    /** For every-N-days rules. */
    val intervalDays: Int? = null,
    val startDate: String,
    val endDate: String? = null,
    /** Local start time, `HH:mm` or `HH:mm:ss`. */
    val startTime: String,
    val durationMinutes: Long,
    val reminderMinutesBefore: List<Long> = emptyList(),
    val color: String,
    val projectId: Long? = null,
)

@Serializable
internal data class BackupStatus(
    val activityId: Long,
    val date: String,
    val status: String,
)
