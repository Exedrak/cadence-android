package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.Project
import dev.exedrak.cadence.core.domain.model.ProjectId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

val BOGOTA: ZoneId = ZoneId.of("America/Bogota")
val MADRID: ZoneId = ZoneId.of("Europe/Madrid")

/** 2026-12-07 is a Monday. */
val MONDAY: LocalDate = LocalDate.of(2026, 12, 7)

fun activity(
    id: Long = 1,
    title: String = "Activity $id",
    rule: RecurrenceRule = RecurrenceRule.Daily,
    startDate: LocalDate = MONDAY,
    endDate: LocalDate? = null,
    start: String = "09:00",
    minutes: Long = 60,
    reminders: Set<ReminderOffset> = emptySet(),
    projectId: ProjectId? = null,
): Activity =
    Activity(
        id = ActivityId(id),
        title = title,
        schedule = Schedule(rule = rule, startDate = startDate, endDate = endDate),
        timeBox = TimeBox(start = LocalTime.parse(start), duration = Duration.ofMinutes(minutes)),
        reminders = reminders,
        projectId = projectId,
    )

/** A one-off task of project [projectId] on [date]. */
fun task(
    id: Long,
    projectId: Long,
    date: LocalDate = MONDAY,
    start: String = "10:00",
): Activity =
    activity(
        id = id,
        title = "Task $id",
        rule = RecurrenceRule.Once,
        startDate = date,
        start = start,
        projectId = ProjectId(projectId),
    )

fun project(
    id: Long = 1,
    name: String = "Project $id",
    color: ActivityColor = ActivityColor.ORANGE,
    startDate: LocalDate = MONDAY,
    endDate: LocalDate = MONDAY.plusDays(13),
): Project = Project(ProjectId(id), name, color, startDate, endDate)

fun at(
    date: LocalDate,
    time: String,
    zone: ZoneId = BOGOTA,
): ZonedDateTime = ZonedDateTime.of(date, LocalTime.parse(time), zone)
