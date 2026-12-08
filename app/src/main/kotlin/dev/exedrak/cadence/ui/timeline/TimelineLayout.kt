package dev.exedrak.cadence.ui.timeline

import dev.exedrak.cadence.core.domain.agenda.AgendaEntry
import java.time.LocalDate
import java.time.ZonedDateTime

/** Minutes in a wall-clock day; the timeline always shows 24 hours, even on a daylight-saving change. */
internal const val MINUTES_PER_DAY = 24 * 60

/** The shortest a block is drawn, so its title stays readable; layout reserves at least this much room for it. */
internal const val MIN_VISIBLE_MINUTES = 15

/**
 * Where one entry sits on a day's timeline.
 *
 * [startMinute] and [endMinute] are wall-clock minutes from midnight, clipped to the day. The entry takes
 * column [column] of [columnCount] equal columns, so blocks that overlap are drawn side by side.
 */
internal data class TimelineSlot(
    val entry: AgendaEntry,
    val startMinute: Int,
    val endMinute: Int,
    val column: Int,
    val columnCount: Int,
)

/**
 * Lays out the entries that touch [date]: each one clipped to that day and given a column.
 *
 * Overlapping blocks form a group; inside it every block takes the leftmost free column and the whole group shares
 * the same column count, so widths line up. Blocks that only touch end to start don't overlap. A block shorter
 * than [MIN_VISIBLE_MINUTES] is drawn that tall, so it claims that much room here too and is never covered.
 */
internal fun layoutDay(
    entries: List<AgendaEntry>,
    date: LocalDate,
): List<TimelineSlot> {
    val spans =
        entries
            .mapNotNull { entry ->
                val interval = entry.occurrence.interval
                val start = interval.start.minuteOf(date)
                val end = interval.end.minuteOf(date)
                Span(entry, start, end).takeIf { end > start }
            }.sortedWith(compareBy<Span> { it.start }.thenByDescending { it.end })

    fun Span.drawnEnd() = maxOf(end, start + MIN_VISIBLE_MINUTES)

    val slots = mutableListOf<TimelineSlot>()
    var group = mutableListOf<Placed>()
    var groupEnd = Int.MIN_VALUE

    fun closeGroup() {
        val columns = (group.maxOfOrNull { it.column } ?: -1) + 1
        group.mapTo(slots) { TimelineSlot(it.span.entry, it.span.start, it.span.end, it.column, columns) }
        group = mutableListOf()
    }

    spans.forEach { span ->
        if (span.start >= groupEnd) closeGroup()
        // The leftmost column whose last block has ended.
        val column =
            generateSequence(0) { it + 1 }.first { column ->
                group.none { it.column == column && it.span.drawnEnd() > span.start }
            }
        group += Placed(span, column)
        groupEnd = maxOf(groupEnd, span.drawnEnd())
    }
    closeGroup()
    return slots
}

/**
 * The wall-clock minute of this moment on [date]: 0 if it is on an earlier day, [MINUTES_PER_DAY] if later.
 * A block that ends at the next midnight therefore reaches the bottom of [date] and is empty on the next day.
 */
private fun ZonedDateTime.minuteOf(date: LocalDate): Int {
    val day = toLocalDate()
    return when {
        day.isBefore(date) -> 0
        day.isAfter(date) -> MINUTES_PER_DAY
        else -> hour * MINUTES_PER_HOUR + minute
    }
}

private const val MINUTES_PER_HOUR = 60

private data class Span(
    val entry: AgendaEntry,
    val start: Int,
    val end: Int,
)

private data class Placed(
    val span: Span,
    val column: Int,
)
