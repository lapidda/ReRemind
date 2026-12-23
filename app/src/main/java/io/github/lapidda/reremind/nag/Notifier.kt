package io.github.lapidda.reremind.nag

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import io.github.lapidda.reremind.MainActivity
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.core.Alert
import io.github.lapidda.reremind.core.Sound
import io.github.lapidda.reremind.core.Todo
import io.github.lapidda.reremind.core.Vibration

/** Shows all overdue TODOs in a single notification. */
class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    fun isShowing() = active() != null

    private fun active() =
        context.getSystemService(NotificationManager::class.java).activeNotifications.find { it.id == ID }

    fun cancel() = manager.cancel(ID)

    fun show(overdue: List<Todo>, roast: String, alert: Alert, speech: Uri) {
        val used = post(ID, build(overdue, roast), alert, speech)
        // Remove channels of earlier settings. Doing this only now keeps the visible notification alive.
        manager.notificationChannelsCompat.map { it.id }.filter { it != used && it != QUIET_CHANNEL }
            .forEach(manager::deleteNotificationChannel)
    }

    /** Updates the text without a new alert, and ends one that is still sounding. */
    fun showQuietly(overdue: List<Todo>, roast: String) = notify(ID, build(overdue, roast).setChannelId(quietChannel()).build())

    /** Android keeps playing when a notification is only updated. Moving it to a channel without sound ends that. */
    fun quiet() {
        val current = active()?.notification ?: return
        notify(ID, Notification.Builder.recoverBuilder(context, current).setChannelId(quietChannel()).build().once())
    }

    fun showSample(text: String, alert: Alert, speech: Uri) {
        manager.cancel(SAMPLE_ID)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.brand))
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setTimeoutAfter(SAMPLE_MILLIS)
        post(SAMPLE_ID, builder, alert, speech)
    }

    /** Returns the ID of the channel it used. */
    private fun post(id: Int, builder: NotificationCompat.Builder, alert: Alert, speech: Uri): String {
        try {
            val channel = channel(alert, speech)
            notify(id, builder.setChannelId(channel).build().apply {
                if (alert.insistent) flags = flags or Notification.FLAG_INSISTENT
            })
            return channel
        } catch (e: SecurityException) {
            // The chosen ringtone is no longer readable, for example because its file was moved.
            if (alert.tone == null) throw e
            return post(id, builder, alert.copy(tone = null), speech)
        }
    }

    // Without the permission, notify() does nothing. The app shows a hint about it.
    @SuppressLint("MissingPermission")
    private fun notify(id: Int, notification: Notification) = manager.notify(id, notification)

    private fun Notification.once() = apply { flags = flags or Notification.FLAG_ONLY_ALERT_ONCE }

    /**
     * Android fixes sound and vibration when a channel is created, so every combination needs its own channel.
     */
    private fun channel(alert: Alert, speech: Uri): String {
        val key = listOf(alert.vibration, alert.sound, alert.tone.takeIf { alert.sound == Sound.TONE })
        // Version 1.0.0 used this ID with the default settings. Keeping it preserves changes made in Android.
        val id = if (key == listOf(Vibration.NORMAL, Sound.TONE, null)) CHANNEL else "$CHANNEL-${key.joinToString("-").hashCode()}"
        val builder = NotificationChannelCompat.Builder(id, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.channel_name))
            .setDescription(context.getString(R.string.channel_description))
        when (alert.vibration) {
            Vibration.OFF -> builder.setVibrationEnabled(false)
            Vibration.NORMAL -> builder.setVibrationEnabled(true)
            Vibration.STRONG -> builder.setVibrationPattern(STRONG_PATTERN)
        }
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
        when (alert.sound) {
            Sound.NONE -> builder.setSound(null, null)
            Sound.TONE -> alert.tone?.let { builder.setSound(it.toUri(), attributes.build()) }
            Sound.SPEECH -> builder.setSound(speech, attributes.setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        }
        manager.createNotificationChannel(builder.build())
        return id
    }

    private fun quietChannel(): String {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(QUIET_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.quiet_channel_name))
                .setSound(null, null)
                .build(),
        )
        return QUIET_CHANNEL
    }

    private fun build(overdue: List<Todo>, roast: String): NotificationCompat.Builder {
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
        return builder.addAction(0, context.getString(R.string.action_not_yet), NagReceiver.notYet(context))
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
        const val QUIET_CHANNEL = "quiet"
        const val ID = 1
        const val SAMPLE_ID = 2
        const val SAMPLE_MILLIS = 12_000L
        val STRONG_PATTERN = longArrayOf(0, 600, 200, 600, 200, 1000)

        /** Android cuts expanded notifications off at about 256 dp. */
        const val MAX_ROWS = 3
    }
}
