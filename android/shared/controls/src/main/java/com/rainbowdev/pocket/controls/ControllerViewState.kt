package com.rainbowdev.pocket.controls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * The editor's CONTROLLER view: what's picked, the message line, and what
 * a drop, tap or real controller press does. The rules themselves are in
 * [ControllerMapEdit]; this applies them to the profile being edited.
 */
@Stable
internal class ControllerViewState(
    private val profile: State<CustomInputProfile>,
    private val family: State<KeyboardLayout>,
    private val onProfileChange: State<(CustomInputProfile) -> Unit>,
    /** The slot a real controller press picked blinks. */
    val blink: Blink<ControllerSlot>
) {
    /** The button, D-pad or stick the palette's taps go to; a D-pad or stick shows its settings. */
    var selected by mutableStateOf<ControllerSlot?>(null)
        private set

    /** What the last change did ("SPC IS ALSO ON X"). */
    var note by mutableStateOf("")
        private set

    /** Why the last change was refused. */
    var error by mutableStateOf("")
        private set

    /** A slot whose value is being dragged off the strip. */
    var dragging by mutableStateOf<ControllerSlot?>(null)
        private set

    /** USE DEFAULT was tapped on a profile with buttons of its own: ask first. */
    var confirmingDefault by mutableStateOf(false)
        private set

    /** Where each slot and KEYS face is (root coordinates), for drops. */
    val slotRects = mutableStateMapOf<ControllerSlot, Rect>()
    val faceRects = mutableStateMapOf<PadDirectional, Rect>()

    /** The map shown: the profile's own, or the default. */
    val map: ControllerMap get() = ControllerMapEdit.shown(profile.value, family.value)

    /** The profile has no buttons of its own, so the default shows (greyed). */
    val usingDefault: Boolean get() = profile.value.controller == null

    /** The keyboard's fire buttons: the palette's and the slots' names for them. */
    val fire: FireButtons get() = family.value.fireButtons
    /** The joystick the D-pad and sticks drive: how many can at once. */
    val joystick: JoystickKind get() = family.value.joystick

    /** What [slot] shows ([ControllerMapEdit.slotText]). */
    fun slotText(slot: ControllerSlot): String = ControllerMapEdit.slotText(map, slot, fire)

    /** The selected slot, if it's the D-pad or a stick (its settings show). */
    val selectedDirectional: PadDirectional? get() = selected?.directional

    /** A palette tile's arrow: which strips its key or fire button is on (← → ↔). */
    fun usage(template: PaletteTemplate): String {
        val action = (valueOf(template) as SlotValue.Action).action
        val slots = ControllerMapEdit.slotsWith(map, action)
        return sideArrow(left = slots.any { it.left }, right = slots.any { !it.left })
    }

    fun hint(controllerConnected: Boolean): String = note.ifBlank {
        val slot = selected
        when {
            usingDefault -> "USING THE CONTROLLER DEFAULT. DROP A KEY TO MAKE YOUR OWN"
            !controllerConnected -> "NO CONTROLLER CONNECTED — YOU CAN STILL SET ITS BUTTONS"
            slot != null -> "${slot.label}: TAP A KEY OR DRAG ONE ON · DRAG IT OFF TO CLEAR"
            else -> "PRESS A BUTTON, OR TAP ONE, TO PICK IT"
        }
    }

    /** Back to nothing picked (the view was switched). */
    fun reset() {
        selected = null
        clearMessages()
    }

    fun select(slot: ControllerSlot?) {
        if (slot != selected) clearMessages()
        selected = slot
    }

    /** A real controller press: null is a button the view doesn't show. */
    fun picked(slot: ControllerSlot?) {
        if (slot == null) {
            note = "THIS BUTTON CAN'T BE SET"
            return
        }
        select(slot)
        blink.start(slot)
    }

    /**
     * A palette tile let go at [position]: a key on a KEYS face goes on the
     * direction under the finger; anything else goes to the slot's rules.
     */
    fun drop(template: PaletteTemplate, position: Offset) {
        val map = map
        val value = valueOf(template)
        val face = faceRects.entries.firstOrNull { (which, rect) ->
            rect.contains(position) && map[which].mode == PadDirectionalMode.KEYS
        }
        if (face != null) {
            val (which, rect) = face
            val key = (value as? SlotValue.Action)?.action as? PadButtonAction.Key
            apply(
                if (key != null) ControllerMapEdit.dropOnDirection(map, which, faceSector(which, rect, position), key.action)
                else ControllerMapEdit.drop(map, ControllerSlot.of(which), value, fire),
                pick = ControllerSlot.of(which)
            )
            return
        }
        // Let go anywhere else (e.g. over the palette): cancelled quietly.
        val slot = slotRects.entries.firstOrNull { it.value.contains(position) }?.key ?: return
        apply(ControllerMapEdit.drop(map, slot, value, fire), pick = slot)
    }

    /** A palette tile tapped: it goes on the selected slot. */
    fun tap(template: PaletteTemplate) {
        val slot = selected
        if (slot == null) {
            note = "PICK A BUTTON FIRST: TAP IT, OR PRESS IT ON THE CONTROLLER"
            return
        }
        apply(ControllerMapEdit.drop(map, slot, valueOf(template), fire))
    }

    /** A direction on a KEYS face tapped: its key comes off. */
    fun tapDirection(which: PadDirectional, sector: DpadSector) {
        select(ControllerSlot.of(which))
        val map = map
        if (map[which].keys[sector] != null) apply(SlotEdit(ControllerMapEdit.clearDirection(map, which, sector)))
    }

    fun setMode(which: PadDirectional, mode: PadDirectionalMode) =
        apply(ControllerMapEdit.setMode(map, which, mode, joystick))

    fun tune(which: PadDirectional, shape: JoystickShape) =
        apply(SlotEdit(ControllerMapEdit.tune(map, which, shape)))

    fun startDrag(slot: ControllerSlot) {
        select(slot)
        dragging = slot
    }

    /** A slot's value let go: over the palette it's cleared, anywhere else nothing happens. */
    fun endDrag(overPalette: Boolean) {
        val slot = dragging ?: return
        dragging = null
        if (overPalette) apply(ControllerMapEdit.drop(map, slot, SlotValue.Clear, fire))
    }

    /** USE DEFAULT: drops the profile's own buttons, asking first if they differ from the default. */
    fun useDefault() {
        val own = profile.value.controller
        if (own != null && own != ControllerMap.default(family.value)) {
            confirmingDefault = true
        } else {
            confirmDefault()
        }
    }

    fun confirmDefault() {
        confirmingDefault = false
        clearMessages()
        onProfileChange.value(profile.value.copy(controller = null))
    }

    fun cancelDefault() {
        confirmingDefault = false
    }

    /**
     * Applies an edit; the first one copies the default into the profile.
     * [pick] is the slot a drop landed on: it's picked only if the edit is
     * kept, so a refused drop changes nothing but the message line.
     */
    private fun apply(edit: SlotEdit, pick: ControllerSlot? = null) {
        val map = edit.map
        if (map == null) {
            error = edit.message
            return
        }
        val candidate = profile.value.copy(controller = map)
        val errors = CustomInputValidator.validate(candidate, family.value)
        if (errors.isNotEmpty()) {
            error = errors.first()
            return
        }
        if (pick != null) select(pick)
        error = ""
        note = edit.message
        onProfileChange.value(candidate)
    }

    private fun clearMessages() {
        note = ""
        error = ""
    }

    private fun valueOf(template: PaletteTemplate): SlotValue = when (template) {
        is PaletteTemplate.Key -> SlotValue.Action(PadButtonAction.Key(template.keyDef.action))
        is PaletteTemplate.Fire -> SlotValue.Action(PadButtonAction.Fire(template.index))
        PaletteTemplate.Dpad, PaletteTemplate.Joystick, is PaletteTemplate.Device ->
            kotlin.error("The CONTROLLER view doesn't offer the ${template.title} tile")
    }
}

@Composable
internal fun rememberControllerViewState(
    profile: CustomInputProfile,
    family: KeyboardLayout,
    onProfileChange: (CustomInputProfile) -> Unit
): ControllerViewState {
    val latestProfile = rememberUpdatedState(profile)
    val latestFamily = rememberUpdatedState(family)
    val latestOnChange = rememberUpdatedState(onProfileChange)
    val blink = rememberBlink<ControllerSlot>()
    return remember { ControllerViewState(latestProfile, latestFamily, latestOnChange, blink) }
}
