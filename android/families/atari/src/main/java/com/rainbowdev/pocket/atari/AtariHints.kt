package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintGesture
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintSpec
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PlacedHint

/**
 * The Atari family's part of the hints ([FAMILY]): its texts for the shared
 * hints it writes ([WRITTEN]; none about a mouse, which it hasn't got), and
 * its own ([PLACED]): the strip's joystick and DIAL when no controller jack
 * has what they drive, and the tape recorder ([TAPE_DECK]).
 */
object AtariHints {
    private val PORTS = AtariPorts.XL
    private val TAPE = AtariSlots.TAPE.label

    private val WRITTEN = mapOf(
        HintId.WORDS_LAYER_KEY to "This key changes what the strips show: 123 for digits and symbols, KEYS for " +
            "START, SELECT, OPTION and the Atari's other keys, ABC for the letters again.",
        HintId.WORDS_LISTS to "Tap the book to choose which word lists WORDS suggests from: English and Atari BASIC.",
        HintId.ROM_HELP to "HELP opens the online help. The Atari needs no ROMs: it runs on AltirraOS and " +
            "Altirra BASIC, built in. Atari's own OS and BASIC, under the names shown here, are used instead when they're there.",
        HintId.DIALOG_PASTE_LONG_LINE to "The Atari's BASIC takes a line of at most three screen rows, " +
            "so it cuts this one short. Split it first if you can."
    )

    /**
     * In amber on the strip's joystick and DIAL, until a controller jack has
     * what they drive (the stick starts in jack 1, the paddles in none);
     * before the shared DIAL hint, which waits for that.
     */
    private val PLACED = listOf(
        PlacedHint(
            before = HintId.STRIP_DIAL,
            HintSpec(
                HintId("atari_joystick_unplugged"), HintTarget.STRIP_JOYSTICK,
                title = "THE JOYSTICK ISN'T PLUGGED IN",
                text = "No controller jack has this joystick, so it does nothing. SYS → ${PORTS.title} plugs it in: " +
                    "most games read ${PORTS.portNames.first()}.",
                warning = true,
                due = { PortInput.Stick(0) in it.unplugged }
            )
        ),
        PlacedHint(
            before = HintId.STRIP_DIAL,
            HintSpec(
                HintId("atari_paddles_unplugged"), HintTarget.STRIP_DIAL,
                title = "THE PADDLES AREN'T PLUGGED IN",
                text = "This DIAL turns the paddles, but no controller jack has them. " +
                    "SYS → ${PORTS.title} plugs them in: most paddle games read ${PORTS.portNames.first()}.",
                warning = true,
                due = { PortInput.Dial in it.unplugged }
            )
        )
    )

    /**
     * The tape recorder, in two steps: on the drive lights the first time a
     * game runs with a tape in, where its keys are (before the shared quick
     * swap hint on the same lights); then, the first time its menu opens,
     * that the Atari runs its motor, so the tape moves only when it lets it.
     */
    private val TAPE_DECK = listOf(
        PlacedHint(
            before = HintId.QUICK_SWAP,
            HintSpec(
                HintId("atari_tape_deck"), HintTarget.DRIVE_LIGHTS,
                title = "THE TAPE RECORDER",
                text = "Tap $TAPE for the recorder's keys and counter.",
                gesture = HintGesture.TAP,
                due = { it.tapeInDeck }
            )
        ),
        PlacedHint(
            before = HintId.QUICK_SWAP,
            HintSpec(
                HintId("atari_tape_keys"), HintTarget.TAPE_DECK_KEYS,
                title = "THE RECORDER'S KEYS",
                text = "The Atari runs the recorder's motor, as on the real one: the tape moves only when it's on, " +
                    "winding too. The $TAPE light shows when the tape plays."
            )
        )
    )

    /** Seen apart from the other machines' texts for the same hints. */
    val FAMILY = FamilyHints(WRITTEN, PLACED + TAPE_DECK, seenTag = "atari")
}
