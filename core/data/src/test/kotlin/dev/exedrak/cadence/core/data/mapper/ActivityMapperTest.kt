package dev.exedrak.cadence.core.data.mapper

import com.google.common.truth.Truth.assertThat
import dev.exedrak.cadence.core.data.local.ActivityWithReminders
import dev.exedrak.cadence.core.data.local.ReminderEntity
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.ActivityColor
import dev.exedrak.cadence.core.domain.model.ActivityId
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import dev.exedrak.cadence.core.domain.model.ReminderOffset
import dev.exedrak.cadence.core.domain.model.Schedule
import dev.exedrak.cadence.core.domain.model.TimeBox
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class ActivityMapperTest {
    @Test
    fun `every recurrence rule survives a round trip`() {
        val rules =
            listOf(
                RecurrenceRule.Daily,
                RecurrenceRule.Weekly(setOf(MONDAY, SUNDAY)),
                RecurrenceRule.EveryNDays(3),
            )

        rules.forEach { rule ->
            val activity = sampleActivity(rule)

            assertThat(activity.roundTrip()).isEqualTo(activity)
        }
    }

    @Test
    fun `optional end date and second precision survive a round trip`() {
        val activity =
            sampleActivity(RecurrenceRule.Daily).copy(
                schedule = Schedule(RecurrenceRule.Daily, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
                timeBox = TimeBox(LocalTime.of(6, 30, 15), Duration.ofSeconds(5_401)),
            )

        assertThat(activity.roundTrip()).isEqualTo(activity)
    }

    @Test
    fun `every color survives a round trip with a distinct stable code`() {
        ActivityColor.entries.forEach { color ->
            val activity = sampleActivity(RecurrenceRule.Daily).copy(color = color)

            assertThat(activity.roundTrip()).isEqualTo(activity)
        }
        assertThat(ActivityColor.entries.map(ColorCodes::codeOf).toSet()).hasSize(ActivityColor.entries.size)
        // Persisted values: changing one would break existing databases.
        assertThat(ColorCodes.codeOf(ActivityColor.TEAL)).isEqualTo("teal")
        assertThat(ColorCodes.codeOf(ActivityColor.GRAPHITE)).isEqualTo("graphite")
    }

    @Test
    fun `every weekday combination maps to a unique mask and back`() {
        val masks =
            (1 until (1 shl 7)).map { bits ->
                val days = bits.toWeekdays()
                assertThat(days.toWeekdaysMask()).isEqualTo(bits)
                days
            }

        assertThat(masks.toSet()).hasSize(127)
        assertThat(DayOfWeek.entries.toSet().toWeekdaysMask()).isEqualTo(0b111_1111)
    }

    @Test
    fun `an unknown rule type is reported as corrupt data`() {
        val row =
            ActivityWithReminders(
                sampleActivity(RecurrenceRule.Daily).toEntity().copy(ruleType = "yearly"),
                emptyList(),
            )

        assertThrows(CorruptDataException::class.java) { row.toDomain() }
    }

    @Test
    fun `values that break domain invariants are reported as corrupt data`() {
        val entity = sampleActivity(RecurrenceRule.Daily).toEntity()
        val corruptRows =
            listOf(
                entity.copy(title = ""),
                entity.copy(ruleType = RuleTypeCodes.WEEKLY, weekdaysMask = 0),
                entity.copy(ruleType = RuleTypeCodes.EVERY_N_DAYS, intervalDays = null),
                entity.copy(durationSeconds = 0),
                entity.copy(color = "chartreuse"),
            )

        corruptRows.forEach { row ->
            assertThrows(CorruptDataException::class.java) { ActivityWithReminders(row, emptyList()).toDomain() }
        }
    }

    private fun Activity.roundTrip(): Activity =
        ActivityWithReminders(
            activity = toEntity(),
            reminders = reminders.toOffsetSeconds().map { ReminderEntity(activityId = id.value, offsetSeconds = it) },
        ).toDomain()

    private fun sampleActivity(rule: RecurrenceRule) =
        Activity(
            id = ActivityId(42),
            title = "Deep work",
            schedule = Schedule(rule = rule, startDate = LocalDate.of(2026, 12, 7)),
            timeBox = TimeBox(start = LocalTime.of(9, 0), duration = Duration.ofMinutes(90)),
            reminders = setOf(ReminderOffset.AT_START, ReminderOffset.minutesBefore(10)),
        )
}
