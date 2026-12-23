package io.github.lapidda.reremind.nag

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.Store
import io.github.lapidda.reremind.core.AppState
import io.github.lapidda.reremind.core.FreeTime
import io.github.lapidda.reremind.core.NagPlanner
import io.github.lapidda.reremind.core.Roasts
import io.github.lapidda.reremind.core.Settings
import io.github.lapidda.reremind.core.Todo
import java.time.LocalDateTime
import java.time.ZoneId

/** Every change goes through here, so the next alarm and the visible notification always match the TODOs. */
class Nagger(private val context: Context, private val store: Store, private val notifier: Notifier) {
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

    @Synchronized
    fun onAlarm() {
        val now = LocalDateTime.now()
        val state = store.state.value
        val due = state.nag.nextAt
        val overdue = state.overdue(now)
        // A delayed alarm can arrive during work or sleep. Then only plan again.
        if (due != null && due <= now && overdue.isNotEmpty() && FreeTime(state.settings).isFree(now)) {
            val planner = NagPlanner(state.settings)
            val roast = Roasts.pick(overdue, planner.severity(overdue, now), state.nag.recentRoasts)
            notifier.show(overdue, roast.text, alert = true)
            store.update { s ->
                s.copy(
                    todos = s.todos.map { if (it.isOverdue(now)) it.copy(naggedAt = it.naggedAt ?: now) else it },
                    nag = planner.recordFired(s.nag, now)
                        .copy(recentRoasts = Roasts.remember(s.nag.recentRoasts, roast)),
                )
            }
        }
        reschedule()
    }

    private fun change(edit: (AppState, LocalDateTime) -> AppState) {
        val now = LocalDateTime.now()
        val next = store.update { old ->
            val new = edit(old, now)
            new.copy(nag = new.nag.copy(nextAt = NagPlanner(new.settings).next(new.todos, new.nag, now)))
        }.nag.nextAt
        setAlarm(next)
    }

    private fun setAlarm(at: LocalDateTime?) {
        val intent = NagReceiver.alarm(context)
        if (at == null) return alarms.cancel(intent)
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
        else notifier.show(overdue, context.getString(R.string.notification_progress), alert = false)
    }

    private fun AppState.overdue(now: LocalDateTime) = todos.filter { it.isOverdue(now) }.sortedBy { it.deadline }

    private fun AppState.mapTodo(id: Long, edit: (Todo) -> Todo) =
        copy(todos = todos.map { if (it.id == id) edit(it) else it })
}
