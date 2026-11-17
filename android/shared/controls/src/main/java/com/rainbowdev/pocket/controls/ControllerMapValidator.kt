package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyboardLayout

/** The checks a profile's controller map must pass (part of [CustomInputValidator]). */
internal object ControllerMapValidator {
    fun validate(map: ControllerMap, family: KeyboardLayout): List<String> = buildList {
        map.buttons.forEach { (button, action) ->
            when (action) {
                is PadButtonAction.Key -> if (!family.has(action.action)) {
                    add("Controller ${button.jsonName.uppercase()} has an unsupported key action")
                }
                is PadButtonAction.Fire -> if (action.index !in family.fireButtons) {
                    add("Controller ${button.jsonName.uppercase()} must be ${family.fireButtons.choices}")
                }
            }
        }
        val directionals = listOf(
            "D-pad" to map.dpad,
            "Left stick" to map.leftStick,
            "Right stick" to map.rightStick
        )
        directionals.forEach { (name, directional) ->
            if (DpadSector.CENTRE in directional.keys) add("$name has no centre key")
            if (directional.keys.values.any { !family.has(it) }) {
                add("$name contains an unsupported key action")
            }
            addAll(directional.shape.rangeProblems(name))
        }
        // The Apple joystick has one X and one Y, so only one input can drive it.
        if (directionals.count { it.second.mode == PadDirectionalMode.JOYSTICK } > 1) {
            add("Only one of the D-pad and sticks can be the joystick")
        }
    }
}
