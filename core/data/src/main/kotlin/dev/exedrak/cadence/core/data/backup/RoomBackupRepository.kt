package dev.exedrak.cadence.core.data.backup

import androidx.room.withTransaction
import dev.exedrak.cadence.core.data.local.CadenceDatabase
import dev.exedrak.cadence.core.data.local.OccurrenceStatusEntity
import dev.exedrak.cadence.core.data.mapper.ColorCodes
import dev.exedrak.cadence.core.data.mapper.RuleTypeCodes
import dev.exedrak.cadence.core.data.mapper.toDomain
import dev.exedrak.cadence.core.data.mapper.toEntity
import dev.exedrak.cadence.core.data.mapper.toOffsetSeconds
import dev.exedrak.cadence.core.data.mapper.toStatus
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.OccurrenceKey
import dev.exedrak.cadence.core.domain.model.OccurrenceStatus
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import dev.exedrak.cadence.core.domain.repository.BackupRepository
import dev.exedrak.cadence.core.domain.repository.RestoreResult
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Clock
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

internal class RoomBackupRepository
    @Inject
    constructor(
        private val database: CadenceDatabase,
        private val clock: Clock,
    ) : BackupRepository {
        private val json =
            Json {
                prettyPrint = true
                ignoreUnknownKeys = true
                encodeDefaults = true
            }

        override suspend fun export(): String {
            val document =
                database.withTransaction {
                    BackupDocument(
                        exportedAt = Instant.now(clock).toString(),
                        projects = database.projectDao().all().map { it.toDomain().toBackup() },
                        activities = database.activityDao().all().map { it.toDomain().toBackup() },
                        statuses =
                            database.occurrenceStatusDao().all().map {
                                BackupStatus(it.activityId, LocalDate.ofEpochDay(it.epochDay).toString(), it.status)
                            },
                    )
                }
            return json.encodeToString(BackupDocument.serializer(), document)
        }

        override suspend fun restore(document: String): RestoreResult {
            val parsed =
                try {
                    val header = json.parseToJsonElement(document).jsonObject
                    if (header["format"]?.jsonPrimitive?.content != BackupDocument.FORMAT) return RestoreResult.Invalid
                    if ((header["version"]?.jsonPrimitive?.int ?: 0) > BackupDocument.CURRENT_VERSION) {
                        return RestoreResult.NewerVersion
                    }
                    json.decodeFromString(BackupDocument.serializer(), document)
                } catch (e: SerializationException) {
                    return RestoreResult.Invalid
                } catch (e: IllegalArgumentException) {
                    return RestoreResult.Invalid
                }
            val contents = parsed.toDomainOrNull() ?: return RestoreResult.Invalid
            database.withTransaction {
                // Statuses and reminders go with their activities, and tasks with their projects.
                database.activityDao().deleteAll()
                database.projectDao().deleteAll()
                contents.projects.forEach { database.projectDao().insert(it.toEntity()) }
                contents.activities.forEach {
                    database.activityDao().insertWithReminders(it.toEntity(), it.reminders.toOffsetSeconds())
                }
                database.occurrenceStatusDao().insertAll(
                    contents.statuses.mapNotNull { (key, status) ->
                        key.toEntity(status)
                    },
                )
            }
            return RestoreResult.Restored(activities = contents.activities.size, projects = contents.projects.size)
        }
    }

private class Contents(
    val projects: List<Project>,
    val activities: List<Activity>,
    val statuses: List<Pair<OccurrenceKey, OccurrenceStatus>>,
)

/** Validates the whole document through the domain models, or returns `null` if anything in it is not valid. */
private fun BackupDocument.toDomainOrNull(): Contents? =
    try {
        val projects = projects.map { it.toDomain() }
        val activities = activities.map { it.toDomain() }
        val projectIds = projects.map { it.id }.toSet()
        val activityIds = activities.map { it.id }.toSet()
        val statuses =
            statuses.map { status ->
                val key = OccurrenceKey(ActivityId(status.activityId), LocalDate.parse(status.date))
                val entity =
                    OccurrenceStatusEntity(
                        status.activityId,
                        key.date.toEpochDay(),
                        status.status,
                    )
                key to entity.toStatus()
            }
        val consistent =
            projectIds.size == projects.size &&
                activityIds.size == activities.size &&
                activities.all { it.projectId == null || it.projectId in projectIds } &&
                statuses.all { (key, status) -> key.activityId in activityIds && status != OccurrenceStatus.PENDING } &&
                statuses.map { it.first }.toSet().size == statuses.size
        if (consistent) Contents(projects, activities, statuses) else null
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: IllegalStateException) {
        null
    } catch (e: DateTimeException) {
        null
    } catch (e: ArithmeticException) {
        null
    }

private fun Project.toBackup() =
    BackupProject(id.value, name, ColorCodes.codeOf(color), startDate.toString(), endDate.toString())

private fun BackupProject.toDomain() =
    Project(
        id = ProjectId(id),
        name = name,
        color = requireNotNull(ColorCodes.colorOf(color)) { "Unknown color $color" },
        startDate = LocalDate.parse(startDate),
        endDate = LocalDate.parse(endDate),
    )

private fun Activity.toBackup(): BackupActivity {
    val rule = schedule.rule
    return BackupActivity(
        id = id.value,
        title = title,
        rule =
            when (rule) {
                RecurrenceRule.Once -> RuleTypeCodes.ONCE
                RecurrenceRule.Daily -> RuleTypeCodes.DAILY
                is RecurrenceRule.Weekly -> RuleTypeCodes.WEEKLY
                is RecurrenceRule.EveryNDays -> RuleTypeCodes.EVERY_N_DAYS
            },
        weekdays =
            (rule as? RecurrenceRule.Weekly)
                ?.days
                .orEmpty()
                .sorted()
                .map { it.name },
        intervalDays = (rule as? RecurrenceRule.EveryNDays)?.interval,
        startDate = schedule.startDate.toString(),
        endDate = schedule.endDate?.toString(),
        startTime = timeBox.start.toString(),
        durationMinutes = timeBox.duration.toMinutes(),
        reminderMinutesBefore = reminders.map { it.beforeStart.toMinutes() }.sorted(),
        color = ColorCodes.codeOf(color),
        projectId = projectId?.value,
    )
}

private fun BackupActivity.toDomain(): Activity {
    val rule =
        when (rule) {
            RuleTypeCodes.ONCE -> RecurrenceRule.Once
            RuleTypeCodes.DAILY -> RecurrenceRule.Daily
            RuleTypeCodes.WEEKLY -> RecurrenceRule.Weekly(weekdays.map { DayOfWeek.valueOf(it) }.toSet())
            RuleTypeCodes.EVERY_N_DAYS -> RecurrenceRule.EveryNDays(requireNotNull(intervalDays) { "Missing interval" })
            else -> throw IllegalArgumentException("Unknown rule $rule")
        }
    return Activity(
        id = ActivityId(id),
        title = title,
        schedule = Schedule(rule, LocalDate.parse(startDate), endDate?.let(LocalDate::parse)),
        timeBox = TimeBox(LocalTime.parse(startTime), Duration.ofMinutes(durationMinutes)),
        reminders = reminderMinutesBefore.map { ReminderOffset.minutesBefore(it) }.toSet(),
        color = requireNotNull(ColorCodes.colorOf(color)) { "Unknown color $color" },
        projectId = projectId?.let(::ProjectId),
    )
}
