package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * The fixed places in the editor's CONTROLLER view, one per controller input,
 * in the order they're drawn: the left strip top to bottom, then the right.
 * Each is a [button] or a [directional] (the D-pad or a stick).
 */
enum class ControllerSlot(
    val label: String,
    val left: Boolean,
    val button: PadButton? = null,
    val directional: PadDirectional? = null
) {
    L2("L2", left = true, button = PadButton.L2),
    L1("L1", left = true, button = PadButton.L1),
    DPAD("D-PAD", left = true, directional = PadDirectional.DPAD),
    LEFT_STICK("L STICK", left = true, directional = PadDirectional.LEFT_STICK),
    SELECT("SELECT", left = true, button = PadButton.SELECT),
    L3("L3", left = true, button = PadButton.L3),
    R2("R2", left = false, button = PadButton.R2),
    R1("R1", left = false, button = PadButton.R1),
    Y("Y", left = false, button = PadButton.Y),
    X("X", left = false, button = PadButton.X),
    B("B", left = false, button = PadButton.B),
    A("A", left = false, button = PadButton.A),
    RIGHT_STICK("R STICK", left = false, directional = PadDirectional.RIGHT_STICK),
    START("START", left = false, button = PadButton.START),
    R3("R3", left = false, button = PadButton.R3);

    companion object {
        fun of(button: PadButton): ControllerSlot = entries.first { it.button == button }
        fun of(directional: PadDirectional): ControllerSlot = entries.first { it.directional == directional }
    }
}

/** The D-pad's or stick's name as the editor shows it ("L STICK"). */
val PadDirectional.label: String get() = ControllerSlot.of(this).label

/** What's dropped (or tapped) onto a slot. */
sealed interface SlotValue {
    /** A key or fire button: what a button does when pressed. */
    data class Action(val action: PadButtonAction) : SlotValue
    /** Does nothing (dragged off the strip). */
    data object Clear : SlotValue
}

/**
 * The result of an edit: the new map (null = refused) and a line for the
 * editor's message row (an error when refused, a note otherwise).
 */
data class SlotEdit(val map: ControllerMap?, val message: String = "", val isError: Boolean = false) {
    companion object {
        fun refused(message: String) = SlotEdit(null, message, isError = true)
    }
}

/**
 * The rules for editing a profile's controller map in the CONTROLLER view.
 * Plain functions, so they're unit tested.
 */
object ControllerMapEdit {
    /** The map the editor shows: the profile's own, or the default (greyed). */
    fun shown(profile: CustomInputProfile, family: KeyboardLayout): ControllerMap =
        profile.controller ?: ControllerMap.default(family)

    /**
     * Drops [value] on [slot]. A button takes a key or fire button. The
     * D-pad and sticks only take keys, one per direction, and only in KEYS
     * mode (set with ⚙); a drop on the whole of one is refused with why,
     * naming a fire button as [fire] does.
     */
    fun drop(map: ControllerMap, slot: ControllerSlot, value: SlotValue, fire: FireButtons): SlotEdit {
        slot.button?.let { return dropOnButton(map, it, value) }
        val which = checkNotNull(slot.directional)
        return when (value) {
            SlotValue.Clear -> SlotEdit(doingNothing(map, which))
            is SlotValue.Action -> when (val action = value.action) {
                is PadButtonAction.Fire -> fireNeedsAButton(fire.label(action.index), which)
                is PadButtonAction.Key ->
                    if (map[which].mode != PadDirectionalMode.KEYS) chooseKeyboardFirst(which)
                    else SlotEdit.refused("DRAG IT ONTO ONE OF THE ${which.label}'S DIRECTIONS")
            }
        }
    }

    private fun dropOnButton(map: ControllerMap, button: PadButton, value: SlotValue): SlotEdit = when (value) {
        SlotValue.Clear -> SlotEdit(map.copy(buttons = map.buttons - button))
        is SlotValue.Action -> SlotEdit(
            map.copy(buttons = map.buttons + (button to value.action)),
            (value.action as? PadButtonAction.Key)
                ?.let { duplicateNote(map, it.action, Place.Button(button)) }
                .orEmpty()
        )
    }

    /**
     * Sets the D-pad or a stick to [mode]. Only one input can hold an
     * analogue [joystick]: one that had it becomes NOTHING, and the note says
     * so. Any of them can push a digital one.
     */
    fun setMode(map: ControllerMap, which: PadDirectional, mode: PadDirectionalMode, joystick: JoystickKind): SlotEdit {
        val previous = map.joysticks.singleOrNull()
            ?.takeIf { joystick == JoystickKind.ANALOGUE && mode == PadDirectionalMode.JOYSTICK && it != which }
        val set = map.with(which, map[which].copy(mode = mode))
        if (previous == null) return SlotEdit(set)
        return SlotEdit(doingNothing(set, previous), "JOYSTICK MOVED FROM ${previous.label}")
    }

    /** [map] with [which] set to NOTHING. */
    private fun doingNothing(map: ControllerMap, which: PadDirectional): ControllerMap =
        map.with(which, map[which].copy(mode = PadDirectionalMode.NONE))

    /** Puts [action] on one direction of the D-pad or a stick (set to KEYS). */
    fun dropOnDirection(map: ControllerMap, which: PadDirectional, sector: DpadSector, action: String): SlotEdit {
        if (sector == DpadSector.CENTRE) return SlotEdit.refused("THE ${which.label} HAS NO CENTRE KEY")
        val current = map[which]
        if (current.mode != PadDirectionalMode.KEYS) return chooseKeyboardFirst(which)
        val next = map.with(which, current.copy(keys = current.keys + (sector to action)))
        return SlotEdit(next, duplicateNote(map, action, Place.Direction(which, sector)))
    }

    fun clearDirection(map: ControllerMap, which: PadDirectional, sector: DpadSector): ControllerMap =
        map.with(which, map[which].copy(keys = map[which].keys - sector))

    /** A stick's dead zone, sensitivity or feel changed. */
    fun tune(map: ControllerMap, which: PadDirectional, shape: JoystickShape): ControllerMap =
        map.with(which, map[which].copy(shape = shape))

    /** What a slot shows: a fire button as [fire] names it (B0, FIRE), ESC, JOYSTICK, KEYBOARD, or "–" for nothing. */
    fun slotText(map: ControllerMap, slot: ControllerSlot, fire: FireButtons): String {
        slot.button?.let { button ->
            return when (val action = map.buttons[button]) {
                null -> "–"
                is PadButtonAction.Fire -> fire.label(action.index)
                is PadButtonAction.Key -> KeyActionRegistry.displayLabel(action.action)
            }
        }
        return when (map[checkNotNull(slot.directional)].mode) {
            PadDirectionalMode.NONE -> "–"
            PadDirectionalMode.KEYS -> "KEYBOARD"
            PadDirectionalMode.JOYSTICK -> "JOYSTICK"
        }
    }

    private fun chooseKeyboardFirst(which: PadDirectional) =
        SlotEdit.refused("TAP THE ${which.label}'S ⚙ AND CHOOSE KEYBOARD FIRST")

    private fun fireNeedsAButton(fireLabel: String, which: PadDirectional) =
        SlotEdit.refused("$fireLabel GOES ON A BUTTON, NOT THE ${which.label}")

    /** Where a key sits: on a button, or on one direction of the D-pad or a stick. */
    private sealed interface Place {
        val slot: ControllerSlot

        data class Button(val button: PadButton) : Place {
            override val slot get() = ControllerSlot.of(button)
        }

        data class Direction(val which: PadDirectional, val sector: DpadSector) : Place {
            override val slot get() = ControllerSlot.of(which)
        }
    }

    /** Every place [action] is: buttons, and (keys only) directions of a KEYS D-pad or stick. */
    private fun places(map: ControllerMap, action: PadButtonAction): List<Place> = buildList {
        map.buttons.forEach { (button, value) -> if (value == action) add(Place.Button(button)) }
        if (action !is PadButtonAction.Key) return@buildList
        PadDirectional.entries.forEach { which ->
            val directional = map[which]
            if (directional.mode != PadDirectionalMode.KEYS) return@forEach
            directional.keys.forEach { (sector, key) ->
                if (key == action.action) add(Place.Direction(which, sector))
            }
        }
    }

    /** The slots [action] is on, for the palette tile's ← → ↔ arrow. */
    fun slotsWith(map: ControllerMap, action: PadButtonAction): Set<ControllerSlot> =
        places(map, action).mapTo(mutableSetOf()) { it.slot }

    /** "SPC IS ALSO ON X" when [action] is already somewhere other than [place]. */
    private fun duplicateNote(map: ControllerMap, action: String, place: Place): String {
        val others = places(map, PadButtonAction.Key(action))
            .filter { it != place }
            .map { it.slot.label }
            .distinct()
        if (others.isEmpty()) return ""
        return "${KeyActionRegistry.displayLabel(action)} IS ALSO ON ${others.joinToString(", ")}"
    }
}
