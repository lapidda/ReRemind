package io.github.lapidda.reremind

import android.util.AtomicFile
import android.util.Log
import io.github.lapidda.reremind.core.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException

/** Keeps the whole app state in one JSON file. */
class Store(private val path: File) {
    private val file = AtomicFile(path)
    private val json = Json { ignoreUnknownKeys = true }
    private val current = MutableStateFlow(load())

    val state: StateFlow<AppState> = current.asStateFlow()

    @Synchronized
    fun update(change: (AppState) -> AppState): AppState {
        val new = change(current.value)
        if (new != current.value) {
            save(new)
            current.value = new
        }
        return new
    }

    private fun load(): AppState = try {
        json.decodeFromString(file.readFully().decodeToString())
    } catch (_: FileNotFoundException) {
        AppState()
    } catch (e: IllegalArgumentException) {
        // Keep the unreadable file so the TODOs in it are not lost for good.
        Log.e("ReRemind", "State file is damaged, starting fresh", e)
        path.copyTo(File(path.path + ".damaged"), overwrite = true)
        AppState()
    }

    private fun save(state: AppState) {
        val out = file.startWrite()
        try {
            out.write(json.encodeToString(state).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }
}
