package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.has

/** Where a key sits in a profile. */
sealed interface KeyPlace {
    /** A key control on a strip, or one [slice] of a D-pad there. */
    data class Strip(val controlId: String, val slice: DpadSector? = null) : KeyPlace

    /** A controller button, or one [direction] of the D-pad or a stick ([slot]). */
    data class Controller(val slot: ControllerSlot, val direction: DpadSector? = null) : KeyPlace
}

/** A key at [place] that sends [action], which the profile's keyboard has no key for: pressing it does nothing. */
data class UnpressableKey(val place: KeyPlace, val action: String)

/**
 * The keys in a profile that its keyboard can't press ([KeyboardLayout.has]),
 * wherever they are: on the strips, on a D-pad's slices, on the profile's own
 * controller buttons and directions. A profile with one still works; only
 * that key does nothing. So it's shown, not refused: the import says how
 * many, the editor marks each, and a built-in may have none.
 */
object UnpressableKeys {
    fun of(profile: CustomInputProfile, family: KeyboardLayout): List<UnpressableKey> = buildList {
        profile.controls.forEach { control ->
            when (val settings = control.settings) {
                is ControlSettings.Key -> add(KeyPlace.Strip(control.id), settings.action)
                is ControlSettings.Dpad -> settings.assignments.forEach { (slice, action) ->
                    if (action != null) add(KeyPlace.Strip(control.id, slice), action)
                }
                else -> Unit
            }
        }
        profile.controller?.let { map ->
            map.buttons.forEach { (button, action) ->
                if (action is PadButtonAction.Key) add(KeyPlace.Controller(ControllerSlot.of(button)), action.action)
            }
            PadDirectional.entries.forEach { which ->
                map[which].keys.forEach { (direction, action) ->
                    add(KeyPlace.Controller(ControllerSlot.of(which), direction), action)
                }
            }
        }
    }.filterNot { family.has(it.action) }

    private fun MutableList<UnpressableKey>.add(place: KeyPlace, action: String) {
        add(UnpressableKey(place, action))
    }
}

/** The strip controls holding one of these keys (a D-pad once, however many of its slices). */
val List<UnpressableKey>.stripControls: Set<String>
    get() = mapNotNullTo(mutableSetOf()) { (it.place as? KeyPlace.Strip)?.controlId }

/** The controller slots holding one of these keys. */
val List<UnpressableKey>.controllerSlots: Set<ControllerSlot>
    get() = mapNotNullTo(mutableSetOf()) { (it.place as? KeyPlace.Controller)?.slot }
