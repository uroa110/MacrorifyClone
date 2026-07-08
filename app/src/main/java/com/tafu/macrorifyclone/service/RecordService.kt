package com.tafu.macrorifyclone.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.tafu.macrorifyclone.model.Macro
import com.tafu.macrorifyclone.model.MacroAction
import com.tafu.macrorifyclone.store.MacroRepository
import com.tafu.macrorifyclone.util.GestureBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Phase 7: บันทึกการแตะด้วย pattern "capture-then-inject"
 * — overlay โปร่งใสเต็มจอรับ MotionEvent (Android ไม่ยอมให้ทั้งดักและ pass-through พร้อมกัน)
 * — เมื่อยกนิ้ว (ACTION_UP) จะ inject gesture ที่บันทึกไว้ผ่าน AccessibilityService ไปยังแอปข้างใต้
 * — ระหว่าง inject จะ set overlay เป็น NOT_TOUCHABLE ชั่วคราว กัน gesture วนกลับมาโดน overlay เอง
 * ผลข้างเคียงที่เลี่ยงไม่ได้: แอปเป้าหมายจะได้รับ touch หลังยกนิ้วเล็กน้อย (delay จากการ inject)
 */
class RecordService : Service() {

    private lateinit var windowManager: WindowManager
    private var rootView: FrameLayout? = null
    private lateinit var params: WindowManager.LayoutParams
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // สถานะการบันทึก
    private val recorded = mutableListOf<MacroAction>()
    private val currentPaths = LinkedHashMap<Int, MutableList<MacroAction.TouchPoint>>()
    private var gestureStartUptime = 0L
    private var lastGestureEndUptime = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!ClickAccessibilityService.isRunning) {
            Toast.makeText(this, "เปิด Accessibility Service ก่อนบันทึก", Toast.LENGTH_LONG).show()
            stopSelf(); return
        }
        startFg()
        showRecordOverlay()
        Toast.makeText(this, "เริ่มบันทึก — แตะใช้งานแอปได้เลย กด ⏹ ด้านบนเมื่อเสร็จ", Toast.LENGTH_LONG).show()
    }

    private fun startFg() {
        val channelId = "record_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channelId, "Recording", NotificationManager.IMPORTANCE_LOW)
            )
        }
        startForeground(3, NotificationCompat.Builder(this, channelId)
            .setContentTitle("กำลังบันทึก macro")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true).build())
    }

    private fun showRecordOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_SYSTEM_ALERT

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        rootView = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(20, 255, 0, 0)) // แดงจางๆ บอกว่ากำลังอัด
            setOnTouchListener { v, ev ->
                if (ev.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                handleTouch(ev); true
            }

            val stopBtn = TextView(context).apply {
                text = "⏹ หยุดบันทึก"
                setTextColor(Color.WHITE)
                textSize = 16f
                setBackgroundColor(Color.argb(220, 200, 30, 30))
                setPadding(40, 24, 40, 24)
                setOnClickListener { finishRecording() }
            }
            addView(stopBtn, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply { topMargin = 60 })
        }
        windowManager.addView(rootView, params)
    }

    private fun handleTouch(ev: MotionEvent) {
        val now = SystemClock.uptimeMillis()
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                currentPaths.clear()
                gestureStartUptime = now
                val id = ev.getPointerId(0)
                currentPaths[id] = mutableListOf(MacroAction.TouchPoint(ev.getX(0), ev.getY(0), 0))
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = ev.actionIndex
                val id = ev.getPointerId(idx)
                currentPaths[id] = mutableListOf(
                    MacroAction.TouchPoint(ev.getX(idx), ev.getY(idx), now - gestureStartUptime)
                )
            }
            MotionEvent.ACTION_MOVE -> {
                for (idx in 0 until ev.pointerCount) {
                    val id = ev.getPointerId(idx)
                    currentPaths[id]?.add(
                        MacroAction.TouchPoint(ev.getX(idx), ev.getY(idx), now - gestureStartUptime)
                    )
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> finalizeGesture(now)
        }
    }

    private fun finalizeGesture(now: Long) {
        if (currentPaths.isEmpty()) return
        // การันตี duration ขั้นต่ำต่อ path — tap สั้นๆ ต้องมี duration พอให้ระบบรับรู้
        val fingers = currentPaths.values.map { path ->
            if (path.size == 1 || path.last().timeOffsetMs < 50) {
                path + MacroAction.TouchPoint(path.last().x, path.last().y,
                    maxOf(50, path.last().timeOffsetMs))
            } else path
        }
        val delayBefore = if (recorded.isEmpty()) 0
            else (gestureStartUptime - lastGestureEndUptime).coerceIn(0, 60_000)
        val action = MacroAction.MultiFingerGesture(fingers, delayBefore)
        recorded += action
        lastGestureEndUptime = now
        currentPaths.clear()

        // inject ไปแอปข้างใต้: ปิด touch ของ overlay ชั่วคราวกัน gesture วนกลับ
        scope.launch {
            setOverlayTouchable(false)
            try {
                GestureBuilder.build(action)?.let {
                    ClickAccessibilityService.instance?.dispatchGestureSuspend(it)
                }
            } finally {
                setOverlayTouchable(true)
            }
        }
    }

    private fun setOverlayTouchable(touchable: Boolean) {
        val v = rootView ?: return
        params.flags = if (touchable)
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        windowManager.updateViewLayout(v, params)
    }

    private fun finishRecording() {
        if (recorded.isEmpty()) {
            Toast.makeText(this, "ไม่มี gesture ที่บันทึก", Toast.LENGTH_SHORT).show()
        } else {
            val name = "recorded_${System.currentTimeMillis() / 1000}"
            MacroRepository.save(this, Macro(name = name, actions = recorded.toList(), loopCount = 1))
            Toast.makeText(this, "บันทึกแล้ว: $name (${recorded.size} gestures)", Toast.LENGTH_LONG).show()
        }
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        rootView?.let { runCatching { windowManager.removeView(it) } }
        super.onDestroy()
    }
}
