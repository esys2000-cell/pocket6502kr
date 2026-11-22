package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.FakeEngine
import com.rainbowdev.pocket.core.JoystickState

/**
 * Records the input calls a [KeyInputHandler] makes, so tests can check
 * them without the native library.
 */
class FakeInputEngine(hasAnalogueJoystick: Boolean = true, hasDial: Boolean = false) :
    FakeEngine(hasAnalogueJoystick = hasAnalogueJoystick, hasDial = hasDial) {
    sealed interface Call {
        data class KeyDown(val token: Long, val code: Int) : Call
        data class KeyUp(val token: Long) : Call
        data class CapsLock(val enabled: Boolean) : Call
        data class PaddleButtons(val mask: Int) : Call
        data class MachineButtons(val mask: Int) : Call
        data class PaddleAxes(val x: Float, val y: Float) : Call
        data class Joystick(val port: Int, val held: JoystickState) : Call
        data class Dial(val turn: Float, val firing: Boolean) : Call
        data object ReleaseAll : Call
    }

    val inputCalls = mutableListOf<Call>()

    override fun keyDown(pressToken: Long, code: Int) { inputCalls += Call.KeyDown(pressToken, code) }
    override fun keyUp(pressToken: Long) { inputCalls += Call.KeyUp(pressToken) }
    override fun releaseAllKeys() { inputCalls += Call.ReleaseAll }
    override fun setCapsLock(on: Boolean) { inputCalls += Call.CapsLock(on) }
    override fun setFireButtons(mask: Int) { inputCalls += Call.PaddleButtons(mask) }
    override fun setMachineButtons(mask: Int) { inputCalls += Call.MachineButtons(mask) }
    override fun setAxes(x: Float, y: Float) { inputCalls += Call.PaddleAxes(x, y) }
    override fun setJoystick(port: Int, held: JoystickState) { inputCalls += Call.Joystick(port, held) }
    override fun setDial(turn: Float, firing: Boolean) { inputCalls += Call.Dial(turn, firing) }
    override fun releaseAllInput() {
        releaseAllKeys()
        setAxes(0f, 0f)
        setFireButtons(0)
        setMachineButtons(0)
    }
}
