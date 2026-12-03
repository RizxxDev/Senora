package com.sonara.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.sonara.music.MainActivity
import com.sonara.music.R
import com.sonara.music.playback.SonaraPlaybackService
import java.io.File

class SonaraWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, null, null, null, false))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action in setOf(ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREV)) {
            val serviceIntent = Intent(context, SonaraPlaybackService::class.java).apply {
                this.action = action
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(serviceIntent) }
                    .onFailure { runCatching { context.startService(serviceIntent) } }
            } else {
                runCatching { context.startService(serviceIntent) }
            }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.sonara.music.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.sonara.music.widget.ACTION_NEXT"
        const val ACTION_PREV = "com.sonara.music.widget.ACTION_PREV"

        fun updateAllWidgets(
            context: Context,
            title: String?,
            artist: String?,
            artworkUri: String?,
            isPlaying: Boolean
        ) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, SonaraWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val views = buildRemoteViews(context, title, artist, artworkUri, isPlaying)
                mgr.updateAppWidget(ids, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String?,
            artist: String?,
            artworkUri: String?,
            isPlaying: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_sonara)
            views.setTextViewText(R.id.widget_title, title?.ifBlank { null } ?: "Sonara")
            views.setTextViewText(
                R.id.widget_subtitle,
                artist?.ifBlank { null } ?: "Ketuk untuk membuka pemutar"
            )
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )

            val bitmap = decodeLocalArtwork(context, artworkUri)
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_artwork, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher_round)
            }

            val openAppIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

            views.setOnClickPendingIntent(R.id.widget_prev, broadcastActionPendingIntent(context, ACTION_PREV, 101))
            views.setOnClickPendingIntent(R.id.widget_play_pause, broadcastActionPendingIntent(context, ACTION_PLAY_PAUSE, 102))
            views.setOnClickPendingIntent(R.id.widget_next, broadcastActionPendingIntent(context, ACTION_NEXT, 103))

            return views
        }

        private fun broadcastActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, SonaraWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        private fun decodeLocalArtwork(context: Context, uriStr: String?): Bitmap? {
            if (uriStr.isNullOrBlank()) return null
            return runCatching {
                val uri = Uri.parse(uriStr)
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                when (uri.scheme) {
                    "file" -> uri.path?.let { BitmapFactory.decodeFile(File(it).absolutePath, opts) }
                    "content" -> context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                    else -> null
                }
            }.getOrNull()
        }
    }
}
