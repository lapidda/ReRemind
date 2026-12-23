package io.github.lapidda.reremind.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DeadlineSuggesterTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private val settings = Settings()
    private val suggester = DeadlineSuggester(settings)
    private val titles = listOf("Fenster putzen", "Müll rausbringen", "Steuererklärung", "Oma am Freitag besuchen", "Morgen Paket holen", "")

    @Test fun `always three to five distinct free deadlines in the future`() {
        val free = FreeTime(settings)
        for (hour in 0L until 24 * 7) for (title in titles) {
            val now = monday.atTime(0, 7).plusHours(hour)
            val result = suggester.suggest(title, now)
            assertTrue("$title at $now: $result", result.size in 3..5)
            assertEquals(result.size, result.map { it.at }.toSet().size)
            assertEquals(result.sortedBy { it.at }, result)
            result.forEach { assertTrue("$title at $now: $it", it.at > now && free.isFree(it.at)) }
        }
    }

    @Test fun `urgent things are due soon and big things later`() {
        val now = monday.atTime(16, 30)
        assertTrue(suggester.suggest("Müll rausbringen", now).first().at < now.plusHours(2))
        assertTrue(suggester.suggest("Steuererklärung", now).first().at > now.plusDays(2))
    }

    @Test fun `understands a day in the title`() {
        val now = monday.atTime(12, 0)
        assertTrue(suggester.suggest("Oma am Freitag besuchen", now).any { it.at.toLocalDate() == monday.plusDays(4) })
        assertTrue(suggester.suggest("Übermorgen Friseur", now).any { it.at.toLocalDate() == monday.plusDays(2) })
    }

    @Test fun `still offers three deadlines without any free time`() {
        val none = Settings(workDays = (1..7).toSet(), workStart = 6 * 60, workEnd = 22 * 60)
        assertEquals(3, DeadlineSuggester(none).suggest("x", monday.atTime(12, 0)).size)
    }
}
