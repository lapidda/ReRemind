package io.github.lapidda.reremind.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class FreeTimeTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private val saturday = LocalDate.of(2027, 1, 9)
    private val free = FreeTime(Settings())

    private fun at(day: LocalDate, h: Int, m: Int = 0): LocalDateTime = day.atTime(h, m)

    @Test fun `work splits a workday`() = assertEquals(
        listOf(Span(at(monday, 6), at(monday, 7)), Span(at(monday, 16), at(monday, 22))),
        free.spans(monday),
    )

    @Test fun `weekend is free all day`() =
        assertEquals(listOf(Span(at(saturday, 6), at(saturday, 22))), free.spans(saturday))

    @Test fun `borders belong to the following span`() {
        assertTrue(free.isFree(at(monday, 6)))
        assertFalse(free.isFree(at(monday, 7)))
        assertFalse(free.isFree(at(monday, 15, 59)))
        assertTrue(free.isFree(at(monday, 16)))
        assertFalse(free.isFree(at(monday, 22)))
        assertFalse(free.isFree(at(monday, 3)))
    }

    @Test fun `next free moment skips work and sleep`() {
        assertEquals(at(monday, 16), free.firstFreeFrom(at(monday, 10)))
        assertEquals(at(monday, 17, 5), free.firstFreeFrom(at(monday, 17, 5)))
        assertEquals(at(monday.plusDays(1), 6), free.firstFreeFrom(at(monday, 23)))
        assertEquals(at(monday, 6), free.firstFreeFrom(at(monday, 2)))
    }

    @Test fun `awake time past midnight belongs to the day before`() {
        val owl = FreeTime(Settings(awakeStart = 10 * 60, awakeEnd = 2 * 60, workEnabled = false))
        assertEquals(monday, owl.awakeDay(at(monday.plusDays(1), 1)))
        assertTrue(owl.isFree(at(monday.plusDays(1), 1)))
        assertFalse(owl.isFree(at(monday.plusDays(1), 3)))
    }

    @Test fun `night shift is blocked on both sides of midnight`() {
        val nurse = FreeTime(Settings(awakeStart = 14 * 60, awakeEnd = 8 * 60, workStart = 22 * 60, workEnd = 6 * 60))
        assertFalse(nurse.isFree(at(monday, 23)))
        assertFalse(nurse.isFree(at(monday.plusDays(1), 5)))
        assertTrue(nurse.isFree(at(monday.plusDays(1), 7)))
        assertTrue(nurse.isFree(at(monday, 15)))
    }

    @Test fun `knows when free time ends`() {
        assertEquals(at(monday, 7), free.freeUntil(at(monday, 6, 59)))
        assertEquals(at(monday, 22), free.freeUntil(at(monday, 16)))
        assertNull(free.freeUntil(at(monday, 12)))
    }

    @Test fun `no free time at all`() {
        val none = FreeTime(Settings(workDays = (1..7).toSet(), workStart = 6 * 60, workEnd = 22 * 60))
        assertNull(none.firstFreeFrom(at(monday, 10)))
        assertEquals(0, none.freeMinutes(monday))
    }
}
