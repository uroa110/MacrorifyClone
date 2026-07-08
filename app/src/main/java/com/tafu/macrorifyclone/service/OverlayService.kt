package com.tafu.macrorifyclone.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tafu.macrorifyclone.R
import com.tafu.macrorifyclone.engine.PlayerHolder
import com.tafu.macrorifyclone.engine.PlayerState
import com.tafu.macrorifyclone.model.Macro
import com.tafu.macrorifyclone.store.MacroRepository
import com.tafu.macrorifyclone.ui.BitmapHolder
import com.tafu.macrorifyclone.ui.TemplateCropActivity

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: android.view.View? = null
    private val player get() = PlayerHolder.player

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundWithNotification()
        showOverlay()
    }

    private fun startForegroundWithNotification() {
        val channelId = "macro_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channelId, "Macro Overlay", NotificationManager.IMPORTANCE_LOW)
            )
        }
        startForeground(1, NotificationCompat.Builder(this, channelId)
            .setContentTitle("Macrorify Clone กำลังทำงาน")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true).build())
    }

    private fun showOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_control, null)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_SYSTEM_ALERT

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = 200 }

        // ลากย้ายแถบได้ด้วยปุ่ม ⠿
        overlayView?.findViewById<android.view.View>(R.id.btnOverlayDrag)?.setOnTouchListener(
            object : android.view.View.OnTouchListener {
                var dx = 0f; var dy = 0f
                override fun onTouch(v: android.view.View, ev: MotionEvent): Boolean {
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> { dx = ev.rawX - params.x; dy = ev.rawY - params.y }
                        MotionEvent.ACTION_MOVE -> {
                            params.x = (ev.rawX - dx).toInt()
                            params.y = (ev.rawY - dy).toInt()
                            windowManager.updateViewLayout(overlayView, params)
                        }
                        MotionEvent.ACTION_UP -> v.performClick()
                    }
                    return true
                }
            })

        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayPlay)?.setOnClickListener {
            if (player.state == PlayerState.PAUSED) { player.resume(); return@setOnClickListener }
            val active = MacroRepository.getActive(this)
            val macro = active?.let { MacroRepository.load(this, it) } ?: Macro.sample()
            try {
                player.play(this, macro)
                Toast.makeText(this, "เล่น: ${macro.name}", Toast.LENGTH_SHORT).show()
            } catch (e: IllegalStateException) {
                Toast.makeText(this, "Accessibility Service ถูกปิด — เปิดใหม่ใน Settings ก่อน",
                    Toast.LENGTH_LONG).show()
            }
        }
        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayPause)?.setOnClickListener {
            player.pause()
        }
        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayStop)?.setOnClickListener {
            player.stop()
        }
        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayRecord)?.setOnClickListener {
            ContextCompat.startForegroundService(this, Intent(this, RecordService::class.java))
        }
        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayCapture)?.setOnClickListener {
            val frame = ScreenCaptureService.grabFrame()
            if (frame == null) {
                Toast.makeText(this, "เปิด Screen Capture จากหน้าแอปหลักก่อน", Toast.LENGTH_LONG).show()
            } else {
                BitmapHolder.bitmap = frame.copy(frame.config ?: android.graphics.Bitmap.Config.ARGB_8888, false)
                startActivity(Intent(this, TemplateCropActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }

        windowManager.addView(overlayView, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        player.stop()
        overlayView?.let { runCatching { windowManager.removeView(it) } }
    }
}
