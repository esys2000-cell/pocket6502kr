package com.pocket6502.custominput

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyActionRegistry

/*
 * A game controller's button map, kept in a profile's optional "controller"
 * object (see CONTROLLER_INPUT_DESIGN.md). No schema bump: an older app has no
 * controller support and ignores the object.
 *
 *   "controller": {
 *     "buttons": { "a": { "fire": 0 }, "start": { "key": "RET" } },
 *     "dpad": { "mode": "keys", "keys": { "north": "↑", "west": "←" } },
 *     "leftStick": { "mode": "joystick", "deadZone": 0.15, "sensitivity": 1.0, "responseCurve": 1.0 },
 *     "rightStick": { "mode": "none" }
 *   }
 *
 * A button left out does nothing; so does a direction left out.
 */

/** The controller buttons a map can set (Xbox-style names). */
enum class PadButton(val jsonName: String) {
    A("a"), B("b"), X("x"), Y("y"),
    L1("l1"), R1("r1"), L2("l2"), R2("r2"),
    L3("l3"), R3("r3"),
    START("start"), SELECT("select")
}

/** What one controller button does. */
sealed interface PadButtonAction {
    /** Holds an Apple key: any action a KEY control can have. */
    data class Key(val action: String) : PadButtonAction

    /** Holds fire button 0, 1, or both (2), as the touch B0 / B1 / B0+B1. */
    data class Fire(val index: Int) : PadButtonAction {
        /** The fire buttons held, as a mask (bit 0 = button 0). */
        val mask: Int get() = if (index == 2) 0b11 else 1 shl index
    }
}

enum class PadDirectionalMode(val jsonName: String) {
    NONE("none"),
    KEYS("keys"),
    JOYSTICK("joystick")
}

/** The controller inputs that point somewhere: the D-pad and the two sticks. */
enum class PadDirectional { DPAD, LEFT_STICK, RIGHT_STICK }

/**
 * The D-pad or a stick. As KEYS, each of the 8 directions may hold a key
 * (like the touch D-pad; there's no centre). As JOYSTICK it drives the Apple
 * joystick; the shaping settings apply to sticks only (the D-pad is digital).
 */
data class PadDirectionalMap(
    val mode: PadDirectionalMode = PadDirectionalMode.NONE,
    val keys: Map<DpadSector, String> = emptyMap(),
    val deadZone: Float = DEFAULT_STICK_DEAD_ZONE,
    val sensitivity: Float = CustomControl.Defaults.SENSITIVITY,
    val responseCurve: Float = CustomControl.Defaults.RESPONSE_CURVE
) {
    /** A stick as the joystick: how it responds. */
    val shape: JoystickShape get() = JoystickShape(deadZone, sensitivity, responseCurve)

    fun withShape(shape: JoystickShape) =
        copy(deadZone = shape.deadZone, sensitivity = shape.sensitivity, responseCurve = shape.responseCurve)

    companion object {
        /** A little more than the touch joystick's: real sticks rest slightly off centre. */
        const val DEFAULT_STICK_DEAD_ZONE = 0.15f

        val NONE = PadDirectionalMap()
        val JOYSTICK = PadDirectionalMap(mode = PadDirectionalMode.JOYSTICK)
    }
}

data class ControllerMap(
    val buttons: Map<PadButton, PadButtonAction> = emptyMap(),
    val dpad: PadDirectionalMap = PadDirectionalMap.NONE,
    val leftStick: PadDirectionalMap = PadDirectionalMap.NONE,
    val rightStick: PadDirectionalMap = PadDirectionalMap.NONE
) {
    operator fun get(which: PadDirectional): PadDirectionalMap = when (which) {
        PadDirectional.DPAD -> dpad
        PadDirectional.LEFT_STICK -> leftStick
        PadDirectional.RIGHT_STICK -> rightStick
    }

    fun with(which: PadDirectional, value: PadDirectionalMap): ControllerMap = when (which) {
        PadDirectional.DPAD -> copy(dpad = value)
        PadDirectional.LEFT_STICK -> copy(leftStick = value)
        PadDirectional.RIGHT_STICK -> copy(rightStick = value)
    }

    /** The one set to JOYSTICK, if any (only one may be). */
    val joystick: PadDirectional?
        get() = PadDirectional.entries.firstOrNull { this[it].mode == PadDirectionalMode.JOYSTICK }

    companion object {
        /**
         * The built-in default, used when the active profile has no
         * controller section: things that are safe in most games. The
         * II / II+ has no ↑ / ↓, so its D-pad has only ← / →.
         */
        fun default(family: AppleKeyboardFamily): ControllerMap {
            val arrows = buildMap {
                put(DpadSector.WEST, "←")
                put(DpadSector.EAST, "→")
                if (KeyActionRegistry.isSupported("↑", family)) {
                    put(DpadSector.NORTH, "↑")
                    put(DpadSector.SOUTH, "↓")
                }
            }
            return ControllerMap(
                buttons = mapOf(
                    PadButton.A to PadButtonAction.Fire(0),
                    PadButton.B to PadButtonAction.Fire(1),
                    PadButton.START to PadButtonAction.Key("RET"),
                    PadButton.SELECT to PadButtonAction.Key("ESC")
                ),
                dpad = PadDirectionalMap(mode = PadDirectionalMode.KEYS, keys = arrows),
                leftStick = PadDirectionalMap.JOYSTICK
            )
        }
    }
}
