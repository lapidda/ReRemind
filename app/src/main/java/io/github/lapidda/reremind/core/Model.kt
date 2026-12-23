package io.github.lapidda.reremind.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.LocalDateTime

/** All times are wall-clock times: "18:00" stays 18:00 when the user changes time zone. */
@Serializable
data class Todo(
    val id: Long,
    val title: String,
    @Serializable(LocalDateTimeSerializer::class) val deadline: LocalDateTime,
    @Serializable(LocalDateTimeSerializer::class) val doneAt: LocalDateTime? = null,
    /** When this TODO first showed up in a notification. */
    @Serializable(LocalDateTimeSerializer::class) val naggedAt: LocalDateTime? = null,
) {
    fun isOverdue(now: LocalDateTime) = doneAt == null && deadline <= now
}

/** Times are minutes since midnight. An end at or before its start means "on the next day". */
@Serializable
data class Settings(
    val awakeStart: Int = 6 * 60,
    val awakeEnd: Int = 22 * 60,
    val workEnabled: Boolean = true,
    /** ISO day numbers, Monday = 1. */
    val workDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val workStart: Int = 7 * 60,
    val workEnd: Int = 16 * 60,
    val alert: Alert = Alert(),
)

/** How a notification gets attention. The defaults match version 1.0.0. */
@Serializable
data class Alert(
    val vibration: Vibration = Vibration.NORMAL,
    val sound: Sound = Sound.TONE,
    /** URI of the chosen ringtone, or null for the phone's default notification sound. */
    val tone: String? = null,
    /** Repeat sound and vibration until the user reacts. */
    val insistent: Boolean = false,
)

enum class Vibration { OFF, NORMAL, STRONG }

enum class Sound { NONE, TONE, SPEECH }

@Serializable
data class NagState(
    /** When the next notification is due. */
    @Serializable(LocalDateTimeSerializer::class) val nextAt: LocalDateTime? = null,
    @Serializable(LocalDateTimeSerializer::class) val lastFiredAt: LocalDateTime? = null,
    /** The awake day that [firedToday] counts for. */
    @Serializable(LocalDateSerializer::class) val day: LocalDate? = null,
    val firedToday: Int = 0,
    /** Extra notification requested by "Noch nicht" when the day had none left. */
    @Serializable(LocalDateTimeSerializer::class) val followUpAt: LocalDateTime? = null,
    val recentRoasts: List<String> = emptyList(),
)

@Serializable
data class AppState(
    val todos: List<Todo> = emptyList(),
    val settings: Settings = Settings(),
    val nag: NagState = NagState(),
    val onboarded: Boolean = false,
)

object LocalDateTimeSerializer : KSerializer<LocalDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime = LocalDateTime.parse(decoder.decodeString())
}

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}
