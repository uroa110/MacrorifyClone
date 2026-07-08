package com.tafu.macrorifyclone.engine

import com.tafu.macrorifyclone.model.Macro
import com.tafu.macrorifyclone.model.MacroAction
import com.tafu.macrorifyclone.service.ClickAccessibilityService
import com.tafu.macrorifyclone.util.GestureBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class PlayerState { IDLE, PLAYING, PAUSED, STOPPED }

/**
 * Phase 1 core engine: ไล่เล่น action ทีละตัวตาม loopCount
 * Phase 3+ จะเพิ่ม branch สำหรับ ImageWait/TextWait action types ในนี้เพิ่ม
 */
class MacroPlayer(private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)) {

    var state: PlayerState = PlayerState.IDLE
        private set

    private var job: Job? = null

    fun play(macro: Macro, onStateChanged: (PlayerState) -> Unit = {}) {
        if (state == PlayerState.PLAYING) return
        val service = ClickAccessibilityService.instance
            ?: throw IllegalStateException("Accessibility Service ยังไม่ได้เปิด — เปิดใน Settings ก่อน")

        state = PlayerState.PLAYING
        onStateChanged(state)

        job = scope.launch {
            var remainingLoops = macro.loopCount
            loop@ while (isActive && (remainingLoops == -1 || remainingLoops > 0)) {
                for (action in macro.actions) {
                    // รอถ้า pause ค้าง
                    while (state == PlayerState.PAUSED) {
                        delay(100)
                    }
                    if (state == PlayerState.STOPPED || !isActive) break@loop

                    if (action.delayBeforeMs > 0) delay(action.delayBeforeMs)

                    when (action) {
                        is MacroAction.Wait -> delay(action.durationMs)
                        is MacroAction.DoubleTap -> {
                            // สอง Tap ติดกันคั่นด้วย interval ตามที่ MacroAction กำหนดไว้
                            GestureBuilder.build(MacroAction.Tap(action.x, action.y))?.let {
                                service.dispatchGestureSuspend(it)
                            }
                            delay(action.intervalMs)
                            GestureBuilder.build(MacroAction.Tap(action.x, action.y))?.let {
                                service.dispatchGestureSuspend(it)
                            }
                        }
                        else -> {
                            GestureBuilder.build(action)?.let { gesture ->
                                service.dispatchGestureSuspend(gesture)
                            }
                        }
                    }
                }
                if (remainingLoops > 0) remainingLoops--
            }
            state = if (state == PlayerState.STOPPED) PlayerState.STOPPED else PlayerState.IDLE
            onStateChanged(state)
        }
    }

    fun pause() {
        if (state == PlayerState.PLAYING) state = PlayerState.PAUSED
    }

    fun resume() {
        if (state == PlayerState.PAUSED) state = PlayerState.PLAYING
    }

    fun stop() {
        state = PlayerState.STOPPED
        job?.cancel()
    }
}
