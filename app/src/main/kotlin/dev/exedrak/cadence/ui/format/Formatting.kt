package dev.exedrak.cadence.ui.format

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.domain.model.Activity
import dev.exedrak.cadence.core.domain.model.RecurrenceRule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val MINUTES_PER_HOUR = 60

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** Formats times following the device's 12/24-hour setting. */
@Composable
fun rememberTimeFormatter(): DateTimeFormatter {
    val locale = currentLocale()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(locale, is24Hour) {
        DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)
    }
}

@Composable
fun rememberDateFormatter(): DateTimeFormatter {
    val locale = currentLocale()
    return remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
}

/** The seven weekdays, starting on the locale's first day of the week. */
@Composable
fun rememberOrderedWeekdays(): List<DayOfWeek> {
    val locale = currentLocale()
    return remember(locale) {
        val first = WeekFields.of(locale).firstDayOfWeek
        (0L until DayOfWeek.entries.size).map { first.plus(it) }
    }
}

fun DayOfWeek.shortName(locale: Locale): String = getDisplayName(TextStyle.SHORT, locale)

@Composable
@ReadOnlyComposable
fun durationText(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> stringResource(R.string.duration_minutes, rest)
        rest == 0 -> stringResource(R.string.duration_hours, hours)
        else -> stringResource(R.string.duration_hours_minutes, hours, rest)
    }
}

@Composable
@ReadOnlyComposable
fun reminderText(minutesBefore: Int): String =
    if (minutesBefore == 0) {
        stringResource(R.string.reminder_at_start)
    } else {
        stringResource(R.string.reminder_before, durationText(minutesBefore))
    }

@Composable
fun intervalText(days: Int): String = pluralStringResource(R.plurals.every_n_days, days, days)

/** One-line description such as "Mon, Wed, Fri until Dec 31 · 07:00 – 07:45", or the date for a single day. */
@Composable
fun scheduleSummary(activity: Activity): String {
    val locale = currentLocale()
    val weekdays = rememberOrderedWeekdays()
    val dateFormatter = rememberDateFormatter()
    val schedule = activity.schedule
    val endDate = schedule.endDate
    val repeat =
        when (val r = schedule.rule) {
            RecurrenceRule.Once -> null
            RecurrenceRule.Daily -> stringResource(R.string.summary_daily)
            is RecurrenceRule.Weekly -> weekdays.filter { it in r.days }.joinToString { it.shortName(locale) }
            is RecurrenceRule.EveryNDays -> intervalText(r.interval)
        }
    val rule =
        when {
            repeat == null || endDate == schedule.startDate -> dateFormatter.format(schedule.startDate)
            endDate != null -> stringResource(R.string.summary_until, repeat, dateFormatter.format(endDate))
            else -> repeat
        }
    return stringResource(R.string.summary_separator, rule, timeRangeText(activity.timeBox.start, activity))
}

@Composable
private fun timeRangeText(
    start: LocalTime,
    activity: Activity,
): String {
    val formatter = rememberTimeFormatter()
    val end = start.plus(activity.timeBox.duration)
    return stringResource(R.string.summary_time_range, formatter.format(start), formatter.format(end))
}

/** Formats a date with a localized pattern built from a [skeleton] such as `"EEEMMMd"`. */
@Composable
fun rememberSkeletonFormatter(skeleton: String): DateTimeFormatter {
    val locale = currentLocale()
    return remember(locale, skeleton) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
}

/** "Today", "Tomorrow", "Yesterday" or a short date such as "Wed, Dec 9". */
@Composable
fun relativeDayText(
    date: LocalDate,
    today: LocalDate,
): String {
    val formatter = rememberSkeletonFormatter("EEEMMMd")
    return when (date) {
        today -> stringResource(R.string.agenda_today)
        today.plusDays(1) -> stringResource(R.string.agenda_tomorrow)
        today.minusDays(1) -> stringResource(R.string.agenda_yesterday)
        else -> formatter.format(date)
    }
}

/** "Dec 7 – Dec 20", with years only when the range crosses one. */
@Composable
fun dateRangeText(
    start: LocalDate,
    end: LocalDate,
): String {
    val formatter = rememberSkeletonFormatter(if (start.year == end.year) "MMMd" else "yMMMd")
    return stringResource(R.string.week_range, formatter.format(start), formatter.format(end))
}
