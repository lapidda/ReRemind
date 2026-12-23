package io.github.lapidda.reremind.nag

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.lapidda.reremind.MainActivity
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.core.Todo

/** Shows all overdue TODOs in a single notification. */
class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.channel_name))
                .setDescription(context.getString(R.string.channel_description))
                .setVibrationEnabled(true)
                .build(),
        )
    }

    fun isShowing() =
        context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == ID }

    fun cancel() = manager.cancel(ID)

    // Without the permission, notify() does nothing. The app shows a hint about it.
    @SuppressLint("MissingPermission")
    fun show(overdue: List<Todo>, roast: String, alert: Boolean) {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.brand))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setContentText(roast)
            .setSilent(!alert)

        if (overdue.size == 1) {
            val todo = overdue.single()
            builder.setContentTitle(todo.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(roast))
                .addAction(0, context.getString(R.string.action_done), NagReceiver.done(context, todo.id))
        } else {
            builder.setContentTitle(context.resources.getQuantityString(R.plurals.overdue_count, overdue.size, overdue.size))
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomBigContentView(list(overdue, roast))
        }
        builder.addAction(0, context.getString(R.string.action_not_yet), NagReceiver.notYet(context))
        manager.notify(ID, builder.build())
    }

    /** One row per TODO, each with its own done button. */
    private fun list(overdue: List<Todo>, roast: String): RemoteViews {
        val view = RemoteViews(context.packageName, R.layout.notification_list)
        view.setTextViewText(R.id.roast, roast)
        for (todo in overdue.take(MAX_ROWS)) {
            val row = RemoteViews(context.packageName, R.layout.notification_row)
            row.setTextViewText(R.id.title, todo.title)
            row.setOnClickPendingIntent(R.id.done, NagReceiver.done(context, todo.id))
            row.setContentDescription(R.id.done, context.getString(R.string.done_description, todo.title))
            view.addView(R.id.rows, row)
        }
        val hidden = overdue.size - MAX_ROWS
        view.setViewVisibility(R.id.more, if (hidden > 0) View.VISIBLE else View.GONE)
        if (hidden > 0) view.setTextViewText(R.id.more, context.getString(R.string.more, hidden))
        return view
    }

    private companion object {
        const val CHANNEL = "nag"
        const val ID = 1

        /** Android cuts expanded notifications off at about 256 dp. */
        const val MAX_ROWS = 3
    }
}
