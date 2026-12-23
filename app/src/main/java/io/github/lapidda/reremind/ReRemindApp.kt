package io.github.lapidda.reremind

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import io.github.lapidda.reremind.nag.Nagger
import io.github.lapidda.reremind.nag.Notifier
import io.github.lapidda.reremind.nag.Speech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class ReRemindApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var store: Store
        private set
    private lateinit var nagger: Nagger

    override fun onCreate() {
        super.onCreate()
        store = Store(File(filesDir, "state.json"))
        nagger = Nagger(this, store, Notifier(this), Speech(this))
    }

    /** Runs [action] off the main thread. */
    fun nag(action: suspend Nagger.() -> Unit) {
        scope.launch { nagger.action() }
    }

    /** Like [nag], and keeps the process alive for [receiver] until the action is done. */
    fun nag(receiver: BroadcastReceiver, action: suspend Nagger.() -> Unit) {
        val pending = receiver.goAsync()
        scope.launch {
            try {
                nagger.action()
            } finally {
                pending.finish()
            }
        }
    }
}

val Context.app get() = applicationContext as ReRemindApp
