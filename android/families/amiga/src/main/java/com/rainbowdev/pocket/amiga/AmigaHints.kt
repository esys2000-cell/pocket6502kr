package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintSpec
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PlacedHint

/**
 * The Amiga family's part of the hints ([FAMILY]): its texts for the shared
 * hints it writes ([WRITTEN]), and its own ([PLACED]): the strip's joystick
 * when no control port has it.
 */
object AmigaHints {
    private val PORTS = AmigaPorts.PORTS
    private val LEFT_BUTTON = DeviceControlNames.inText(AmigaKeyboard.deviceControls.mouseButton(0))

    private val WRITTEN = mapOf(
        HintId.WORDS_LAYER_KEY to "This key changes what the strips show: 123 for digits and symbols, KEYS for " +
            "the function keys, the cursor keys and the Amiga keys, ABC for the letters again.",
        HintId.WORDS_LISTS to "Tap the book to choose which word lists WORDS suggests from: English and AmigaDOS.",
        HintId.STRIP_TOUCHPAD to "With the mouse plugged in, this works like the Amiga's screen: drag to move the " +
            "pointer and tap to click. To drag, hold $LEFT_BUTTON and drag here.",
        HintId.MOUSE_ON_PICTURE to "Click the Amiga's screen to use your mouse as the Amiga's " +
            "(SYS → ${PORTS.title}). To get it back, press F12.",
        HintId.DIALOG_PASTE_LONG_LINE to "The Amiga's Shell takes at most ${AmigaPaste.maxLineLength} characters " +
            "a line, so it cuts this one short. Split it first if you can."
    )

    /** In amber on the strip's joystick, until a control port has it (it starts in port 2). */
    private val PLACED = listOf(
        PlacedHint(
            before = HintId.STRIP_DIAL,
            HintSpec(
                HintId("amiga_joystick_unplugged"), HintTarget.STRIP_JOYSTICK,
                title = "THE JOYSTICK ISN'T PLUGGED IN",
                text = "This joystick isn't in a control port, so it does nothing. Plug it in with SYS → ${PORTS.title}. " +
                    "Most games read ${PORTS.portNames.last()}.",
                warning = true,
                due = { PortInput.Stick(0) in it.unplugged }
            )
        )
    )

    /** Seen apart from the other machines' texts for the same hints. */
    val FAMILY = FamilyHints(WRITTEN, PLACED, seenTag = "amiga")
}
