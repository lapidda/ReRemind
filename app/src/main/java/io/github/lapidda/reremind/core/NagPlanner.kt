package io.github.lapidda.reremind.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/**
 * Decides when to annoy the user. All overdue TODOs share one notification and one daily budget,
 * and the most overdue TODO sets the pace.
 */
class NagPlanner(settings: Settings) {
    private val free = FreeTime(settings)

    /** Days since this TODO was first due for a notification; 0 on that first day. */
    fun daysOverdue(todo: Todo, day: LocalDate): Int {
        val first = free.firstFreeFrom(todo.deadline) ?: return 0
        return ChronoUnit.DAYS.between(free.awakeDay(first), day).toInt()
    }

    fun severity(overdue: List<Todo>, now: LocalDateTime): Int =
        overdue.maxOfOrNull { daysOverdue(it, free.awakeDay(now)) }?.coerceAtLeast(0) ?: 0

    /** The next moment to notify, or null if there is nothing to nag about. */
    fun next(todos: List<Todo>, state: NagState, now: LocalDateTime): LocalDateTime? {
        val open = todos.filter { it.doneAt == null }
        if (open.isEmpty()) return null
        val today = free.awakeDay(now)
        // Covers the longest suggested deadline plus the search for free time after it.
        for (offset in 0L..60L) {
            val day = today.plusDays(offset)
            if (offset == 0L && firedOn(today, state) >= MAX_PER_DAY) continue
            planDay(day, open, state, now).minOrNull()?.let { return it }
        }
        return null
    }

    fun recordFired(state: NagState, now: LocalDateTime): NagState {
        val today = free.awakeDay(now)
        return state.copy(
            nextAt = null, lastFiredAt = now, day = today, firedToday = firedOn(today, state) + 1, followUpAt = null,
        )
    }

    /** "Noch nicht" promises another notification today, so plan one if the day has none left. */
    fun followUp(todos: List<Todo>, state: NagState, now: LocalDateTime): LocalDateTime? {
        val today = free.awakeDay(now)
        val next = next(todos, state.copy(followUpAt = null), now)
        if (next != null && free.awakeDay(next) == today) return null
        val wait = minOf(FOLLOW_UP_MINUTES, free.remainingMinutes(today, now) / 2)
        return if (wait < MIN_FOLLOW_UP_MINUTES) null else free.advance(today, now, wait)
    }

    private fun firedOn(day: LocalDate, state: NagState) = if (state.day == day) state.firedToday else 0

    /** Remaining notification times on an awake day. */
    private fun planDay(day: LocalDate, open: List<Todo>, state: NagState, now: LocalDateTime): List<LocalDateTime> {
        // Every TODO gets a notification right after its deadline, or as soon as the user is free.
        val firsts = open.filter { it.naggedAt == null }
            .mapNotNull { free.firstFreeFrom(maxOf(it.deadline, now)) }
            .filter { free.awakeDay(it) == day }

        val followUp = state.followUpAt
            ?.let { free.firstFreeFrom(maxOf(it, now)) }
            ?.takeIf { free.awakeDay(it) == day && free.awakeDay(state.followUpAt) == day }

        // Due but not shown yet, because the phone was off or something else triggered planning first.
        val missed = state.nextAt
            ?.takeIf { it <= now && free.awakeDay(it) == day && open.any { todo -> todo.isOverdue(now) } }
            ?.let { free.firstFreeFrom(now) }
            ?.takeIf { free.awakeDay(it) == day }

        val levels = open.map { daysOverdue(it, day) }
        val reserved = levels.count { it == 0 }
        val count = minOf(dailyCount(levels.max(), day), MAX_PER_DAY - reserved)
        return firsts + listOfNotNull(followUp, missed) + spread(day, count, state, now)
    }

    /** Spreads [count] notifications over the free time, slightly irregular so they stay unexpected. */
    private fun spread(day: LocalDate, count: Int, state: NagState, now: LocalDateTime): List<LocalDateTime> {
        val total = free.freeMinutes(day)
        if (count <= 0 || total == 0L) return emptyList()
        val step = total.toDouble() / count
        // A clock that was set back must not silence the app.
        val last = state.lastFiredAt?.takeIf { it <= now }
        val earliest = last?.plusMinutes(minOf(MIN_GAP_MINUTES, (step / 2).toLong()))
        val start = free.spans(day).first().start
        return (0 until count).mapNotNull { i ->
            val jitter = Random(day.toEpochDay() * 31 + i).nextDouble(-0.25, 0.25)
            free.advance(day, start, (step * (i + 0.5 + jitter)).toLong())
        }.filter { it > now && (earliest == null || it >= earliest) }
    }

    companion object {
        const val MAX_PER_DAY = 10
        private const val MIN_GAP_MINUTES = 20L
        private const val FOLLOW_UP_MINUTES = 120L
        private const val MIN_FOLLOW_UP_MINUTES = 15L

        /** Notifications per day. The one on day 0 is the notification right after the deadline. */
        fun dailyCount(daysOverdue: Int, day: LocalDate): Int = when {
            daysOverdue <= 0 -> 0
            daysOverdue == 1 -> 2 + (day.toEpochDay() and 1).toInt()
            daysOverdue == 2 -> 5
            daysOverdue == 3 -> 7
            daysOverdue == 4 -> 9
            else -> MAX_PER_DAY
        }
    }
}
