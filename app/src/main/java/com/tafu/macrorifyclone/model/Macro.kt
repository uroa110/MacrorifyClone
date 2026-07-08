package com.tafu.macrorifyclone.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Macro v2: ถ้า script != null จะรันผ่าน MacroScript interpreter แทนรายการ actions
 */
data class Macro(
    val name: String,
    val actions: List<MacroAction> = emptyList(),
    val loopCount: Int = 1,
    val script: String? = null
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("name", name)
        o.put("loop_count", loopCount)
        script?.let { o.put("script", it) }
        val arr = JSONArray()
        actions.forEach { arr.put(it.toJson()) }
        o.put("actions", arr)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Macro {
            val arr = o.optJSONArray("actions") ?: JSONArray()
            val actions = (0 until arr.length()).map { MacroAction.fromJson(arr.getJSONObject(it)) }
            return Macro(
                name = o.getString("name"),
                actions = actions,
                loopCount = o.optInt("loop_count", 1),
                script = if (o.has("script")) o.getString("script") else null
            )
        }

        fun sample(): Macro = Macro(
            name = "sample_tap_test",
            actions = listOf(
                MacroAction.Tap(x = 500f, y = 800f, delayBeforeMs = 500),
                MacroAction.Wait(durationMs = 300),
                MacroAction.Tap(x = 500f, y = 1200f, delayBeforeMs = 0)
            ),
            loopCount = 3
        )
    }
}
