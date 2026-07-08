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
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.tafu.macrorifyclone.R
import com.tafu.macrorifyclone.engine.MacroPlayer
import com.tafu.macrorifyclone.engine.PlayerState
import com.tafu.macrorifyclone.model.Macro

/**
 * Phase 4: ปุ่มลอยเหนือแอปอื่น ควบคุม play/pause/stop
 * ต้องได้รับ permission SYSTEM_ALERT_WINDOW (Settings.canDrawOverlays) ก่อนเรียก start
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: android.view.View? = null
    private val player = MacroPlayer()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundWithNotification()
        showOverlay()
    }

    private fun startForegroundWithNotification() {
        val channelId = "macro_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Macro Overlay", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Macrorify Clone กำลังทำงาน")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
        startForeground(1, notification)
    }

    private fun showOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_control, null)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_SYSTEM_ALERT

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 200
        }

        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayPlay)?.setOnClickListener {
            // Phase 1 MVP: เล่น macro ตัวอย่างเพื่อทดสอบ pipeline ทั้งชุด
            // Phase 5+ ค่อยเปลี่ยนเป็นเลือก macro จากรายการที่ผู้ใช้บันทึกไว้
            if (player.state == PlayerState.PAUSED) {
                player.resume()
            } else {
                try {
                    player.play(Macro.sample())
                } catch (e: IllegalStateException) {
                    android.widget.Toast.makeText(
                        this, "Accessibility Service ถูกปิด — เปิดใหม่ใน Settings ก่อน", android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayPause)?.setOnClickListener {
            player.pause()
        }
        overlayView?.findViewById<android.widget.Button>(R.id.btnOverlayStop)?.setOnClickListener {
            player.stop()
        }

        windowManager.addView(overlayView, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        player.stop()
        overlayView?.let { windowManager.removeView(it) }
    }
}
