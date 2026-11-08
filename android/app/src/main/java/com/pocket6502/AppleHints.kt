package com.pocket6502

import com.pocket6502.hints.HintGesture
import com.pocket6502.hints.HintId
import com.pocket6502.hints.HintSpec
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.PlacedHint

/** The Apple family's own hints: the IIgs's mouse, keys and two ROMs. */
object AppleHints {
    val PLACED = listOf(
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
}
