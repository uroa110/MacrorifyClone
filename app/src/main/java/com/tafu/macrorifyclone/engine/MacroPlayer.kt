package com.tafu.macrorifyclone.engine

import android.content.Context
import android.util.Log
import com.tafu.macrorifyclone.model.Macro
import com.tafu.macrorifyclone.model.MacroAction
import com.tafu.macrorifyclone.script.Interpreter
import com.tafu.macrorifyclone.service.ClickAccessibilityService
import com.tafu.macrorifyclone.util.GestureBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class PlayerState { IDLE, PLAYING, PAUSED, STOPPED }

/** instance กลางที่ทุก service/activity ใช้ร่วมกัน */
object PlayerHolder {
    val player = MacroPlayer()
}

class MacroPlayer(private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)) {

    companion object { private const val TAG = "MacroPlayer" }

    var state: PlayerState = PlayerState.IDLE
        private set

    private var job: Job? = null

    fun play(ctx: Context, macro: Macro, onStateChanged: (PlayerState) -> Unit = {}) {
        if (state == PlayerState.PLAYING) return
        val service = ClickAccessibilityService.instance
            ?: throw IllegalStateException("Accessibility Service ยังไม่ได้เปิด")

        state = PlayerState.PLAYING
        onStateChanged(state)
        val appCtx = ctx.applicationContext

        job = scope.launch {
            try {
                var remainingLoops = macro.loopCount
                loop@ while (isActive && (remainingLoops == -1 || remainingLoops > 0)) {
                    if (macro.script != null) {
                        // Phase 11: โหมดสคริปต์
                        Interpreter(appCtx) { msg -> Log.d(TAG, "script: $msg") }.run(macro.script)
                    } else {
                        for (action in macro.actions) {
                            while (state == PlayerState.PAUSED) delay(100)
                            if (state == PlayerState.STOPPED || !isActive) break@loop
                            if (action.delayBeforeMs > 0) delay(action.delayBeforeMs)
                            execute(appCtx, service, action)
                        }
                    }
                    if (remainingLoops > 0) remainingLoops--
                }
            } catch (e: Exception) {
                Log.e(TAG, "player error: ${e.message}")
            } finally {
                state = if (state == PlayerState.STOPPED) PlayerState.STOPPED else PlayerState.IDLE
                onStateChanged(state)
            }
        }
    }

    private suspend fun execute(
        ctx: Context, service: ClickAccessibilityService, action: MacroAction
    ) {
        when (action) {
            is MacroAction.Wait -> delay(action.durationMs)

            is MacroAction.DoubleTap -> {
                GestureBuilder.build(MacroAction.Tap(action.x, action.y))
                    ?.let { service.dispatchGestureSuspend(it) }
                delay(action.intervalMs)
                GestureBuilder.build(MacroAction.Tap(action.x, action.y))
                    ?.let { service.dispatchGestureSuspend(it) }
            }

            is MacroAction.ImageWait -> {
                val found = pollUntil(action.timeoutMs) {
                    ImageDetector.find(ctx, action.template, action.minConfidence)
                }
                if (found != null && action.clickOnFound) {
                    GestureBuilder.build(MacroAction.Tap(found.x.toFloat(), found.y.toFloat()))
                        ?.let { service.dispatchGestureSuspend(it) }
                } else if (found == null) {
                    Log.w(TAG, "ImageWait timeout: ${action.template}")
                }
            }

            is MacroAction.TextWait -> {
                val found = pollUntil(action.timeoutMs) { TextDetector.find(action.text) }
                if (found != null && action.clickOnFound) {
                    GestureBuilder.build(MacroAction.Tap(found.x.toFloat(), found.y.toFloat()))
                        ?.let { service.dispatchGestureSuspend(it) }
                } else if (found == null) {
                    Log.w(TAG, "TextWait timeout: ${action.text}")
                }
            }

            else -> GestureBuilder.build(action)?.let { service.dispatchGestureSuspend(it) }
        }
    }

    private suspend fun <T> pollUntil(timeoutMs: Long, block: suspend () -> T?): T? {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) {
            while (state == PlayerState.PAUSED) delay(100)
            if (state == PlayerState.STOPPED) return null
            block()?.let { return it }
            delay(400)
        }
        return null
    }

    fun pause() { if (state == PlayerState.PLAYING) state = PlayerState.PAUSED }
    fun resume() { if (state == PlayerState.PAUSED) state = PlayerState.PLAYING }
    fun stop() { state = PlayerState.STOPPED; job?.cancel() }
}
