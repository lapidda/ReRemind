package io.github.lapidda.reremind.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NagPlannerTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private val settings = Settings()
    private val free = FreeTime(settings)
    private val planner = NagPlanner(settings)

    private fun todo(id: Long, deadline: LocalDateTime) = Todo(id, "TODO $id", deadline)

    /** Plays the app forward and returns every notification time. */
    private fun simulate(
        todos: List<Todo>,
        from: LocalDateTime,
        days: Long,
        p: NagPlanner = planner,
        onFire: (LocalDateTime, List<Todo>, NagState) -> NagState = { _, _, s -> s },
    ): List<LocalDateTime> {
        var list = todos
        var state = NagState()
        var now = from
        val fired = mutableListOf<LocalDateTime>()
        while (true) {
            val next = p.next(list, state, now) ?: break
            assertTrue("time must move on: $next after $now", next >= now)
            if (next >= from.plusDays(days)) break
            now = next
            fired += now
            assertTrue("too many notifications", fired.size < 1000)
            list = list.map { if (it.isOverdue(now) && it.naggedAt == null) it.copy(naggedAt = now) else it }
            state = onFire(now, list, p.recordFired(state, now))
        }
        return fired
    }

    private fun List<LocalDateTime>.perDay() = groupingBy { free.awakeDay(it) }.eachCount()

    @Test fun `escalates from one to ten per day`() {
        val fired = simulate(listOf(todo(1, monday.atTime(18, 0))), monday.atTime(12, 0), 9).perDay()
        val counts = (0L..7L).map { fired[monday.plusDays(it)] }
        assertEquals(1, counts[0])
        assertTrue("${counts[1]}", counts[1] in 2..3)
        assertEquals(listOf(5, 7, 9, 10, 10, 10), counts.drop(2))
    }

    @Test fun `never notifies during work or sleep`() {
        val fired = simulate(listOf(todo(1, monday.atTime(10, 0)), todo(2, monday.atTime(23, 30))), monday.atTime(6, 0), 21)
        assertTrue(fired.size > 100)
        fired.forEach { assertTrue("$it", free.isFree(it)) }
    }

    @Test fun `first notification comes right after the deadline`() {
        assertEquals(monday.atTime(18, 0), planner.next(listOf(todo(1, monday.atTime(18, 0))), NagState(), monday.atTime(8, 0)))
        // Deadline during work: right after work.
        assertEquals(monday.atTime(16, 0), planner.next(listOf(todo(1, monday.atTime(10, 0))), NagState(), monday.atTime(8, 0)))
    }

    @Test fun `many overdue todos share ten notifications`() {
        val todos = (1L..20L).map { todo(it, monday.minusDays(it).atTime(18, 0)) }
        val perDay = simulate(todos, monday.atTime(6, 0), 5).perDay()
        assertTrue("$perDay", perDay.values.all { it <= 10 })
        assertEquals(10, perDay[monday.plusDays(1)])
    }

    @Test fun `a new deadline still gets its notification on a full day`() {
        val old = todo(1, monday.minusDays(10).atTime(18, 0)).copy(naggedAt = monday.minusDays(10).atTime(18, 0))
        val fresh = todo(2, monday.atTime(21, 55))
        val fired = simulate(listOf(old, fresh), monday.atTime(5, 0), 1)
        assertTrue("$fired", monday.atTime(21, 55) in fired)
        assertEquals(10, fired.perDay()[monday])
    }

    @Test fun `spreads over the whole free day`() {
        val saturday = LocalDate.of(2027, 1, 9)
        val fired = simulate(listOf(todo(1, monday.atTime(18, 0))), monday.atTime(12, 0), 7).filter { it.toLocalDate() == saturday }
        assertEquals(10, fired.size)
        assertTrue(fired.first() < saturday.atTime(8, 0))
        assertTrue(fired.last() > saturday.atTime(20, 0))
        for ((a, b) in fired.zipWithNext()) assertTrue("$a $b", b >= a.plusMinutes(20))
    }

    @Test fun `not yet brings another notification the same day`() {
        val todos = listOf(todo(1, monday.atTime(17, 0)).copy(naggedAt = monday.atTime(17, 0)))
        val state = planner.recordFired(NagState(), monday.atTime(17, 0))
        val now = monday.atTime(17, 10)
        val followUp = planner.followUp(todos, state, now)
        assertEquals(monday.atTime(19, 10), followUp)
        assertEquals(followUp, planner.next(todos, state.copy(followUpAt = followUp), now))
    }

    @Test fun `not yet adds nothing when more is planned today`() {
        val todos = listOf(todo(1, monday.minusDays(9).atTime(18, 0)).copy(naggedAt = monday.minusDays(9).atTime(18, 0)))
        val now = monday.atTime(16, 30)
        assertNull(planner.followUp(todos, planner.recordFired(NagState(), now), now))
    }

    @Test fun `not yet right before bedtime waits for tomorrow`() {
        val todos = listOf(todo(1, monday.atTime(21, 30)).copy(naggedAt = monday.atTime(21, 30)))
        val now = monday.atTime(21, 35)
        val state = planner.recordFired(NagState(), now)
        assertNull(planner.followUp(todos, state, now))
        assertEquals(monday.plusDays(1), planner.next(todos, state, now)?.toLocalDate())
    }

    @Test fun `always answering not yet stays within the daily limit`() {
        val fired = simulate(listOf(todo(1, monday.atTime(16, 0))), monday.atTime(12, 0), 14) { now, list, state ->
            state.copy(followUpAt = planner.followUp(list, state, now))
        }
        assertTrue(fired.perDay().values.all { it <= 10 })
        fired.forEach { assertTrue("$it", free.isFree(it)) }
    }

    @Test fun `phone that was off catches up at the next free moment`() {
        val overdue = listOf(todo(1, monday.atTime(18, 0)))
        val thursday = monday.plusDays(3)
        assertEquals(thursday.atTime(16, 0), planner.next(overdue, NagState(), thursday.atTime(9, 0)))
        assertEquals(thursday.atTime(17, 3), planner.next(overdue, NagState(), thursday.atTime(17, 3)))
    }

    @Test fun `a due notification that was not shown yet is not skipped`() {
        val first = monday.minusDays(2).atTime(18, 0)
        val todos = listOf(todo(1, first).copy(naggedAt = first))
        val due = planner.next(todos, NagState(), monday.atTime(16, 0))!!
        val late = due.plusMinutes(3)
        assertEquals(late, planner.next(todos, NagState(nextAt = due), late))
        // Once shown, or on another day, it is history.
        assertTrue(planner.next(todos, planner.recordFired(NagState(nextAt = due), late), late)!! > late)
        assertTrue(planner.next(todos, NagState(nextAt = due.minusDays(1)), late)!! > late)
    }

    @Test fun `clock set back does not silence the app`() {
        val todos = listOf(todo(1, monday.minusDays(9).atTime(18, 0)).copy(naggedAt = monday))
        val state = planner.recordFired(NagState(), monday.plusDays(30).atTime(18, 0))
        assertEquals(monday, planner.next(todos, state, monday.atTime(6, 0))?.toLocalDate())
    }

    private fun Todo.copy(naggedAt: LocalDate) = copy(naggedAt = naggedAt.atTime(6, 0))

    @Test fun `nothing open means silence`() {
        assertNull(planner.next(emptyList(), NagState(), monday.atTime(12, 0)))
        val done = todo(1, monday.atTime(10, 0)).copy(doneAt = monday.atTime(9, 0))
        assertNull(planner.next(listOf(done), NagState(), monday.atTime(12, 0)))
    }

    @Test fun `little free time still works`() {
        val busy = NagPlanner(Settings(workDays = (1..7).toSet(), workStart = 6 * 60, workEnd = 21 * 60 + 30))
        assertNotNull(busy.next(listOf(todo(1, monday.atTime(18, 0))), NagState(), monday.atTime(12, 0)))
        val none = NagPlanner(Settings(workDays = (1..7).toSet(), workStart = 6 * 60, workEnd = 22 * 60))
        assertNull(none.next(listOf(todo(1, monday.atTime(18, 0))), NagState(), monday.atTime(12, 0)))
    }
}
