package io.github.lapidda.reremind.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class Span(val start: LocalDateTime, val end: LocalDateTime) {
    val minutes: Long get() = ChronoUnit.MINUTES.between(start, end)
    operator fun contains(t: LocalDateTime) = t >= start && t < end
}

/** Answers when the user is awake and not working. */
class FreeTime(private val settings: Settings) {

    /** The day a moment belongs to. It begins when the user wakes up, not at midnight. */
    fun awakeDay(t: LocalDateTime): LocalDate =
        if (t.hour * 60 + t.minute >= settings.awakeStart) t.toLocalDate() else t.toLocalDate().minusDays(1)

    /** Free spans of an awake day, in order. */
    fun spans(day: LocalDate): List<Span> {
        var free = listOf(span(day, settings.awakeStart, settings.awakeEnd))
        if (settings.workEnabled) {
            // Night shifts and late bedtimes cross midnight, so the neighbouring days matter too.
            for (workDay in listOf(day.minusDays(1), day, day.plusDays(1))) {
                if (workDay.dayOfWeek.value !in settings.workDays) continue
                val work = span(workDay, settings.workStart, settings.workEnd)
                free = free.flatMap { it - work }
            }
        }
        return free
    }

    fun isFree(t: LocalDateTime) = spans(awakeDay(t)).any { t in it }

    /** When the free span around [t] ends, or null if [t] is not free. */
    fun freeUntil(t: LocalDateTime): LocalDateTime? = spans(awakeDay(t)).firstOrNull { t in it }?.end

    fun freeMinutes(day: LocalDate) = spans(day).sumOf { it.minutes }

    /** The given moment if it is free, else the start of the next free span. Null if there is no free time at all. */
    fun firstFreeFrom(t: LocalDateTime): LocalDateTime? {
        val day = awakeDay(t)
        for (offset in 0L..14L) {
            for (span in spans(day.plusDays(offset))) {
                if (t < span.end) return maxOf(t, span.start)
            }
        }
        return null
    }

    /** The moment after [minutes] of free time have passed since [from], or null if the awake day ends before. */
    fun advance(day: LocalDate, from: LocalDateTime, minutes: Long): LocalDateTime? {
        var left = minutes
        for (span in spans(day)) {
            if (from >= span.end) continue
            val rest = Span(maxOf(from, span.start), span.end)
            if (left < rest.minutes) return rest.start.plusMinutes(left)
            left -= rest.minutes
        }
        return null
    }

    /** Free minutes of the awake day that are left after [from]. */
    fun remainingMinutes(day: LocalDate, from: LocalDateTime) =
        spans(day).filter { from < it.end }.sumOf { Span(maxOf(from, it.start), it.end).minutes }

    private fun span(day: LocalDate, start: Int, end: Int): Span {
        val endDay = if (end <= start) day.plusDays(1) else day
        return Span(at(day, start), at(endDay, end))
    }

    private fun at(day: LocalDate, minute: Int) = day.atStartOfDay().plusMinutes(minute.toLong())

    private operator fun Span.minus(other: Span): List<Span> =
        listOf(Span(start, minOf(end, other.start)), Span(maxOf(start, other.end), end))
            .filter { it.start < it.end }
            .let { if (other.end <= start || other.start >= end) listOf(this) else it }
}
