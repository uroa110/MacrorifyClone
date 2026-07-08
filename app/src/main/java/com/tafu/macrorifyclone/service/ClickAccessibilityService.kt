package com.tafu.macrorifyclone.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Phase 2: Core Accessibility Service
 * ต้องเปิดจากผู้ใช้เองใน Settings > Accessibility (ระบบไม่อนุญาตให้แอปเปิดเองด้วยเหตุผลด้านความปลอดภัย)
 * เมื่อเปิดแล้ว instance นี้จะ live ตลอดจนกว่าผู้ใช้จะปิด service เอง — MacroPlayer/OverlayService
 * เข้าถึง instance ผ่าน companion object เพื่อสั่ง dispatchGesture
 */
class ClickAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "ClickA11yService"
        var instance: ClickAccessibilityService? = null
            private set

        val isRunning: Boolean
            get() = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "Accessibility service connected")
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility service interrupted")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Phase 2 ไม่ต้องใช้ event stream — เก็บไว้เป็น hook สำหรับ Phase 7 (record mode)
        // ที่จะฟัง TYPE_TOUCH_INTERACTION_* เพื่อ capture ตำแหน่งที่ผู้ใช้แตะจริง
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    /**
     * ห่อ dispatchGesture (callback-based) เป็น suspend function เพื่อให้ MacroPlayer
     * เขียน sequential logic แบบ await ทีละ action ได้โดยไม่ block thread
     */
    suspend fun dispatchGestureSuspend(gesture: GestureDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            val callback = object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            }
            val dispatched = dispatchGesture(gesture, callback, null)
            if (!dispatched) {
                Log.w(TAG, "dispatchGesture rejected by system (อาจมี gesture อื่นค้างอยู่)")
                if (cont.isActive) cont.resume(false)
            }
        }
}
