package com.sonara.music.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sonara.music.MainActivity
import com.sonara.music.R

class MusicAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getStringExtra(MusicAlarmScheduler.EXTRA_ALARM_ID) ?: return
        val playlistId = intent.getStringExtra(MusicAlarmScheduler.EXTRA_ALARM_PLAYLIST_ID) ?: return
        val playlistName = intent.getStringExtra(MusicAlarmScheduler.EXTRA_ALARM_PLAYLIST_NAME) ?: "Playlist"
        val shuffle = intent.getBooleanExtra(MusicAlarmScheduler.EXTRA_ALARM_SHUFFLE, false)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MusicAlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(MusicAlarmScheduler.EXTRA_ALARM_PLAYLIST_ID, playlistId)
            putExtra(MusicAlarmScheduler.EXTRA_ALARM_SHUFFLE, shuffle)
        }

        val pendingLaunch = PendingIntent.getActivity(
            context,
            alarmId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Alarm Musik Sonara",
                    NotificationManager.IMPORTANCE_HIGH
                )
                nm.createNotificationChannel(channel)
            }
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle("Alarm Musik Sonara")
                .setContentText("Memutar $playlistName")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingLaunch)
                .setFullScreenIntent(pendingLaunch, true)
                .build()
            runCatching { nm.notify(alarmId.hashCode(), notif) }
        }

        runCatching { context.startActivity(launchIntent) }
    }

    companion object {
        private const val CHANNEL_ID = "sonara_music_alarm"
    }
}
