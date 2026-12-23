package io.github.lapidda.reremind.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class Suggestion(val label: String, val at: LocalDateTime)

/** Suggests 3 to 5 deadlines that all fall into the user's free time. Works offline, by keywords in the title. */
class DeadlineSuggester(settings: Settings) {
    private val free = FreeTime(settings)

    fun suggest(title: String, now: LocalDateTime): List<Suggestion> {
        val today = free.awakeDay(now)
        val text = title.lowercase(Locale.GERMAN)
        val words = text.split(Regex("[^\\p{L}]+")).toSet()

        val saturday = today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
        val pick = when {
            URGENT.any { it in text } -> listOf(inHours(1, now), inHours(3, now), late(today, today), late(today.plusDays(1), today))
            BIG.any { it in text } -> listOf(
                late(today.plusDays(3), today), midday(saturday, today), late(today.plusDays(7), today),
                late(today.plusDays(14), today), late(today.plusDays(30), today),
            )
            else -> listOf(
                inHours(3, now), late(today, today), late(today.plusDays(1), today),
                midday(saturday, today), late(today.plusDays(7), today),
            )
        }
        val named = namedDay(words, today)?.let { listOf(midday(it, today), late(it, today)) }.orEmpty()
        val padding = listOf(1L, 3L, 7L, 14L).map { late(today.plusDays(it), today) }

        val result = mutableListOf<Suggestion>()
        fun addAll(candidates: List<Suggestion?>, limit: Int) = candidates.filterNotNull().forEach { c ->
            val distinct = result.none { kotlin.math.abs(ChronoUnit.MINUTES.between(it.at, c.at)) < 60 }
            if (result.size < limit && distinct && c.at >= now.plusMinutes(30)) result += c
        }
        addAll(named + pick, MAX)
        addAll(padding, MIN)
        // Only reachable when the settings leave no free time at all.
        addAll(listOf(1L, 3L, 7L).map { Suggestion(dayLabel(today.plusDays(it), today), now.plusDays(it)) }, MIN)
        return result.sortedBy { it.at }
    }

    private fun inHours(hours: Long, now: LocalDateTime): Suggestion? {
        val at = roundUp(now.plusHours(hours))
        val label = if (hours == 1L) "In einer Stunde" else "In $hours Stunden"
        return Suggestion(label, at).takeIf { free.isFree(at) && free.awakeDay(at) == free.awakeDay(now) }
    }

    /** Two hours before the day's free time ends, so there is still time to get annoyed. */
    private fun late(day: LocalDate, today: LocalDate): Suggestion? {
        val span = free.spans(day).lastOrNull() ?: return null
        val at = maxOf(span.end.minusMinutes(120), span.start.plusMinutes(span.minutes / 2))
        return Suggestion(dayLabel(day, today), at)
    }

    private fun midday(day: LocalDate, today: LocalDate): Suggestion? {
        val at = free.firstFreeFrom(day.atTime(12, 0)) ?: return null
        return Suggestion(dayLabel(day, today), at).takeIf { free.awakeDay(at) == day }
    }

    private fun dayLabel(day: LocalDate, today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(today, day)) {
        0L -> "Heute noch"
        1L -> "Morgen"
        2L -> "Übermorgen"
        in 3L..6L -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.GERMAN)
        7L -> "In einer Woche"
        14L -> "In zwei Wochen"
        30L -> "In einem Monat"
        else -> "In $days Tagen"
    }

    private fun namedDay(words: Set<String>, today: LocalDate): LocalDate? = when {
        "heute" in words -> today
        "morgen" in words -> today.plusDays(1)
        "übermorgen" in words -> today.plusDays(2)
        else -> DayOfWeek.entries
            .firstOrNull { it.getDisplayName(TextStyle.FULL, Locale.GERMAN).lowercase(Locale.GERMAN) in words }
            ?.let { today.with(TemporalAdjusters.next(it)) }
    }

    private fun roundUp(t: LocalDateTime): LocalDateTime {
        val base = t.truncatedTo(ChronoUnit.MINUTES)
        return base.plusMinutes(((15 - base.minute % 15) % 15).toLong())
    }

    private companion object {
        const val MIN = 3
        const val MAX = 5
        val URGENT = listOf("dringend", "sofort", "schnell", "asap", "müll", "einkauf", "anruf", "zurückruf", "apotheke")
        val BIG = listOf(
            "steuer", "keller", "garage", "renovier", "umzug", "bewerbung", "streichen", "projekt",
            "lernen", "urlaub", "ausmisten", "versicherung", "dachboden",
        )
    }
}
