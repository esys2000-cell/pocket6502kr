package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.has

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

    /** Holds one of the keyboard's fire buttons, by its index in [KeyboardLayout.fireButtons]. */
    data class Fire(val index: Int) : PadButtonAction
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
 * (like the touch D-pad; there's no centre). As JOYSTICK it drives the
 * machine's joystick; the shaping settings apply to sticks only (the D-pad is digital).
 */
data class PadDirectionalMap(
    val mode: PadDirectionalMode = PadDirectionalMode.NONE,
    val keys: Map<DpadSector, String> = emptyMap(),
    /** A stick as the joystick: how it responds. */
    val shape: JoystickShape = STICK_SHAPE
) {
    companion object {
        /** A dead zone a little more than the touch joystick's: real sticks rest slightly off centre. */
        val STICK_SHAPE = JoystickShape(deadZone = 0.15f)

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

    /**
     * Those set to JOYSTICK, the D-pad first: at most one for an analogue
     * joystick, any for a digital one ([ControllerMapValidator]).
     */
    val joysticks: List<PadDirectional>
        get() = PadDirectional.entries.filter { this[it].mode == PadDirectionalMode.JOYSTICK }

    companion object {
        /**
         * The built-in default, used when the active profile has no
         * controller section: things that are safe in most games. A and B
         * are the keyboard's first two fire buttons, or both its one; START
         * and SELECT press its [KeyboardLayout.padStartKey] and
         * [KeyboardLayout.padSelectKey]. The left stick is the joystick. The
         * D-pad presses the cursor keys the keyboard has (the II / II+ has
         * no ↑ / ↓); with none, it drives a digital joystick beside the left
         * stick, and does nothing with an analogue one, which one input holds.
         */
        fun default(family: KeyboardLayout): ControllerMap {
            val secondFire = if (1 in family.fireButtons) 1 else 0
            val arrows = CURSOR_KEYS.filter { pair -> pair.values.all(family::has) }
                .flatMap { it.entries }.associate { it.toPair() }
            val dpad = when {
                arrows.isNotEmpty() -> PadDirectionalMap(mode = PadDirectionalMode.KEYS, keys = arrows)
                family.joystick == JoystickKind.DIGITAL -> PadDirectionalMap.JOYSTICK
                else -> PadDirectionalMap.NONE
            }
            return ControllerMap(
                buttons = mapOf(
                    PadButton.A to PadButtonAction.Fire(0),
                    PadButton.B to PadButtonAction.Fire(secondFire),
                    PadButton.START to PadButtonAction.Key(family.padStartKey),
                    PadButton.SELECT to PadButtonAction.Key(family.padSelectKey)
                ),
                dpad = dpad,
                leftStick = PadDirectionalMap.JOYSTICK
            )
        }

        /** Each pair of cursor keys on the D-pad, which a keyboard has both of or neither. */
        private val CURSOR_KEYS = listOf(
            mapOf(DpadSector.WEST to "←", DpadSector.EAST to "→"),
            mapOf(DpadSector.NORTH to "↑", DpadSector.SOUTH to "↓")
        )
    }
}
