package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintSpec
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PlacedHint

/**
 * The Atari family's part of the hints ([FAMILY]): its texts for the shared
 * hints it writes ([WRITTEN]), and its own ([PLACED]): the strip's joystick
 * when no joystick port has it.
 */
object AtariHints {
    private val PORTS = AtariPorts.XL

    private val WRITTEN = mapOf(
        HintId.WORDS_LAYER_KEY to "This key changes what the strips show: 123 for digits and symbols, KEYS for " +
            "START, SELECT, OPTION and the Atari's other keys, ABC for the letters again.",
        HintId.WORDS_LISTS to "Tap the book to choose which word lists WORDS suggests from: English and Atari BASIC.",
        HintId.STRIP_TOUCHPAD to "The Atari has no mouse, so this touchpad does nothing on it.",
        HintId.MOUSE_ON_PICTURE to "The Atari has no mouse, so clicking its screen does nothing.",
        HintId.ROM_HELP to "HELP opens the online help. The Atari needs no ROMs: it runs on AltirraOS and " +
            "Altirra BASIC, built in. Atari's own OS and BASIC, under the names shown here, are used instead when they're there.",
        HintId.DIALOG_PASTE_LONG_LINE to "The Atari's BASIC takes a line of at most three screen rows, " +
            "so it cuts this one short. Split it first if you can."
    )

    /** In amber on the strip's joystick, until a joystick port has it (it starts in port 1). */
    private val PLACED = listOf(
        PlacedHint(
            before = HintId.STRIP_TOUCHPAD,
            HintSpec(
                HintId("atari_joystick_unplugged"), HintTarget.STRIP_JOYSTICK,
                title = "THE JOYSTICK ISN'T PLUGGED IN",
                text = "No joystick port has this joystick, so it does nothing. SYS → ${PORTS.title} plugs it in: " +
                    "most games read ${PORTS.portNames.first()}.",
                warning = true,
                due = { PortInput.Stick(0) in it.unplugged }
            )
        )
    )

    /** Seen apart from the other machines' texts for the same hints. */
    val FAMILY = FamilyHints(WRITTEN, PLACED, seenTag = "atari")
}
