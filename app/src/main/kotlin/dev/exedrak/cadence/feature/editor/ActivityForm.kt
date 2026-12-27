package dev.exedrak.cadence.feature.editor

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityDraft
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** How the user wants an activity to repeat; maps 1:1 to a [RecurrenceRule]. Only project tasks use [ONCE]. */
enum class RepeatKind { ONCE, DAILY, WEEKLY, EVERY_N_DAYS }

/** A user-correctable problem in the form, shown next to the field it belongs to. */
enum class FormError { BLANK_TITLE, TITLE_TOO_LONG, NO_WEEKDAY, END_BEFORE_START }

/** Result of validating an [ActivityForm]: either a draft ready to save or the errors to show. */
sealed interface FormValidation {
    data class Valid(
        val draft: ActivityDraft,
    ) : FormValidation

    data class Invalid(
        val errors: Set<FormError>,
    ) : FormValidation
}

/**
 * Editable, always-constructible state of the activity editor.
 *
 * Unlike the domain model it may be invalid while the user is typing; [validate] turns it into an [ActivityDraft]
 * or explains what is wrong. Numeric fields are clamped by the setters, so they cannot become invalid.
 */
data class ActivityForm(
    val title: String = "",
    val repeat: RepeatKind = RepeatKind.DAILY,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val intervalDays: Int = DEFAULT_INTERVAL_DAYS,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val startTime: LocalTime = DEFAULT_START_TIME,
    val durationMinutes: Int = DEFAULT_DURATION_MINUTES,
    val reminderMinutes: Set<Int> = setOf(0),
    val color: ActivityColor = ActivityColor.DEFAULT,
    /** Set for a task of a project; the task then happens once and takes the project's color. */
    val projectId: ProjectId? = null,
) {
    val isTask: Boolean get() = projectId != null

    /** A recurring activity whose range is a single day: it happens that day only, so it has no repeat choice. */
    val isSingleDay: Boolean get() = !isTask && endDate == startDate

    /** Moving the start keeps the range's length, so the end never falls before it. */
    fun withStartDate(date: LocalDate): ActivityForm =
        copy(startDate = date, endDate = endDate?.let { date.plusDays(ChronoUnit.DAYS.between(startDate, it)) })

    fun withIntervalDays(days: Int): ActivityForm =
        copy(intervalDays = days.coerceIn(MIN_INTERVAL_DAYS, RecurrenceRule.EveryNDays.MAX_INTERVAL))

    fun withDurationMinutes(minutes: Int): ActivityForm =
        copy(durationMinutes = minutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES))

    /** Switching to weekly with no day selected preselects the start date's weekday, saving the user a tap. */
    fun withRepeat(kind: RepeatKind): ActivityForm =
        copy(
            repeat = kind,
            weekdays = if (kind == RepeatKind.WEEKLY && weekdays.isEmpty()) setOf(startDate.dayOfWeek) else weekdays,
        )

    fun withWeekdayToggled(day: DayOfWeek): ActivityForm =
        copy(weekdays = if (day in weekdays) weekdays - day else weekdays + day)

    fun withReminderToggled(minutes: Int): ActivityForm =
        copy(reminderMinutes = if (minutes in reminderMinutes) reminderMinutes - minutes else reminderMinutes + minutes)

    fun validate(): FormValidation {
        val errors =
            buildSet {
                val trimmed = title.trim()
                if (trimmed.isEmpty()) add(FormError.BLANK_TITLE)
                if (trimmed.length > Activity.MAX_TITLE_LENGTH) add(FormError.TITLE_TOO_LONG)
                if (repeat == RepeatKind.WEEKLY && weekdays.isEmpty()) add(FormError.NO_WEEKDAY)
                if (repeat != RepeatKind.ONCE && endDate != null && endDate.isBefore(startDate)) {
                    add(FormError.END_BEFORE_START)
                }
            }
        return if (errors.isEmpty()) FormValidation.Valid(toDraft()) else FormValidation.Invalid(errors)
    }

    private fun toDraft(): ActivityDraft =
        ActivityDraft(
            title = title.trim(),
            schedule =
                Schedule(
                    rule = toRule(),
                    startDate = startDate,
                    endDate = endDate.takeIf { repeat != RepeatKind.ONCE },
                ),
            timeBox = TimeBox(start = startTime, duration = Duration.ofMinutes(durationMinutes.toLong())),
            reminders = reminderMinutes.mapTo(mutableSetOf()) { ReminderOffset.minutesBefore(it.toLong()) },
            color = color,
            projectId = projectId,
        )

    private fun toRule(): RecurrenceRule =
        // A single day happens on that day, whatever repeat was chosen before the range was narrowed.
        if (isSingleDay && repeat != RepeatKind.ONCE) {
            RecurrenceRule.Daily
        } else {
            repeatRule()
        }

    private fun repeatRule(): RecurrenceRule =
        when (repeat) {
            RepeatKind.ONCE -> RecurrenceRule.Once
            RepeatKind.DAILY -> RecurrenceRule.Daily
            RepeatKind.WEEKLY -> RecurrenceRule.Weekly(weekdays)
            RepeatKind.EVERY_N_DAYS -> RecurrenceRule.EveryNDays(intervalDays)
        }

    companion object {
        val DEFAULT_START_TIME: LocalTime = LocalTime.of(9, 0)
        const val DEFAULT_DURATION_MINUTES = 30
        const val DEFAULT_INTERVAL_DAYS = 2
        const val MIN_INTERVAL_DAYS = 2
        const val MIN_DURATION_MINUTES = 5
        const val MAX_DURATION_MINUTES = 24 * 60
        const val DURATION_STEP_MINUTES = 5

        /** Reminder offsets offered in the editor, in minutes before the start. */
        val REMINDER_CHOICES: List<Int> = listOf(0, 5, 10, 15, 30, 60)

        /**
         * A blank form for a new activity on [today] only, drawn in [color]. It repeats only once the user widens its
         * dates or turns off the end date, so nothing keeps appearing past the days the user chose.
         */
        fun new(
            today: LocalDate,
            color: ActivityColor = ActivityColor.DEFAULT,
        ): ActivityForm = ActivityForm(startDate = today, endDate = today, color = color)

        /** A blank one-off task of [project], on [today] if the project is running, otherwise on its first day. */
        fun newTask(
            project: Project,
            today: LocalDate,
        ): ActivityForm =
            ActivityForm(
                repeat = RepeatKind.ONCE,
                startDate = today.coerceIn(project.startDate, project.endDate),
                color = project.color,
                projectId = project.id,
            )

        /** A form pre-filled with an existing [activity]. */
        fun from(activity: Activity): ActivityForm {
            val rule = activity.schedule.rule
            return ActivityForm(
                title = activity.title,
                repeat =
                    when (rule) {
                        RecurrenceRule.Once -> RepeatKind.ONCE
                        RecurrenceRule.Daily -> RepeatKind.DAILY
                        is RecurrenceRule.Weekly -> RepeatKind.WEEKLY
                        is RecurrenceRule.EveryNDays -> RepeatKind.EVERY_N_DAYS
                    },
                weekdays = (rule as? RecurrenceRule.Weekly)?.days.orEmpty(),
                intervalDays = (rule as? RecurrenceRule.EveryNDays)?.interval ?: DEFAULT_INTERVAL_DAYS,
                startDate = activity.schedule.startDate,
                endDate = activity.schedule.endDate,
                startTime = activity.timeBox.start,
                durationMinutes =
                    activity.timeBox.duration
                        .toMinutes()
                        .toInt(),
                reminderMinutes = activity.reminders.mapTo(mutableSetOf()) { it.beforeStart.toMinutes().toInt() },
                color = activity.color,
                projectId = activity.projectId,
            )
        }
    }
}
