package com.sonara.music.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.sonara.music.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun schedule(alarm: MusicAlarm) {
        val mgr = alarmManager ?: return
        if (!alarm.enabled) {
            cancel(alarm.id)
            return
        }
        val triggerAt = MusicAlarmCalculator.computeNextTriggerMillis(alarm)
        val pending = buildReceiverIntent(alarm)

        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        try {
            mgr.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showIntent), pending)
        } catch (_: SecurityException) {
            try {
                mgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } catch (_: SecurityException) {
                mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }
    }

    fun cancel(alarmId: String) {
        val mgr = alarmManager ?: return
        val intent = Intent(context, MusicAlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        if (pending != null) {
            mgr.cancel(pending)
            pending.cancel()
        }
    }

    fun rescheduleAll(alarms: List<MusicAlarm>) {
        alarms.forEach { alarm ->
            if (alarm.enabled) schedule(alarm) else cancel(alarm.id)
        }
    }

    private fun buildReceiverIntent(alarm: MusicAlarm): PendingIntent {
        val intent = Intent(context, MusicAlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_ALARM_PLAYLIST_ID, alarm.playlistId)
            putExtra(EXTRA_ALARM_PLAYLIST_NAME, alarm.playlistName)
            putExtra(EXTRA_ALARM_SHUFFLE, alarm.shuffle)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.id.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        const val EXTRA_ALARM_ID = "sonara_alarm_id"
        const val EXTRA_ALARM_PLAYLIST_ID = "sonara_alarm_playlist_id"
        const val EXTRA_ALARM_PLAYLIST_NAME = "sonara_alarm_playlist_name"
        const val EXTRA_ALARM_SHUFFLE = "sonara_alarm_shuffle"
    }
}
