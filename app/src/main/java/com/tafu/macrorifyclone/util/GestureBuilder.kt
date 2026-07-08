package com.tafu.macrorifyclone.util

import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import androidx.annotation.RequiresApi
import com.tafu.macrorifyclone.model.MacroAction

/**
 * แปลง MacroAction -> GestureDescription เพื่อยิงผ่าน AccessibilityService.dispatchGesture()
 * ข้อจำกัดของ Android: StrokeDescription รองรับสูงสุด 10 fingers ต่อ gesture เดียว (GestureDescription.getMaxStrokeCount())
 * และ path แต่ละเส้น interpolate เป็นเส้นตรงระหว่าง waypoint ตาม duration ที่กำหนด
 */
@RequiresApi(Build.VERSION_CODES.N)
object GestureBuilder {

    fun build(action: MacroAction): GestureDescription? {
        val builder = GestureDescription.Builder()

        when (action) {
            is MacroAction.Tap -> {
                val path = Path().apply { moveTo(action.x, action.y) }
                builder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            }

            is MacroAction.LongPress -> {
                val path = Path().apply { moveTo(action.x, action.y) }
                builder.addStroke(GestureDescription.StrokeDescription(path, 0, action.durationMs))
            }

            is MacroAction.DoubleTap -> {
                // dispatchGesture เดียวรองรับได้แค่ครั้งเดียวต่อ stroke ในตำแหน่งเดิม
                // ดับเบิลแตะจริงต้องยิง 2 gesture ติดกัน -> MacroPlayer เป็นคนจัดการ delay ระหว่างสอง Tap แทน
                val path = Path().apply { moveTo(action.x, action.y) }
                builder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            }

            is MacroAction.MultiFingerGesture -> {
                if (action.fingers.isEmpty() || action.fingers.size > GestureDescription.getMaxStrokeCount()) {
                    return null
                }
                action.fingers.forEach { points ->
                    if (points.isEmpty()) return@forEach
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { p -> lineTo(p.x, p.y) }
                    }
                    val duration = (points.last().timeOffsetMs).coerceAtLeast(1)
                    builder.addStroke(GestureDescription.StrokeDescription(path, 0, duration))
                }
            }

            is MacroAction.Wait -> return null // Wait ไม่ใช่ gesture, MacroPlayer จัดการด้วย delay() ตรงๆ
        }

        return builder.build()
    }
}
