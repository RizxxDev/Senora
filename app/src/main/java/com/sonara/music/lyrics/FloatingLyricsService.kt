package com.sonara.music.lyrics

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.sonara.music.data.local.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FloatingLyricSnapshot(
    val title: String = "",
    val lineText: String = "",
    val romanizedText: String? = null,
    val isPlaying: Boolean = false
)

object FloatingLyricsBus {
    private val _snapshot = MutableStateFlow(FloatingLyricSnapshot())
    val snapshot: StateFlow<FloatingLyricSnapshot> = _snapshot.asStateFlow()

    fun update(snapshot: FloatingLyricSnapshot) {
        _snapshot.value = snapshot
    }
}

@AndroidEntryPoint
class FloatingLyricsService : Service() {

    @Inject lateinit var settingsRepository: SettingsRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null
    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var primaryText: TextView? = null
    private var subText: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(34, 20, 26, 20)
            background = GradientDrawable().apply {
                setColor(Color.argb(215, 16, 16, 24))
                cornerRadius = 48f
                setStroke(2, Color.argb(60, 255, 255, 255))
            }
        }

        val maxTextPx = (resources.displayMetrics.widthPixels - 220).coerceAtLeast(320)
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val mainTv = TextView(this).apply {
            text = "Sonara Lirik"
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 2
            maxWidth = maxTextPx
        }
        val romajiTv = TextView(this).apply {
            setTextColor(Color.rgb(245, 208, 254))
            textSize = 11.5f
            visibility = View.GONE
            maxLines = 1
            maxWidth = maxTextPx
        }
        textCol.addView(mainTv)
        textCol.addView(romajiTv)

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.argb(200, 255, 255, 255))
            textSize = 14f
            setPadding(24, 4, 8, 4)
            setOnClickListener {
                scope.launch {
                    settingsRepository.setFloatingLyricsEnabled(false)
                    stopSelf()
                }
            }
        }

        container.addView(textCol)
        container.addView(closeBtn)

        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchStartX).toInt()
                    params.y = startY + (event.rawY - touchStartY).toInt()
                    runCatching { windowManager?.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }

        rootView = container
        primaryText = mainTv
        subText = romajiTv
        runCatching { windowManager?.addView(container, params) }
            .onFailure { stopSelf() }

        collectJob = scope.launch {
            FloatingLyricsBus.snapshot.collectLatest { snap ->
                mainTv.text = snap.lineText.ifBlank { snap.title.ifBlank { "Sonara Lirik" } }
                if (!snap.romanizedText.isNullOrBlank()) {
                    romajiTv.text = snap.romanizedText
                    romajiTv.visibility = View.VISIBLE
                } else {
                    romajiTv.visibility = View.GONE
                }
            }
        }
    }

    override fun onDestroy() {
        collectJob?.cancel()
        rootView?.let { v -> runCatching { windowManager?.removeView(v) } }
        rootView = null
        scope.cancel()
        super.onDestroy()
    }
}
