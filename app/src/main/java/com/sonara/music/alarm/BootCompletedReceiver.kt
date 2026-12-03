package com.sonara.music.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sonara.music.data.local.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var alarmScheduler: MusicAlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val raw = settingsRepository.getSnapshot().alarmsJson
                val alarms = MusicAlarmCalculator.decodeList(raw)
                alarmScheduler.rescheduleAll(alarms)
            } finally {
                pending.finish()
            }
        }
    }
}
