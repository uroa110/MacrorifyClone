package com.tafu.macrorifyclone.model

import org.json.JSONArray
import org.json.JSONObject

sealed class MacroAction {

    abstract val delayBeforeMs: Long

    data class Tap(val x: Float, val y: Float, override val delayBeforeMs: Long = 0) : MacroAction()

    data class LongPress(
        val x: Float, val y: Float, val durationMs: Long = 600,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class DoubleTap(
        val x: Float, val y: Float, val intervalMs: Long = 100,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class MultiFingerGesture(
        val fingers: List<List<TouchPoint>>,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class Wait(val durationMs: Long) : MacroAction() {
        override val delayBeforeMs: Long = 0
    }

    /** Phase 9: รอ template ปรากฏบนจอ แล้ว (option) แตะตรงกลาง match */
    data class ImageWait(
        val template: String,
        val timeoutMs: Long = 15000,
        val clickOnFound: Boolean = true,
        val minConfidence: Double = 0.8,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    /** Phase 10: รอข้อความปรากฏบนจอ (Latin เท่านั้น) แล้ว (option) แตะ */
    data class TextWait(
        val text: String,
        val timeoutMs: Long = 15000,
        val clickOnFound: Boolean = true,
        override val delayBeforeMs: Long = 0
    ) : MacroAction()

    data class TouchPoint(val x: Float, val y: Float, val timeOffsetMs: Long)

    fun toJson(): JSONObject {
        val o = JSONObject()
        when (this) {
            is Tap -> { o.put("type", "tap"); o.put("x", x); o.put("y", y) }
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
                        pathArr.put(JSONObject().put("x", p.x).put("y", p.y).put("t", p.timeOffsetMs))
                    }
                    fingersArr.put(pathArr)
                }
                o.put("fingers", fingersArr)
            }
            is Wait -> { o.put("type", "wait"); o.put("duration", durationMs) }
            is ImageWait -> {
                o.put("type", "image_wait"); o.put("template", template)
                o.put("timeout", timeoutMs); o.put("click", clickOnFound)
                o.put("confidence", minConfidence)
            }
            is TextWait -> {
                o.put("type", "text_wait"); o.put("text", text)
                o.put("timeout", timeoutMs); o.put("click", clickOnFound)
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
                "image_wait" -> ImageWait(
                    o.getString("template"), o.optLong("timeout", 15000),
                    o.optBoolean("click", true), o.optDouble("confidence", 0.8), delay
                )
                "text_wait" -> TextWait(
                    o.getString("text"), o.optLong("timeout", 15000),
                    o.optBoolean("click", true), delay
                )
                else -> throw IllegalArgumentException("Unknown action type")
            }
        }
    }
}
