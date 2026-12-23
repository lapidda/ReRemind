package io.github.lapidda.reremind.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RoastsTest {
    private val todos = (1L..3L).map { Todo(it, "Müll $it", LocalDateTime.of(2027, 1, 4, 18, 0)) }

    @Test fun `placeholders are always filled`() {
        for (severity in 0..20) for (overdue in listOf(todos.take(1), todos)) repeat(50) {
            assertFalse(Roasts.pick(overdue, severity, emptyList()).text.contains('{'))
        }
    }

    @Test fun `tone follows severity`() {
        assertTrue(Roasts.pick(todos.take(1), 0, emptyList()).template in Roasts.single.first())
        assertTrue(Roasts.pick(todos, 99, emptyList()).template in Roasts.multiple.last())
    }

    @Test fun `does not repeat itself right away`() {
        var recent = emptyList<String>()
        repeat(100) {
            val roast = Roasts.pick(todos.take(1), 9, recent)
            assertFalse(roast.template in recent)
            recent = Roasts.remember(recent, roast)
        }
    }
}
