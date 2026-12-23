package io.github.lapidda.reremind.nag

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.FileProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

/**
 * Turns a roast into a sound file that Android plays as the notification sound. Speaking directly would fail
 * silently in the background since Android 17, and it would ignore silent mode and Do Not Disturb.
 */
class Speech(private val context: Context) {
    private val file = File(context.filesDir, "speech/roast.wav")

    val uri: Uri get() = FileProvider.getUriForFile(context, "${context.packageName}.speech", file)

    /** Returns false if the phone has no German voice or takes too long. */
    suspend fun prepare(text: String): Boolean {
        file.parentFile?.mkdirs()
        val started = CompletableDeferred<Int>()
        val done = CompletableDeferred<Boolean>()
        val engine = TextToSpeech(context) { started.complete(it) }
        try {
            val ok = withTimeoutOrNull(TIMEOUT_MILLIS) {
                if (started.await() != TextToSpeech.SUCCESS) return@withTimeoutOrNull false
                if (engine.setLanguage(Locale.GERMAN) < TextToSpeech.LANG_AVAILABLE) return@withTimeoutOrNull false
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String) = Unit
                    override fun onDone(id: String) { done.complete(true) }
                    override fun onError(id: String, code: Int) { done.complete(false) }
                    @Deprecated("Still abstract in the base class")
                    override fun onError(id: String) { done.complete(false) }
                })
                engine.synthesizeToFile(text, Bundle(), file, "roast") == TextToSpeech.SUCCESS && done.await()
            }
            if (ok != true) return false
        } finally {
            engine.shutdown()
        }
        // The system UI plays notification sounds, and the file is private to this app.
        context.grantUriPermission("com.android.systemui", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return true
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
