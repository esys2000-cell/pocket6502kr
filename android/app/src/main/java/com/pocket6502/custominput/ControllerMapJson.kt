package com.pocket6502.custominput

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyActionRegistry
import org.json.JSONObject

/** Reads and writes a profile's "controller" object (format in ControllerMap.kt). */
internal object ControllerMapJson {
    const val FIELD = "controller"

    fun parse(json: JSONObject): ControllerMap {
        val buttons = json.optJSONObject("buttons")?.let { source ->
            source.keys().asSequence().associate { name ->
                val button = PadButton.entries.firstOrNull { it.jsonName == name }
                    ?: throw IllegalArgumentException("Unknown controller button \"$name\"")
                button to parseButton(source.getJSONObject(name), name)
            }
        }.orEmpty()
        return ControllerMap(
            buttons = buttons,
            dpad = json.optJSONObject("dpad")?.let(::parseDirectional) ?: PadDirectionalMap.NONE,
            leftStick = json.optJSONObject("leftStick")?.let(::parseDirectional) ?: PadDirectionalMap.NONE,
            rightStick = json.optJSONObject("rightStick")?.let(::parseDirectional) ?: PadDirectionalMap.NONE
        )
    }

    private fun parseButton(json: JSONObject, name: String): PadButtonAction = when {
        json.has("key") -> PadButtonAction.Key(json.getString("key"))
        json.has("fire") -> PadButtonAction.Fire(json.getInt("fire"))
        else -> throw IllegalArgumentException("Controller button \"$name\" needs \"key\" or \"fire\"")
    }

    private fun parseDirectional(json: JSONObject): PadDirectionalMap {
        val modeName = json.getString("mode")
        val mode = PadDirectionalMode.entries.firstOrNull { it.jsonName == modeName }
            ?: throw IllegalArgumentException("Unknown controller mode \"$modeName\"")
        val keys = json.optJSONObject("keys")?.let { source ->
            source.keys().asSequence().associate { name ->
                val sector = DpadSector.entries.firstOrNull {
                    it.jsonName == name && it != DpadSector.CENTRE
                } ?: throw IllegalArgumentException("Unknown controller direction \"$name\"")
                sector to source.getString(name)
            }
        }.orEmpty()
        val defaults = PadDirectionalMap()
        return PadDirectionalMap(
            mode = mode,
            keys = keys,
            deadZone = json.optDouble("deadZone", defaults.deadZone.toDouble()).toFloat(),
            sensitivity = json.optDouble("sensitivity", defaults.sensitivity.toDouble()).toFloat(),
            responseCurve = json.optDouble("responseCurve", defaults.responseCurve.toDouble()).toFloat()
        )
    }

    fun encode(map: ControllerMap): JSONObject = JSONObject().apply {
        put("buttons", JSONObject().apply {
            // Fixed order, so saved files don't change for no reason.
            PadButton.entries.forEach { button ->
                when (val action = map.buttons[button]) {
                    is PadButtonAction.Key -> put(button.jsonName, JSONObject().put("key", action.action))
                    is PadButtonAction.Fire -> put(button.jsonName, JSONObject().put("fire", action.index))
                    null -> Unit
                }
            }
        })
        put("dpad", encodeDirectional(map.dpad, stick = false))
        put("leftStick", encodeDirectional(map.leftStick, stick = true))
        put("rightStick", encodeDirectional(map.rightStick, stick = true))
    }

    private fun encodeDirectional(map: PadDirectionalMap, stick: Boolean) = JSONObject().apply {
        put("mode", map.mode.jsonName)
        if (map.mode == PadDirectionalMode.KEYS) {
            put("keys", JSONObject().apply {
                DpadSector.entries.forEach { sector ->
                    map.keys[sector]?.let { put(sector.jsonName, it) }
                }
            })
        }
        if (stick && map.mode == PadDirectionalMode.JOYSTICK) {
            put("deadZone", map.deadZone.toDouble())
            put("sensitivity", map.sensitivity.toDouble())
            put("responseCurve", map.responseCurve.toDouble())
        }
    }
}

/** The checks a profile's controller map must pass (part of [CustomInputValidator]). */
internal object ControllerMapValidator {
    fun validate(map: ControllerMap, family: AppleKeyboardFamily?): List<String> = buildList {
        map.buttons.forEach { (button, action) ->
            when (action) {
                is PadButtonAction.Key -> if (!isValidAction(action.action, family)) {
                    add("Controller ${button.jsonName.uppercase()} has an unsupported key action")
                }
                is PadButtonAction.Fire -> if (action.index !in 0..2) {
                    add("Controller ${button.jsonName.uppercase()} must be B0, B1, or B0+B1")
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
            if (directional.keys.values.any { !isValidAction(it, family) }) {
                add("$name contains an unsupported key action")
            }
            val ranges = CustomControl.Ranges
            if (!directional.deadZone.isFinite() || directional.deadZone !in ranges.DEAD_ZONE) {
                add("$name dead zone must be between ${ranges.DEAD_ZONE.start} and ${ranges.DEAD_ZONE.endInclusive}")
            }
            if (!directional.sensitivity.isFinite() || directional.sensitivity !in ranges.SENSITIVITY) {
                add("$name sensitivity must be between ${ranges.SENSITIVITY.start} and ${ranges.SENSITIVITY.endInclusive}")
            }
            if (!directional.responseCurve.isFinite() || directional.responseCurve !in ranges.RESPONSE_CURVE) {
                add("$name response curve must be between ${ranges.RESPONSE_CURVE.start} and ${ranges.RESPONSE_CURVE.endInclusive}")
            }
        }
        // The Apple joystick has one X and one Y, so only one input can drive it.
        if (directionals.count { it.second.mode == PadDirectionalMode.JOYSTICK } > 1) {
            add("Only one of the D-pad and sticks can be the joystick")
        }
    }

    private fun isValidAction(action: String, family: AppleKeyboardFamily?): Boolean =
        if (family == null) KeyActionRegistry.isValid(action)
        else KeyActionRegistry.isSupported(action, family)
}
