package io.github.lapidda.reremind.core

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelTest {
    @Test fun `reads data saved by version 1_0_0`() {
        val state = Json.decodeFromString<AppState>(
            """{"todos":[{"id":1,"title":"Müll","deadline":"2026-12-23T20:00","naggedAt":"2026-12-23T20:00:00.24"}],
            "settings":{"awakeStart":420},"nag":{"nextAt":"2026-12-24T06:49","firedToday":1},"onboarded":true}""",
        )
        assertEquals("Müll", state.todos.single().title)
        assertEquals(420, state.settings.awakeStart)
        assertEquals(Alert(), state.settings.alert)
    }

    @Test fun `keeps alert settings`() {
        val settings = Settings(alert = Alert(Vibration.STRONG, Sound.SPEECH, "content://tone/1", insistent = true))
        assertEquals(settings, Json.decodeFromString<Settings>(Json.encodeToString(settings)))
    }
}
