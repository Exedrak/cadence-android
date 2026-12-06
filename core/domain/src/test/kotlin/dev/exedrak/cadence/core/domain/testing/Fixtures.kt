package dev.exedrak.cadence.core.domain.testing

import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityId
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
): Activity =
    Activity(
        id = ActivityId(id),
        title = title,
        schedule = Schedule(rule = rule, startDate = startDate, endDate = endDate),
        timeBox = TimeBox(start = LocalTime.parse(start), duration = Duration.ofMinutes(minutes)),
        reminders = reminders,
    )

fun at(
    date: LocalDate,
    time: String,
    zone: ZoneId = BOGOTA,
): ZonedDateTime = ZonedDateTime.of(date, LocalTime.parse(time), zone)
