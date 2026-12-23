package io.github.lapidda.reremind

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.lapidda.reremind.ui.App
import io.github.lapidda.reremind.ui.ReRemindTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ReRemindTheme { App(app) } }
    }

    override fun onStart() {
        super.onStart()
        // Android drops alarms after a force stop, so opening the app always plans again.
        app.nag { reschedule() }
    }
}
