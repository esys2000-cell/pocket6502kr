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
        HintId.STRIP_TOUCHPAD to "This works like the Apple's screen, which is a touchpad too. A swipe stays with " +
            "the touchpad it started on, even if it crosses the screen. To drag, hold MOUSE BUTTON and swipe here.",
        HintId.MOUSE_ON_PICTURE to "Click the Apple's screen to use your mouse on the IIgs. " +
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
                    "To drag, tap once, then touch again and move your finger. " +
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
                text = "Tap CTL, then RESET, for the IIgs's Ctrl-Reset, which stops a program. The toolbar's RESET " +
                    "restarts the IIgs instead. OA is the Apple key, and OPTION is the Option key."
            )
        ),
        PlacedHint(
            before = HintId.PAGE_NO_PICTURE,
            HintSpec(
                id = HintId("page_iigs_rom"),
                target = HintTarget.PAGE_ROM_CHOICE,
                title = "SOME GAMES NEED ROM 01",
                text = "If this game won't start, tap here and set ROM to 01 (or 03). BOOT will then always " +
                    "start it on that ROM."
            )
        ),
        PlacedHint(
            before = HintId.ROM_HELP,
            HintSpec(
                id = HintId("rom_iigs_two"),
                target = HintTarget.ROM_CHOICE_ROW,
                title = "TWO IIGS ROMS",
                text = "Either one runs the IIgs. With both, AUTO uses 03, the newer one. Keep 01 as well: " +
                    "some older games only start on it (choose 01 on the game's page)."
            )
        )
    )

    /** The bare keys: the Apple's hints were seen before the app had other families. */
    val FAMILY = FamilyHints(WRITTEN, PLACED, seenTag = null)
}
