package com.tafu.macrorifyclone.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * แทนทุก action ที่ macro รองรับใน Phase 1 (manual + record/replay)
 * Phase 3+ จะเพิ่ม ImageWait / TextWait โดยสืบทอดจาก sealed class นี้เช่นกัน
 */
sealed class MacroAction {

    abstract val delayBeforeMs: Long

    data class Tap(
        val x: Float,
        val y: Float,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class LongPress(
        val x: Float,
        val y: Float,
        val durationMs: Long = 600,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class DoubleTap(
        val x: Float,
        val y: Float,
        val intervalMs: Long = 100,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    /**
     * รองรับหลายนิ้ว: แต่ละ finger คือ path ของจุด (x,y) พร้อม timestamp สัมพัทธ์
     * ทำให้ swipe / drag-drop / pinch / zoom ใช้ class เดียวกันได้หมด
     */
    data class MultiFingerGesture(
        val fingers: List<List<TouchPoint>>, // สูงสุด 10 fingers ตาม limit ของ dispatchGesture
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class Wait(
        val durationMs: Long
    ) : MacroAction() {
        override val delayBeforeMs: Long = 0
    }

    data class TouchPoint(val x: Float, val y: Float, val timeOffsetMs: Long)

    fun toJson(): JSONObject {
        val o = JSONObject()
        when (this) {
            is Tap -> {
                o.put("type", "tap"); o.put("x", x); o.put("y", y)
            }
            is LongPress -> {
                o.put("type", "long_press"); o.put("x", x); o.put("y", y); o.put("duration", durationMs)
            }
            is DoubleTap -> {
                o.put("type", "double_tap"); o.put("x", x); o.put("y", y); o.put("interval", intervalMs)
            }
            is MultiFingerGesture -> {
                o.put("type", "multi_finger")
                val fingersArr = JSONArray()
                fingers.forEach { path ->
                    val pathArr = JSONArray()
                    path.forEach { p ->
                        val pObj = JSONObject()
                        pObj.put("x", p.x); pObj.put("y", p.y); pObj.put("t", p.timeOffsetMs)
                        pathArr.put(pObj)
                    }
                    fingersArr.put(pathArr)
                }
                o.put("fingers", fingersArr)
            }
            is Wait -> {
                o.put("type", "wait"); o.put("duration", durationMs)
            }
        }
        o.put("delay_before", delayBeforeMs)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): MacroAction {
            val delay = o.optLong("delay_before", 0)
            return when (o.getString("type")) {
                "tap" -> Tap(o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), delay)
                "long_press" -> LongPress(
                    o.getDouble("x").toFloat(), o.getDouble("y").toFloat(),
                    o.optLong("duration", 600), delay
                )
                "double_tap" -> DoubleTap(
                    o.getDouble("x").toFloat(), o.getDouble("y").toFloat(),
                    o.optLong("interval", 100), delay
                )
                "multi_finger" -> {
                    val fingersArr = o.getJSONArray("fingers")
                    val fingers = (0 until fingersArr.length()).map { i ->
                        val pathArr = fingersArr.getJSONArray(i)
                        (0 until pathArr.length()).map { j ->
                            val p = pathArr.getJSONObject(j)
                            TouchPoint(p.getDouble("x").toFloat(), p.getDouble("y").toFloat(), p.getLong("t"))
                        }
                    }
                    MultiFingerGesture(fingers, delay)
                }
                "wait" -> Wait(o.getLong("duration"))
                else -> throw IllegalArgumentException("Unknown action type: ${o.getString("type")}")
            }
        }
    }
}
