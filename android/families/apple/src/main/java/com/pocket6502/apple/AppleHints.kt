package com.pocket6502.apple

import com.pocket6502.apple.input.AppleText
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintGesture
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintSpec
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PlacedHint

/**
 * The Apple family's part of the hints ([FAMILY]): its texts for the shared
 * hints it writes ([WRITTEN]), and its own ([PLACED]): the IIgs's mouse,
 * keys and two ROMs.
 */
object AppleHints {
    private val WRITTEN = mapOf(
        HintId.WORDS_LAYER_KEY to "This key changes what the strips show: 123 for digits and symbols, KEYS for " +
            "the rarer symbols (and CAPS on a IIe), ABC for the letters again.",
        HintId.WORDS_LISTS to "Tap the book to choose which word lists WORDS suggests from: English, " +
            "Applesoft BASIC, Integer BASIC, DOS 3.3 and ProDOS. With DOS 3.3 on, CATALOG comes before CAT.",
        HintId.STRIP_TOUCHPAD to "Same as the Apple's screen: drag to move the pointer, tap to click, tap twice " +
            "to double-click. A MOUSE BUTTON stays pressed while your finger is on it: hold it and drag here to drag.",
        HintId.MOUSE_ON_PICTURE to "Click the Apple's screen to give your mouse to the IIgs. " +
            "Right-click or press F12 to get it back.",
        HintId.ROM_HELP to "HELP opens the online help: every ROM's file name, size and hash (the same files " +
            "as audetto's AppleWin port), and how to check a file yourself.",
        HintId.DIALOG_PASTE_LONG_LINE to "The Apple II takes at most ${AppleText.MAX_LINE_LENGTH} " +
            "characters per line, so BASIC cuts this one short. Split it first if you can."
    )

    private val PLACED = listOf(
        PlacedHint(
            before = HintId.STRIP_TOUCHPAD,
            HintSpec(
                id = HintId("iigs_touchpad"),
                target = HintTarget.PICTURE_TOUCHPAD,
                title = "THE APPLE'S SCREEN IS A TOUCHPAD",
                text = "Drag to move the IIgs pointer from where it is, like a laptop's touchpad. " +
                    "Tap to click, tap twice to double-click, touch and hold to press. " +
                    "Tap, then touch again and drag, to drag. " +
                    "Finger in the way? The Mouse profile (INPUT → TOUCHSCREEN) puts a touchpad and button on the strips.",
                gesture = HintGesture.TAP
            )
        ),
        PlacedHint(
            before = HintId.MOUSE_ON_PICTURE,
            HintSpec(
                id = HintId("iigs_keys"),
                target = HintTarget.KEYBOARD_HINTED_KEY,
                title = "CTRL-RESET AND OPTION",
                text = "CTL, then RESET, is the IIgs's Ctrl-Reset: it stops a program. The toolbar's RESET " +
                    "restarts the IIgs instead. OA is the Apple key and OPTION the Option key."
            )
        ),
        PlacedHint(
            before = HintId.PAGE_NO_PICTURE,
            HintSpec(
                id = HintId("page_iigs_rom"),
                target = HintTarget.PAGE_ROM_CHOICE,
                title = "SOME GAMES NEED ROM 01",
                text = "AUTO picks the ROM. If this game won't start, choose 01 (or 03): BOOT then always " +
                    "starts it on that ROM."
            )
        ),
        PlacedHint(
            before = HintId.ROM_HELP,
            HintSpec(
                id = HintId("rom_iigs_two"),
                target = HintTarget.ROM_CHOICE_ROW,
                title = "TWO IIGS ROMS",
                text = "Either one runs the IIgs; with both, AUTO starts on 03, the newer. Keep 01 too: " +
                    "some older games only start on it (choose 01 on the game's page)."
            )
        )
    )

    /** The bare keys: the Apple's hints were seen before the app had other families. */
    val FAMILY = FamilyHints(WRITTEN, PLACED, seenTag = null)
}
