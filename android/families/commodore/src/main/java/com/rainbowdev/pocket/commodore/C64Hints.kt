package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.MouseControlNames
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintId

/** The C64 family's part of the hints ([FAMILY]): its texts for the shared hints it writes; none of its own yet. */
object C64Hints {
    private val MOUSE = MouseControlNames.MOUSE
    private val PADDLE = C64PortDevice.PADDLES.controlNames

    private val WRITTEN = mapOf(
        HintId.WORDS_LAYER_KEY to "This key changes what the strips show: 123 for digits and symbols, KEYS for " +
            "the rarer symbols, ABC for the letters again.",
        HintId.WORDS_LISTS to "Tap the book to choose which word lists WORDS suggests from: English and C64 BASIC. " +
            "BASIC's list has the disk commands too, such as LOAD\"$\",8 and LOAD\"*\",8,1.",
        HintId.STRIP_TOUCHPAD to "With the 1351 in, same as the C64's screen: drag to move the pointer, tap to click; " +
            "hold ${MOUSE.buttonInText} and drag here to drag. With paddles in, they read ${PADDLE.touchpadInText} " +
            "and ${PADDLE.buttonInText}: drag across to turn paddle 1, and tap or press ${PADDLE.buttonInText} to fire.",
        HintId.MOUSE_ON_PICTURE to "Click the C64's screen to give your mouse to the 1351 or the paddles " +
            "(SYS → ${C64Model.PORTS.title}). F12, or a button they haven't got, gets it back.",
        HintId.ROM_HELP to "HELP opens the online help. The C64 needs its BASIC, KERNAL and character ROMs, " +
            "and the 1541-II's for disks. Each is the chip MAME has too (the same hash), under the name shown here.",
        HintId.DIALOG_PASTE_LONG_LINE to "The C64's BASIC takes at most ${C64Keyboard.MAX_LINE_LENGTH} characters " +
            "per line (two screen rows), so it cuts this one short. Split it first if you can."
    )

    /** Seen apart from the Apple's texts for the same hints. */
    val FAMILY = FamilyHints(WRITTEN, placed = emptyList(), seenTag = "c64")
}
