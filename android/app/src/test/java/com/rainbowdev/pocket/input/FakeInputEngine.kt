package com.rainbowdev.pocket.input

import com.pocket6502.input.AppleKeys
import com.rainbowdev.pocket.core.FakeEngine

/**
 * Records the input calls a [KeyInputHandler] makes, so tests can check
 * them without the native library.
 */
class FakeInputEngine : FakeEngine() {
    sealed interface Call {
        data class KeyDown(val token: Long, val code: Int) : Call
        data class KeyUp(val token: Long) : Call
        data class CapsLock(val enabled: Boolean) : Call
        data class PaddleButtons(val mask: Int) : Call
        data class AppleKeys(val mask: Int) : Call
        data class PaddleAxes(val x: Float, val y: Float) : Call
        data object ReleaseAll : Call
    }

    val inputCalls = mutableListOf<Call>()

    override fun keyDown(pressToken: Long, code: Int) { inputCalls += Call.KeyDown(pressToken, code) }
    override fun keyUp(pressToken: Long) { inputCalls += Call.KeyUp(pressToken) }
    override fun releaseAllKeys() { inputCalls += Call.ReleaseAll }
    override fun setCapsLock(on: Boolean) { inputCalls += Call.CapsLock(on) }
    override fun setFireButtons(mask: Int) { inputCalls += Call.PaddleButtons(mask) }
    override fun setMachineButtons(mask: Int) { inputCalls += Call.AppleKeys(mask) }
    override fun setAxes(x: Float, y: Float) { inputCalls += Call.PaddleAxes(x, y) }
    override fun releaseAllInput() {
        releaseAllKeys()
        setAxes(0f, 0f)
        setFireButtons(0)
        setMachineButtons(0)
    }
}
