package com.sonara.music

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonara.music.alarm.MusicAlarmScheduler
import com.sonara.music.ui.SonaraApp
import dagger.hilt.android.AndroidEntryPoint

data class PendingAlarmLaunch(
    val playlistId: String,
    val shuffle: Boolean,
    val nonce: Long = System.currentTimeMillis()
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingAlarm by mutableStateOf<PendingAlarmLaunch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAlarmIntent(intent)
        enableEdgeToEdge()
        setContent {
            SonaraApp(
                pendingAlarmLaunch = pendingAlarm,
                onAlarmLaunchConsumed = { pendingAlarm = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAlarmIntent(intent)
    }

    private fun handleAlarmIntent(intent: Intent?) {
        val playlistId = intent?.getStringExtra(MusicAlarmScheduler.EXTRA_ALARM_PLAYLIST_ID) ?: return
        val shuffle = intent.getBooleanExtra(MusicAlarmScheduler.EXTRA_ALARM_SHUFFLE, false)
        pendingAlarm = PendingAlarmLaunch(playlistId = playlistId, shuffle = shuffle)
        intent.removeExtra(MusicAlarmScheduler.EXTRA_ALARM_PLAYLIST_ID)
    }
}
