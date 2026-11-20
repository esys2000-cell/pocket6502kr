package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.KeyboardLayout

/** The checks a profile's controller map must pass (part of [CustomInputValidator]). */
internal object ControllerMapValidator {
    fun validate(map: ControllerMap, family: KeyboardLayout): List<String> = buildList {
        // A key the keyboard can't press isn't refused: it's an [UnpressableKey].
        map.buttons.forEach { (button, action) ->
            if (action is PadButtonAction.Fire && action.index !in family.fireButtons) {
                add("Controller ${button.jsonName.uppercase()} must be ${family.fireButtons.choices}")
            }
        }
        val directionals = listOf(
            "D-pad" to map.dpad,
            "Left stick" to map.leftStick,
            "Right stick" to map.rightStick
        )
        directionals.forEach { (name, directional) ->
            if (DpadSector.CENTRE in directional.keys) add("$name has no centre key")
            addAll(directional.shape.rangeProblems(name))
        }
        // An analogue joystick is one position (the Apple's X and Y): one input holds it.
        if (family.joystick == JoystickKind.ANALOGUE && map.joysticks.size > 1) {
            add("Only one of the D-pad and sticks can be the joystick")
        }
    }
}
