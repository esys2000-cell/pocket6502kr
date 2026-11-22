package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintGesture
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintSpec
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PlacedHint

/**
 * The C64 family's part of the hints ([FAMILY]): its texts for the shared
 * hints it writes ([WRITTEN]), and its own ([PLACED]): a strip control whose
 * stick, mouse or paddles nothing in the control ports takes.
 */
object C64Hints {
    private val LEFT_BUTTON = DeviceControlNames.inText(C64Keyboard.deviceControls.mouseButton(0))
    private val PORTS = C64Model.PORTS
    private val PLUG_IN = "SYS → ${PORTS.title}"
    private val TAPE = C64Slots.TAPE.label
    /** Where the joystick starts: the port most games read. */
    private val STICK_STARTS_IN = PORTS.portNames[checkNotNull(PORTS.default.portOf(PortInput.Stick(0))) { "the C64 starts with its joystick in" }]

    private val WRITTEN = mapOf(
        HintId.WORDS_LAYER_KEY to "This key changes what the strips show: 123 for digits and symbols, KEYS for " +
            "the rarer symbols, ABC for the letters again.",
        HintId.WORDS_LISTS to "Tap the book to choose which word lists WORDS suggests from: English and C64 BASIC. " +
            "BASIC's list has the disk commands too, such as LOAD\"$\",8 and LOAD\"*\",8,1.",
        HintId.STRIP_TOUCHPAD to "With the 1351 plugged in, this works like the C64's screen: drag to move the pointer " +
            "and tap to click. To drag, hold $LEFT_BUTTON and drag here.",
        HintId.MOUSE_ON_PICTURE to "Click the C64's screen to use your mouse as the 1351 " +
            "(SYS → ${C64Model.PORTS.title}). To get it back, press F12 or a mouse button the 1351 doesn't have.",
        HintId.ROM_HELP to "HELP opens the online help. The C64 needs its BASIC, KERNAL and character ROMs, " +
            "and the 1541-II's ROM for disks. Each one is the same as MAME's (same hash), under the name shown here.",
        HintId.DIALOG_PASTE_LONG_LINE to "The C64's BASIC takes at most ${C64Paste.MAX_LINE_LENGTH} characters " +
            "per line (two screen rows), so it cuts this one short. Split it first if you can."
    )

    /**
     * In amber on the strip control that does nothing, until its port has
     * something in; before the shared touchpad and DIAL hints, which wait
     * for that (the C64 starts with the joystick in port 2 and nothing else).
     */
    private val PLACED = listOf(
        unplugged(
            PortInput.Stick(0), "c64_joystick_unplugged", HintTarget.STRIP_JOYSTICK,
            title = "THE JOYSTICK ISN'T PLUGGED IN",
            text = "This joystick isn't in either of the C64's control ports, so it does nothing. " +
                "Plug it in with $PLUG_IN. Most games read $STICK_STARTS_IN."
        ),
        unplugged(
            PortInput.Mouse, "c64_mouse_unplugged", HintTarget.STRIP_TOUCHPAD,
            title = "THE ${C64PortDevice.MOUSE_1351.label} ISN'T PLUGGED IN",
            text = "This touchpad moves the ${C64PortDevice.MOUSE_1351.label}, but it isn't in a control port, " +
                "so it does nothing. Plug it in with $PLUG_IN."
        ),
        unplugged(
            PortInput.Dial, "c64_paddles_unplugged", HintTarget.STRIP_DIAL,
            title = "THE ${C64PortDevice.PADDLES.label} AREN'T PLUGGED IN",
            text = "This DIAL turns the ${C64PortDevice.PADDLES.label.lowercase()}, but they aren't in a control " +
                "port, so it does nothing. Plug them in with $PLUG_IN."
        )
    )

    /**
     * The datasette, in two steps: on the drive lights the first time a game
     * runs with a tape in, where its keys are (before the shared quick swap
     * hint on the same lights); then, the first time its menu opens, how its
     * keys work. They latch, and the C64 starts the motor only when it sees
     * them let go: STOP before winding, as on the real deck.
     */
    private val TAPE_DECK = listOf(
        PlacedHint(
            before = HintId.QUICK_SWAP,
            HintSpec(
                HintId("c64_tape_deck"), HintTarget.DRIVE_LIGHTS,
                title = "THE DATASETTE",
                text = "Tap $TAPE for the datasette's keys and counter.",
                gesture = HintGesture.TAP,
                due = { it.tapeInDeck }
            )
        ),
        PlacedHint(
            before = HintId.QUICK_SWAP,
            HintSpec(
                HintId("c64_tape_keys"), HintTarget.TAPE_DECK_KEYS,
                title = "THE DATASETTE'S KEYS",
                text = "As on the real deck, a key stays down until you press STOP. Press STOP before rewinding " +
                    "or winding on. The $TAPE light shows when the tape moves."
            )
        )
    )

    private fun unplugged(input: PortInput, key: String, target: HintTarget, title: String, text: String) = PlacedHint(
        before = HintId.STRIP_TOUCHPAD,
        HintSpec(HintId(key), target, title, text, warning = true, due = { input in it.unplugged })
    )

    /** Seen apart from the Apple's texts for the same hints. */
    val FAMILY = FamilyHints(WRITTEN, PLACED + TAPE_DECK, seenTag = "c64")
}
