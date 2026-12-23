package io.github.lapidda.reremind.nag

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.github.lapidda.reremind.app

/** Receives our own alarm and the notification buttons. */
class NagReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ALARM -> context.app.nag(this) { onAlarm() }
            QUIET -> context.app.nag(this) { quiet() }
            NOT_YET -> context.app.nag(this) { notYet() }
            DONE -> {
                val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
                context.app.nag(this) { complete(id) }
            }
        }
    }

    companion object {
        private const val ALARM = "io.github.lapidda.reremind.ALARM"
        private const val QUIET = "io.github.lapidda.reremind.QUIET"
        private const val DONE = "io.github.lapidda.reremind.DONE"
        private const val NOT_YET = "io.github.lapidda.reremind.NOT_YET"

        fun alarm(context: Context) = pending(context, Intent(ALARM))
        fun quiet(context: Context) = pending(context, Intent(QUIET))
        fun notYet(context: Context) = pending(context, Intent(NOT_YET))

        /** The ID is part of the data, because extras alone would make all PendingIntents equal. */
        fun done(context: Context, id: Long) = pending(context, Intent(DONE, "reremind://todo/$id".toUri()))

        private fun pending(context: Context, intent: Intent): PendingIntent = PendingIntent.getBroadcast(
            context, 0, intent.setClass(context, NagReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Alarms are lost on reboot and wrong after a clock change, so plan again. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.app.nag(this) { reschedule() }
}
