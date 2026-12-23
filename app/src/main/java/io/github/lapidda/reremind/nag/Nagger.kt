package io.github.lapidda.reremind.nag

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.Store
import io.github.lapidda.reremind.core.Alert
import io.github.lapidda.reremind.core.AppState
import io.github.lapidda.reremind.core.FreeTime
import io.github.lapidda.reremind.core.NagPlanner
import io.github.lapidda.reremind.core.Roasts
import io.github.lapidda.reremind.core.Settings
import io.github.lapidda.reremind.core.Sound
import io.github.lapidda.reremind.core.Todo
import java.time.LocalDateTime
import java.time.ZoneId

/** Every change goes through here, so the next alarm and the visible notification always match the TODOs. */
class Nagger(
    private val context: Context,
    private val store: Store,
    private val notifier: Notifier,
    private val speech: Speech,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    @Synchronized
    fun add(title: String, deadline: LocalDateTime) = change { state, _ ->
        val id = (state.todos.maxOfOrNull { it.id } ?: 0) + 1
        state.copy(todos = state.todos + Todo(id, title, deadline))
    }

    @Synchronized
    fun complete(id: Long) {
        change { state, now -> state.mapTodo(id) { it.copy(doneAt = it.doneAt ?: now) } }
        refreshNotification()
    }

    @Synchronized
    fun reopen(id: Long) = change { state, _ -> state.mapTodo(id) { it.copy(doneAt = null) } }

    @Synchronized
    fun delete(id: Long) {
        change { state, _ -> state.copy(todos = state.todos.filter { it.id != id }) }
        refreshNotification()
    }

    @Synchronized
    fun saveSettings(settings: Settings) = change { state, _ -> state.copy(settings = settings, onboarded = true) }

    /** "Noch nicht": the notification goes away, but it comes back later today. */
    @Synchronized
    fun notYet() {
        notifier.cancel()
        change { state, now ->
            val open = state.todos.filter { it.doneAt == null }
            // Tapping an old notification twice must not move a follow-up that is already planned.
            val followUp = state.nag.followUpAt?.takeIf { it > now }
                ?: NagPlanner(state.settings).followUp(open, state.nag, now)
            state.copy(nag = state.nag.copy(followUpAt = followUp))
        }
    }

    @Synchronized
    fun reschedule() = change { state, _ -> state }

    suspend fun onAlarm() {
        val roast = nextRoast() ?: return
        val alert = store.state.value.settings.alert
        // Takes a moment, so it must not hold the lock.
        val spoken = alert.sound == Sound.SPEECH && speech.prepare(roast)
        show(roast, if (spoken) alert else alert.withoutSpeech())
    }

    /** Lets the user hear settings that are not saved yet. */
    suspend fun tryOut(alert: Alert) {
        val wantsSpeech = alert.sound == Sound.SPEECH
        val sample = context.getString(R.string.try_text)
        val spoken = wantsSpeech && speech.prepare(sample)
        val text = if (wantsSpeech && !spoken) context.getString(R.string.no_voice) else sample
        notifier.showSample(text, if (spoken) alert else alert.withoutSpeech(), speech.uri)
    }

    /** Ends the sound but keeps the notification. */
    @Synchronized
    fun quiet() = notifier.quiet()

    @Synchronized
    private fun show(roast: String, alert: Alert) {
        val now = LocalDateTime.now()
        val state = store.state.value
        // The user may have checked the last one in the meantime.
        val overdue = state.overdue(now).ifEmpty { return }
        notifier.show(overdue, roast, alert, speech.uri)
        // Some ringtones loop forever, so a chosen one needs an end as well. No sound may reach into work or sleep.
        if (alert.insistent || alert.tone != null) {
            val end = now.plusSeconds(if (alert.insistent) INSISTENT_SECONDS else TONE_SECONDS)
            setAlarm(minOf(end, FreeTime(state.settings).freeUntil(now) ?: now), NagReceiver.quiet(context))
        }
    }

    /** Records the notification that is due now and returns its text, or null if none is due. */
    @Synchronized
    private fun nextRoast(): String? {
        var text: String? = null
        val now = LocalDateTime.now()
        val state = store.state.value
        val due = state.nag.nextAt
        val overdue = state.overdue(now)
        // A delayed alarm can arrive during work or sleep. Then only plan again.
        if (due != null && due <= now && overdue.isNotEmpty() && FreeTime(state.settings).isFree(now)) {
            val planner = NagPlanner(state.settings)
            val roast = Roasts.pick(overdue, planner.severity(overdue, now), state.nag.recentRoasts)
            text = roast.text
            store.update { s ->
                s.copy(
                    todos = s.todos.map { if (it.isOverdue(now)) it.copy(naggedAt = it.naggedAt ?: now) else it },
                    nag = planner.recordFired(s.nag, now)
                        .copy(recentRoasts = Roasts.remember(s.nag.recentRoasts, roast)),
                )
            }
        }
        reschedule()
        return text
    }

    private fun change(edit: (AppState, LocalDateTime) -> AppState) {
        val now = LocalDateTime.now()
        val next = store.update { old ->
            val new = edit(old, now)
            new.copy(nag = new.nag.copy(nextAt = NagPlanner(new.settings).next(new.todos, new.nag, now)))
        }.nag.nextAt
        if (next == null) alarms.cancel(NagReceiver.alarm(context)) else setAlarm(next, NagReceiver.alarm(context))
    }

    private fun setAlarm(at: LocalDateTime, intent: PendingIntent) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        if (exact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        }
    }

    /** After a TODO is checked, a visible notification keeps only what is left, without a new sound. */
    private fun refreshNotification() {
        if (!notifier.isShowing()) return
        val overdue = store.state.value.overdue(LocalDateTime.now())
        if (overdue.isEmpty()) notifier.cancel()
        else notifier.showQuietly(overdue, context.getString(R.string.notification_progress))
    }

    private fun AppState.overdue(now: LocalDateTime) = todos.filter { it.isOverdue(now) }.sortedBy { it.deadline }

    private fun AppState.mapTodo(id: Long, edit: (Todo) -> Todo) =
        copy(todos = todos.map { if (it.id == id) edit(it) else it })

    private fun Alert.withoutSpeech() = if (sound == Sound.SPEECH) copy(sound = Sound.TONE) else this

    private companion object {
        const val INSISTENT_SECONDS = 60L
        const val TONE_SECONDS = 30L
    }
}
