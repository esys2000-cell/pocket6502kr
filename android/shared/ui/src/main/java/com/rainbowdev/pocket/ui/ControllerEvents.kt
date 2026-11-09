package com.rainbowdev.pocket.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.rainbowdev.pocket.controls.DpadDirection
import com.rainbowdev.pocket.controls.PadAxes
import com.rainbowdev.pocket.controls.PadButton
import com.rainbowdev.pocket.controls.PadKey

/**
 * Android's view of game controllers: which devices count, and what their
 * key codes and axes mean. The rules for what a press does are in
 * ControllerInput (plain Kotlin, unit tested).
 */
object ControllerEvents {
    /** [isController] per device ID; cleared when a device changes or goes. */
    private val known = mutableMapOf<Int, Boolean>()

    fun forget(deviceId: Int) {
        known.remove(deviceId)
    }

    /** [isController], remembered per device (it's asked on every event). */
    fun isControllerCached(device: InputDevice?): Boolean =
        device != null && known.getOrPut(device.id) { isController(device) }

    /**
     * A game controller: claims to be a gamepad or joystick, and has A / B or
     * a stick (some TV remotes and media keyboards claim gamepad too).
     */
    fun isController(device: InputDevice?): Boolean {
        if (device == null || device.isVirtual) return false
        val sources = device.sources
        val claims = sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!claims) return false
        val hasButtons = device.hasKeys(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B).any { it }
        val hasStick = device.getMotionRange(MotionEvent.AXIS_X, InputDevice.SOURCE_JOYSTICK) != null
        return hasButtons || hasStick
    }

    /** Controllers connected now. */
    fun connectedIds(): List<Int> =
        InputDevice.getDeviceIds().filter { isController(InputDevice.getDevice(it)) }

    /**
     * The controller input a key code is, or null for keys left to Android
     * (Home / Guide, Back, volume, and buttons not in the design).
     */
    fun padKey(keyCode: Int): PadKey? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> PadKey.Button(PadButton.A)
        KeyEvent.KEYCODE_BUTTON_B -> PadKey.Button(PadButton.B)
        KeyEvent.KEYCODE_BUTTON_X -> PadKey.Button(PadButton.X)
        KeyEvent.KEYCODE_BUTTON_Y -> PadKey.Button(PadButton.Y)
        KeyEvent.KEYCODE_BUTTON_L1 -> PadKey.Button(PadButton.L1)
        KeyEvent.KEYCODE_BUTTON_R1 -> PadKey.Button(PadButton.R1)
        KeyEvent.KEYCODE_BUTTON_L2 -> PadKey.Button(PadButton.L2)
        KeyEvent.KEYCODE_BUTTON_R2 -> PadKey.Button(PadButton.R2)
        KeyEvent.KEYCODE_BUTTON_THUMBL -> PadKey.Button(PadButton.L3)
        KeyEvent.KEYCODE_BUTTON_THUMBR -> PadKey.Button(PadButton.R3)
        KeyEvent.KEYCODE_BUTTON_START -> PadKey.Button(PadButton.START)
        KeyEvent.KEYCODE_BUTTON_SELECT -> PadKey.Button(PadButton.SELECT)
        KeyEvent.KEYCODE_DPAD_UP -> PadKey.Dpad(DpadDirection.UP)
        KeyEvent.KEYCODE_DPAD_DOWN -> PadKey.Dpad(DpadDirection.DOWN)
        KeyEvent.KEYCODE_DPAD_LEFT -> PadKey.Dpad(DpadDirection.LEFT)
        KeyEvent.KEYCODE_DPAD_RIGHT -> PadKey.Dpad(DpadDirection.RIGHT)
        else -> null
    }

    /** True for a stick / trigger / hat event from a controller. */
    fun isControllerMotion(event: MotionEvent): Boolean =
        event.action == MotionEvent.ACTION_MOVE &&
            (event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.isFromSource(InputDevice.SOURCE_GAMEPAD)) &&
            isControllerCached(event.device)

    /**
     * The axes now (only the latest reading of a batch matters). Each value
     * inside the device's own resting noise reads as 0. The right stick is
     * Z / RZ on most controllers, RX / RY on some: whichever the device has.
     */
    fun axes(event: MotionEvent): PadAxes {
        val device = event.device
        fun axis(axis: Int): Float {
            val value = event.getAxisValue(axis)
            val flat = device?.getMotionRange(axis, event.source)?.flat ?: 0f
            return if (kotlin.math.abs(value) <= flat) 0f else value
        }
        fun has(axis: Int) = device?.getMotionRange(axis, event.source) != null
        val (rightX, rightY) = if (has(MotionEvent.AXIS_Z) || !has(MotionEvent.AXIS_RX)) {
            axis(MotionEvent.AXIS_Z) to axis(MotionEvent.AXIS_RZ)
        } else {
            axis(MotionEvent.AXIS_RX) to axis(MotionEvent.AXIS_RY)
        }
        return PadAxes(
            leftX = axis(MotionEvent.AXIS_X),
            leftY = axis(MotionEvent.AXIS_Y),
            rightX = rightX,
            rightY = rightY,
            hatX = axis(MotionEvent.AXIS_HAT_X),
            hatY = axis(MotionEvent.AXIS_HAT_Y),
            leftTrigger = maxOf(axis(MotionEvent.AXIS_LTRIGGER), axis(MotionEvent.AXIS_BRAKE)),
            rightTrigger = maxOf(axis(MotionEvent.AXIS_RTRIGGER), axis(MotionEvent.AXIS_GAS))
        )
    }
}
