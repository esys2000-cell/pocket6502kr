package com.pocket6502.hints

/**
 * Every hint, in priority order: when several are due, the first shows
 * first. Adding a hint is one entry here (and, for a new target, one
 * [hintTarget] tag on screen). Each screen's hints are in their own list.
 */
object HintCatalog {
    /** INPUT → WORDS, in the order they come up: each needs WORDS typing (the machine running). */
    private val words = listOf(
        HintSpec(
            id = HintId.WORDS_KEYS,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "TYPE A FEW LETTERS",
            text = "A to M on the left, N to Z on the right. Type the start of a word: " +
                "the words it starts show in the bar under the Apple's screen.",
            due = { it.wordsTyping && it.wordsLineEmpty }
        ),
        HintSpec(
            id = HintId.WORDS_BAR_WORDS,
            target = HintTarget.WORDS_SUGGESTION,
            title = "TAP A WORD TO USE IT",
            text = "These words start with your letters. Tap one to finish the word; " +
                "SPACE keeps just the letters you typed.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping && !it.wordsLineEmpty }
        ),
        HintSpec(
            id = HintId.WORDS_TAP_SCREEN,
            target = HintTarget.VIEWPORT,
            title = "TAP A WORD ON THE SCREEN",
            text = "Tap any word the game printed to add it to your command. " +
                "Handy for names and words no dictionary knows.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping && it.wordsOnScreen }
        ),
        // Retired with the big keys (ABC DEF …): WORDS_SPELL (NEXT) and WORDS_HOLD_KEY. With
        // a key per letter nothing is spelled by guessing and nothing is held.
        HintSpec(
            id = HintId.WORDS_WHEEL,
            target = HintTarget.WORDS_WHEEL_BUTTON,
            title = "MORE WORDS",
            text = "The wheel shows more words that fit what you've typed. Tap one, or the button again to close it.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping && !it.wordsLineEmpty }
        ),
        HintSpec(
            id = HintId.WORDS_YOUR_WORD,
            target = HintTarget.WORDS_SAVED_WORD,
            title = "YOUR OWN WORD",
            text = "Dashed means it's one of yours: you sent it and none of the word lists that are on has it, " +
                "so it's kept for next time. Flick it away, in the bar or on the wheel, to forget it.",
            gesture = HintGesture.FLICK,
            due = { it.wordsTyping }
        ),
        HintSpec(
            id = HintId.WORDS_LAYER_KEY,
            target = HintTarget.LAYER_KEY,
            title = "DIGITS AND SYMBOLS",
            text = "This key changes what the strips show: 123 for digits and symbols, KEYS for the rarer " +
                "symbols (and CAPS on a IIe), ABC for the letters again.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping }
        ),
        HintSpec(
            id = HintId.WORDS_LISTS,
            target = HintTarget.WORDS_LISTS_BUTTON,
            title = "WORD LISTS",
            text = "Tap the book to choose which word lists WORDS suggests from: English, Applesoft BASIC, " +
                "Integer BASIC, DOS 3.3 and ProDOS. With DOS 3.3 on, CATALOG comes before CAT.",
            gesture = HintGesture.TAP,
            due = { it.wordsTyping }
        )
    )

    private val game = listOf(
        HintSpec(
            id = HintId.NO_CONTROLLER,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "NO CONTROLLER FOUND",
            text = "CONTROLLER mode plays with a game controller. The strips stay empty in this mode. " +
                "No controller is currently connected: connect one, or pick INPUT → SPLIT or TOUCHSCREEN to play on the screen.",
            warning = true,
            due = { it.controllerMode && !it.controllerConnected }
        ),
        HintSpec(
            id = HintId.CONTROLLER_MODE,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "CONTROLLER MODE",
            text = "The strips are empty because your controller plays the game. " +
                "To type, tap the keyboard button by the drive lights.",
            due = { it.controllerMode && it.controllerConnected }
        ),
        HintSpec(
            id = HintId.TOUCH_AND_CONTROLLER,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "CONTROLLER WORKS TOO",
            text = "In TOUCHSCREEN your controller works at the same time as the strips: play with either, " +
                "or both. INPUT → CONTROLLER hides the strips.",
            due = { it.touchscreenMode && it.controllerConnected }
        ),
        HintSpec(
            id = HintId.SPLIT_KEYS,
            target = HintTarget.LEFT_STRIP,
            alsoTarget = HintTarget.RIGHT_STRIP,
            title = "EVERY KEY, ON 3 LAYERS",
            text = "Keys go straight to the Apple and can be held. Tap CTRL, then a key, for one " +
                "Ctrl press, or hold CTRL as on a real keyboard.",
            due = { it.splitMode }
        ),
        HintSpec(
            id = HintId.SPLIT_LAYER_KEY,
            target = HintTarget.LAYER_KEY,
            title = "DIGITS, ARROWS AND MORE",
            text = "This key changes what the strips show: 123 for digits and symbols, KEYS for the " +
                "arrows and the rest, ABC for the letters again.",
            gesture = HintGesture.TAP,
            due = { it.splitMode }
        ),
        HintSpec(
            id = HintId.VIEWPORT_RESIZE,
            target = HintTarget.VIEWPORT,
            title = "PINCH TO RESIZE",
            text = "Pinch the Apple's screen to make it smaller or bigger. FIT makes it as big as it goes; " +
                "the padlock locks it again.",
            gesture = HintGesture.PINCH,
            due = { it.viewportUnlocked }
        ),
        HintSpec(
            id = HintId.KEYBOARD_BUTTON,
            target = HintTarget.KEYBOARD_BUTTON,
            title = "THE KEYBOARD BUTTON",
            text = "Tap to bring up the full keyboard, and again to put it away.",
            gesture = HintGesture.TAP,
            due = { !it.keysShowing && !it.viewportUnlocked }
        ),
        HintSpec(
            id = HintId.FULL_OPACITY,
            target = HintTarget.FULL_OPACITY,
            title = "SEE-THROUGH KEYS",
            text = "Tap ◑ and slide to make the keys more see-through, so the game shows behind them.",
            gesture = HintGesture.TAP,
            due = { it.keysShowing }
        ),
        HintSpec(
            id = HintId.FULL_KEYS_HIDDEN,
            target = HintTarget.VIEW_BUTTON,
            title = "RESIZE THE APPLE'S SCREEN",
            text = "With the keyboard hidden, VIEW → VIEWPORT lets you pinch the Apple's screen to any size.",
            due = { it.fullKeysHidden && !it.viewportUnlocked }
        ),
        HintSpec(
            id = HintId.CONTINUE_PANEL,
            target = HintTarget.CONTINUE_PANEL,
            title = "PICK UP WHERE YOU LEFT OFF",
            text = "CONTINUE carries on the game you were playing. ✕ hides it; it stays in " +
                "GAME → ▶ LOAD as AUTOSAVE SESSION."
        ),
        HintSpec(
            id = HintId.WRITE_PROTECT,
            target = HintTarget.DRIVE_LIGHTS,
            title = "WRITE-PROTECTED DISK",
            text = "A silver drive light means the game can't write to that disk. " +
                "Tap the light to turn WRITE PROTECT off.",
            due = { it.writeProtected }
        ),
        HintSpec(
            id = HintId.QUICK_SWAP,
            target = HintTarget.DRIVE_LIGHTS,
            title = "SWAP DISKS QUICKLY",
            text = "Game asking for another disk? Tap D1 or D2 to pick one from the same folder, " +
                "or to turn WRITE PROTECT on.",
            gesture = HintGesture.TAP,
            due = { it.playingDisk }
        ),
        HintSpec(
            id = HintId.SPEED_BADGE,
            target = HintTarget.SPEED_BADGE,
            title = "NOT NORMAL SPEED",
            text = "The badge shows the game isn't running at normal speed. SYS → SPEED sets it back."
        ),
        HintSpec(
            id = HintId.IIGS_TOUCHPAD,
            target = HintTarget.IIGS_TOUCHPAD,
            title = "THE APPLE'S SCREEN IS A TOUCHPAD",
            text = "Drag to move the IIgs pointer from where it is, like a laptop's touchpad. " +
                "Tap to click, tap twice to double-click, touch and hold to press. " +
                "Tap, then touch again and drag, to drag. " +
                "Finger in the way? The Mouse profile (INPUT → TOUCHSCREEN) puts a touchpad and button on the strips.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.STRIP_TOUCHPAD,
            target = HintTarget.STRIP_TOUCHPAD,
            title = "A TOUCHPAD ON THE STRIP",
            text = "Same as the Apple's screen: drag to move the pointer, tap to click, tap twice to double-click. " +
                "A MOUSE BUTTON stays pressed while your finger is on it: hold it and drag here to drag.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.IIGS_KEYS,
            target = HintTarget.IIGS_RESET_KEY,
            title = "CTRL-RESET AND OPTION",
            text = "CTL, then RESET, is the IIgs's Ctrl-Reset: it stops a program. The toolbar's RESET " +
                "restarts the IIgs instead. OA is the Apple key and OPTION the Option key."
        ),
        HintSpec(
            id = HintId.MOUSE_ON_PICTURE,
            target = HintTarget.VIEWPORT,
            title = "USE THE MOUSE",
            text = "Click the Apple's screen to give your mouse to the IIgs. " +
                "Right-click or press F12 to get it back.",
            gesture = HintGesture.TAP,
            due = { it.mouseOnPicture }
        ),
        HintSpec(
            id = HintId.TOOLBAR_DRAG,
            target = HintTarget.TOOLBAR_COMMANDS,
            title = "MORE BUTTONS",
            text = "Some buttons are off the edge: drag the toolbar sideways to reach them.",
            gesture = HintGesture.DRAG_LEFT
        ),
        HintSpec(
            id = HintId.SAVE_REMINDER,
            target = HintTarget.GAME_BUTTON,
            title = "SAVE ANY TIME",
            text = "GAME → ★ SAVE keeps this exact moment. ▶ LOAD takes you back to it, even after the game's own saves.",
            // After five minutes of play on the game screen.
            waitMs = 5 * 60_000L,
            due = { it.running }
        )
    )

    val ALL: List<HintSpec> = words + game + HintCatalogScreens.library + HintCatalogScreens.editor + HintCatalogScreens.romSetup + HintCatalogScreens.others

    fun spec(id: HintId): HintSpec = ALL.first { it.id == id }
}
