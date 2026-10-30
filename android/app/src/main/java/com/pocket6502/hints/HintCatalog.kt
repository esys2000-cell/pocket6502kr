package com.pocket6502.hints

/**
 * Every hint, in priority order: when several are due, the first shows
 * first. Adding a hint is one entry here (and, for a new target, one
 * [hintTarget] tag on screen). Each screen's hints are in their own list.
 */
object HintCatalog {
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
            id = HintId.SPLIT_PADLOCK,
            target = HintTarget.SPLIT_PADLOCK,
            title = "SCROLL OR ZOOM THE KEYS",
            text = "Each strip holds the whole keyboard. Tap the padlock to unlock it, " +
                "then drag to scroll or pinch to zoom. Lock it again to type.",
            gesture = HintGesture.TAP,
            due = { it.splitMode }
        ),
        HintSpec(
            id = HintId.VIEWPORT_RESIZE,
            target = HintTarget.VIEWPORT,
            title = "PINCH TO RESIZE",
            text = "Pinch the picture to make it smaller or bigger. FIT makes it as big as it goes; " +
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
            title = "RESIZE THE PICTURE",
            text = "With the keyboard hidden, VIEW → VIEWPORT lets you pinch the picture to any size.",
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
            text = "The badge shows the game isn't running at normal speed. SYS → SPEED sets it back to 100%."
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

    val ALL: List<HintSpec> = game + HintCatalogScreens.library + HintCatalogScreens.editor + HintCatalogScreens.romSetup + HintCatalogScreens.others

    fun spec(id: HintId): HintSpec = ALL.first { it.id == id }
}
