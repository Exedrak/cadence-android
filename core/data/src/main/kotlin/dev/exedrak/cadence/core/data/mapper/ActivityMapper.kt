package dev.exedrak.cadence.core.data.mapper

import dev.exedrak.cadence.core.data.local.ActivityEntity
import dev.exedrak.cadence.core.data.local.ActivityWithReminders
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** Stable values of the `rule_type` column. Never change an existing value: it is persisted. */
internal object RuleTypeCodes {
    const val DAILY = "daily"
    const val WEEKLY = "weekly"
    const val EVERY_N_DAYS = "every_n_days"
    const val ONCE = "once"
}

/** Stable values of the `color` column. Never change an existing value: it is persisted. */
internal object ColorCodes {
    private val codes =
        mapOf(
            ActivityColor.TEAL to "teal",
            ActivityColor.BLUE to "blue",
            ActivityColor.INDIGO to "indigo",
            ActivityColor.PURPLE to "purple",
            ActivityColor.PINK to "pink",
            ActivityColor.RED to "red",
            ActivityColor.ORANGE to "orange",
            ActivityColor.AMBER to "amber",
            ActivityColor.GREEN to "green",
            ActivityColor.GRAPHITE to "graphite",
        )
    private val colors = codes.entries.associate { (color, code) -> code to color }

    fun codeOf(color: ActivityColor): String = codes.getValue(color)

    fun colorOf(code: String): ActivityColor? = colors[code]
}

/** Thrown when a stored row cannot be turned into a valid domain object (activity or occurrence status). */
internal class CorruptDataException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

internal fun ActivityWithReminders.toDomain(): Activity =
    try {
        Activity(
            id = ActivityId(activity.id),
            title = activity.title,
            schedule = activity.toSchedule(),
            timeBox =
                TimeBox(
                    start = LocalTime.ofSecondOfDay(activity.startSecondOfDay.toLong()),
                    duration = Duration.ofSeconds(activity.durationSeconds),
                ),
            reminders = reminders.mapTo(mutableSetOf()) { ReminderOffset(Duration.ofSeconds(it.offsetSeconds)) },
            color =
                ColorCodes.colorOf(activity.color)
                    ?: throw CorruptDataException("Activity ${activity.id} has unknown color '${activity.color}'"),
            projectId = activity.projectId?.let(::ProjectId),
        )
    } catch (e: IllegalArgumentException) {
        throw CorruptDataException("Activity ${activity.id} has invalid stored data", e)
    }

internal fun ActivityDraft.toEntity(): ActivityEntity = toEntity(id = 0, title, schedule, timeBox, color, projectId)

internal fun Activity.toEntity(): ActivityEntity = toEntity(id = id.value, title, schedule, timeBox, color, projectId)

internal fun Set<ReminderOffset>.toOffsetSeconds(): List<Long> = map { it.beforeStart.seconds }

internal fun Set<DayOfWeek>.toWeekdaysMask(): Int = fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

internal fun Int.toWeekdays(): Set<DayOfWeek> =
    DayOfWeek.entries.filterTo(mutableSetOf()) {
        this and
            (1 shl (it.value - 1)) !=
            0
    }

private fun toEntity(
    id: Long,
    title: String,
    schedule: Schedule,
    timeBox: TimeBox,
    color: ActivityColor,
    projectId: ProjectId?,
): ActivityEntity {
    val rule = schedule.rule
    return ActivityEntity(
        id = id,
        title = title,
        ruleType =
            when (rule) {
                RecurrenceRule.Once -> RuleTypeCodes.ONCE
                RecurrenceRule.Daily -> RuleTypeCodes.DAILY
                is RecurrenceRule.Weekly -> RuleTypeCodes.WEEKLY
                is RecurrenceRule.EveryNDays -> RuleTypeCodes.EVERY_N_DAYS
            },
        weekdaysMask = (rule as? RecurrenceRule.Weekly)?.days?.toWeekdaysMask() ?: 0,
        intervalDays = (rule as? RecurrenceRule.EveryNDays)?.interval,
        startEpochDay = schedule.startDate.toEpochDay(),
        endEpochDay = schedule.endDate?.toEpochDay(),
        startSecondOfDay = timeBox.start.toSecondOfDay(),
        durationSeconds = timeBox.duration.seconds,
        color = ColorCodes.codeOf(color),
        projectId = projectId?.value,
    )
}

private fun ActivityEntity.toSchedule(): Schedule {
    val rule =
        when (ruleType) {
            RuleTypeCodes.ONCE -> {
                RecurrenceRule.Once
            }

            RuleTypeCodes.DAILY -> {
                RecurrenceRule.Daily
            }

            RuleTypeCodes.WEEKLY -> {
                RecurrenceRule.Weekly(weekdaysMask.toWeekdays())
            }

            RuleTypeCodes.EVERY_N_DAYS -> {
                RecurrenceRule.EveryNDays(
                    intervalDays ?: throw CorruptDataException("Activity $id has no interval for '$ruleType'"),
                )
            }

            else -> {
                throw CorruptDataException("Activity $id has unknown rule type '$ruleType'")
            }
        }
    return Schedule(
        rule = rule,
        startDate = LocalDate.ofEpochDay(startEpochDay),
        endDate = endEpochDay?.let(LocalDate::ofEpochDay),
    )
}
