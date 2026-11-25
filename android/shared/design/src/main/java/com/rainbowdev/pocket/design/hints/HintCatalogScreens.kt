package com.rainbowdev.pocket.design.hints

/**
 * The hints for the library, title pages, save states, the editor and popups ([HintCatalog]).
 * The library's, the editor's and ROM SETUP's take no machine's wording: they
 * show whichever machine is current, over games, profiles and ROMs of every machine.
 */
internal object HintCatalogScreens {
    val library = listOf(
        HintSpec(
            id = HintId.LIBRARY_BUILDING,
            target = HintTarget.LIBRARY_BUILDING,
            title = "MAKING YOUR CARDS",
            text = "Every game file is read once to make its title card. After that the folder opens at once."
        ),
        HintSpec(
            id = HintId.LIBRARY_AZ,
            target = HintTarget.LIBRARY_AZ,
            title = "JUMP BY LETTER",
            text = "Tap a letter, or slide your finger along the strip to jump through your games.",
            gesture = HintGesture.SLIDE_VERTICAL
        ),
        HintSpec(
            id = HintId.LIBRARY_FIND,
            target = HintTarget.LIBRARY_FIND,
            title = "FIND A GAME",
            text = "Type a few letters of a name and the cards narrow down as you type."
        ),
        HintSpec(
            id = HintId.LIBRARY_LIST,
            target = HintTarget.LIBRARY_LIST,
            title = "YOUR FILES BY NAME",
            text = "☰ LIST shows this folder's files and folders by name. That's where you rename folders, " +
                "and delete single files.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.LIST_HOLD_TO_SELECT,
            target = HintTarget.LIST_ROWS,
            title = "HOLD TO SELECT",
            text = "Press and hold a folder or a file to select it, then RENAME or DELETE it at the top.",
            gesture = HintGesture.HOLD,
            staysOnScroll = true
        ),
        HintSpec(
            id = HintId.LIST_SELECTED,
            target = HintTarget.LIST_SELECTION_BAR,
            title = "SELECT MORE",
            text = "Tap other folders and files to select them too, and DELETE them all at once. " +
                "RENAME works on one folder at a time. Files keep their names, because that's how the library knows their games."
        ),
        HintSpec(
            id = HintId.GRID_HOLD_TO_SELECT,
            target = HintTarget.GRID_CARDS,
            title = "HOLD TO SELECT",
            text = "Press and hold a card or a folder to select it, then DELETE it at the top.",
            gesture = HintGesture.HOLD,
            staysOnScroll = true
        ),
        HintSpec(
            id = HintId.GRID_SELECTED,
            target = HintTarget.GRID_SELECTION_BAR,
            title = "SELECT MORE",
            text = "Tap other cards and folders to select them too, and DELETE them all at once. " +
                "A card's files in this folder go with it."
        ),
        HintSpec(
            id = HintId.DRIVE_PADLOCK,
            target = HintTarget.DRIVE_PADLOCK,
            title = "WRITE PROTECT",
            text = "Tap the padlock so the game can't change this file. It turns silver, as its button on the toolbar does.",
            gesture = HintGesture.TAP
        ),
        // A game's title page
        HintSpec(
            id = HintId.PAGE_BOOT_ASKS,
            target = HintTarget.PAGE_BOOT,
            title = "BOOT WILL ASK",
            text = "It isn't clear which file starts this game, so ▶ BOOT asks. Your pick is remembered."
        ),
        HintSpec(
            id = HintId.PAGE_BOOT_MARK,
            target = HintTarget.PAGE_BOOT_MARK,
            title = "CHOOSE WHAT BOOTS",
            text = "★ BOOT marks the file ▶ BOOT starts. Tap ☆ BOOT on another file to start from that one instead.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.PAGE_DRIVES,
            target = HintTarget.PAGE_DRIVE,
            title = "PUT IT IN WITHOUT STARTING",
            text = "These buttons put the file in without starting anything. Tap a lit one to take it out."
        ),
        HintSpec(
            id = HintId.PAGE_START_PROGRAM,
            target = HintTarget.PAGE_START_PROGRAM,
            title = "SEVERAL PROGRAMS",
            text = "This game has several programs. ▶ START A PROGRAM runs one straight away."
        ),
        HintSpec(
            id = HintId.PAGE_LOAD_SAVE,
            target = HintTarget.PAGE_LOAD_SAVE,
            title = "THIS GAME'S SAVES",
            text = "★ LOAD SAVE lists only this game's save states; loading one goes straight to the game."
        ),
        // Before the box's own hint: on a game that could be another machine, that's the more useful thing to say.
        HintSpec(
            id = HintId.PAGE_MACHINE_CHOICE,
            target = HintTarget.PAGE_MACHINE_CHOICE,
            title = "MORE THAN ONE MACHINE",
            text = "This game's files fit more than one machine. If it won't start, tap here and choose another.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.PAGE_STARTS_ON,
            target = HintTarget.PAGE_STARTS_ON,
            title = "WHAT IT STARTS ON",
            text = "BOOT starts this game on what this box says. Tap it to choose another machine, model or ROM " +
                "for this game alone.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.PAGE_ROM_CHOICE,
            target = HintTarget.PAGE_ROM_CHOICE,
            title = "WHICH ROM IT STARTS ON",
            text = "If this game won't start, tap here and choose another ROM. BOOT will then always start it on that one."
        ),
        HintSpec(
            id = HintId.PAGE_NO_PICTURE,
            target = HintTarget.PAGE_PICTURE,
            title = "ADD A PICTURE",
            text = "While the game is playing, SAVES → SET AS PICTURE makes what's on screen this card's picture."
        ),
        HintSpec(
            id = HintId.PAGE_MOVE_TO_TITLE,
            target = HintTarget.PAGE_MOVE,
            title = "ON THE WRONG CARD?",
            text = "MOVE TO TITLE puts a file on the right game's card. Nothing moves in your folder."
        ),
        HintSpec(
            id = HintId.LIBRARY_UPDATE,
            target = HintTarget.LIBRARY_UPDATE,
            title = "FOLDER CHANGED",
            text = "Files were added, moved or removed. UPDATE reads the changes; the rest stays as it is."
        )
    )

    /**
     * The custom input editor, both views. In priority order: what the two
     * views are, then how to add, change and save; the controller view's
     * show once it's opened.
     */
    val editor = listOf(
        HintSpec(
            id = HintId.EDITOR_VIEW_SWITCH,
            target = HintTarget.EDITOR_VIEW_SWITCH,
            title = "TWO SETS OF CONTROLS",
            text = "This profile holds both: TOUCHSCREEN sets the strips, CONTROLLER sets a game controller's " +
                "buttons. Playing in INPUT → TOUCHSCREEN, both work at the same time."
        ),
        HintSpec(
            id = HintId.EDITOR_DRAG_ONTO_STRIP,
            target = HintTarget.EDITOR_PALETTE_CONTROLS,
            title = "DRAG ONTO A STRIP",
            text = "Drag a control or a key from here onto the left or right strip.",
            gesture = HintGesture.DRAG_LEFT
        ),
        HintSpec(
            id = HintId.EDITOR_CHANGE_CONTROL,
            target = HintTarget.EDITOR_PLACED_CONTROL,
            title = "CHANGE IT ON THE STRIP",
            text = "Tap to select it, drag to move it, pinch to resize it. Drag it into the middle to delete it.",
            gesture = HintGesture.PINCH
        ),
        HintSpec(
            id = HintId.EDITOR_RENAME_KEY,
            target = HintTarget.EDITOR_PENCIL,
            title = "RENAME THE KEY",
            text = "Tap ✎ to give the key your own name, up to two lines (e.g. L → LOOK).",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.EDITOR_KEY_MODES,
            target = HintTarget.EDITOR_KEY_MODES,
            title = "SHIFTED AND CTRL KEYS",
            text = "⇧ SHIFT and CTRL give keys that work in one tap, such as ⇧1 or ^S."
        ),
        HintSpec(
            id = HintId.EDITOR_TOUCHPAD_GEAR,
            target = HintTarget.EDITOR_TOUCHPAD_GEAR,
            title = "TOUCHPAD SETTINGS",
            text = "Tap ⚙ for SENSITIVITY (how far the pointer goes for your finger) and ACCELERATION " +
                "(how much further a fast swipe throws it). The ⚙ turns green once you change them.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.EDITOR_FIRE_GEAR,
            target = HintTarget.EDITOR_FIRE_GEAR,
            title = "FIRE SETTINGS",
            text = "Tap ⚙ for TURBO: hold the button for rapid fire, at the RATE you set. The ⚙ turns green when it's on.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.EDITOR_JOYSTICK_GEAR,
            target = HintTarget.EDITOR_JOYSTICK_GEAR,
            title = "JOYSTICK SETTINGS",
            text = "Tap ⚙ for DEAD ZONE (how far you move it before it pushes) and how it responds. The ⚙ turns green once you change them.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.EDITOR_ARRANGE,
            target = HintTarget.EDITOR_ARRANGE,
            title = "TIDY THE CONTROLS",
            text = "ARRANGE lines this strip's controls up neatly. MOVE lets you drag several of them together."
        ),
        HintSpec(
            id = HintId.EDITOR_CONTROLLER_BUTTON,
            target = HintTarget.EDITOR_CONTROLLER_BUTTON,
            title = "SET A BUTTON",
            text = "Drag a key onto a button, or tap the button then a key. Drag it back to the middle to clear it."
        ),
        HintSpec(
            id = HintId.EDITOR_CONTROLLER_PRESS,
            target = HintTarget.EDITOR_CONTROLLER_BUTTON,
            title = "PRESS IT ON THE CONTROLLER",
            text = "Press a button on your controller and it's picked here, ready to set.",
            due = { it.controllerConnected }
        ),
        HintSpec(
            id = HintId.EDITOR_CONTROLLER_GEAR,
            target = HintTarget.EDITOR_CONTROLLER_GEAR,
            title = "D-PAD AND STICKS",
            text = "Tap ⚙ to choose JOYSTICK, KEYBOARD or NOTHING. Only one of the D-pad and sticks can be the joystick.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.EDITOR_SAVE,
            target = HintTarget.EDITOR_SAVE,
            title = "REMEMBER TO SAVE",
            text = "Nothing is kept until you tap SAVE. CANCEL leaves the profile as it was."
        )
    )

    /** ROM setup: where the ROMs come from, what's wrong with one, and where to read more. */
    val romSetup = listOf(
        HintSpec(
            id = HintId.ROM_PICK_FOLDER,
            target = HintTarget.ROM_SELECT_FOLDER,
            title = "PICK YOUR ROM FOLDER",
            text = "Tap SELECT FOLDER and choose the folder with your ROM files. " +
                "They must have the names listed here (capitals don't matter).",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.ROM_NOT_USABLE,
            target = HintTarget.ROM_UNUSABLE_ROW,
            title = "WHY IT'S RED",
            text = "MISSING: no file of this name in your folder. WRONG SIZE / WRONG HASH: " +
                "the file is there, but it isn't the right ROM.",
            warning = true
        ),
        HintSpec(
            id = HintId.ROM_CHOICES,
            target = HintTarget.ROM_CHOICE_ROW,
            title = "MORE THAN ONE ROM",
            text = "Any one of these runs the machine, and AUTO picks one when a game doesn't say. Keep them all: " +
                "some games only start on one of them (choose it on the game's page)."
        ),
        HintSpec(
            id = HintId.ROM_HELP,
            target = HintTarget.ROM_HELP_LINK,
            title = "MORE ABOUT ROMS",
            text = "HELP opens the online help: each machine's ROMs, with their file names, sizes and hashes, " +
                "and how to check a file yourself.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.ROM_RESCAN,
            target = HintTarget.ROM_RESCAN_BUTTON,
            title = "ADDED FILES LATER?",
            text = "Copied more ROMs into the folder, or renamed one? RESCAN checks it again."
        )
    )

    fun others(wording: HintWording) = listOf(
        HintSpec(
            id = HintId.SAVES_SELECT,
            target = HintTarget.SAVES_SELECT,
            title = "TIDY UP SAVES",
            text = "SELECT ticks several save states to delete at once. PICK… ticks them by date; " +
                "FIND a game first to tick only its saves.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.SAVES_EXPORT,
            target = HintTarget.SAVES_EXPORT,
            title = "GET THE FILES BACK",
            text = "EXPORT FILES puts this save's files back in your folder, exactly as they were when you saved."
        ),
        HintSpec(
            id = HintId.DIALOG_CHOOSE_DISK,
            target = HintTarget.DIALOG_LIKELY_DISK,
            title = "WHICH ONE STARTS IT?",
            text = "▶ marks the one most likely to start the game. The one you pick is remembered."
        ),
        HintSpec(
            id = HintId.DIALOG_RENAME,
            target = HintTarget.DIALOG_ORIGINAL_NAME,
            title = "CHANGED YOUR MIND?",
            text = "ORIGINAL NAME brings back the card's first name."
        ),
        HintSpec(
            id = HintId.DIALOG_START_PROGRAM,
            target = HintTarget.DIALOG_PROGRAMS_ON_DISK,
            title = "PROGRAMS NOT LISTED",
            text = "Some programs can't be started yet. PROGRAMS ON DISK links each one to its file."
        ),
        HintSpec(
            id = HintId.DIALOG_PASTE_LONG_LINE,
            target = HintTarget.DIALOG_PASTE_WARNING,
            title = "LINE TOO LONG",
            text = wording.written(HintId.DIALOG_PASTE_LONG_LINE),
            seenKey = wording.seenKey(HintId.DIALOG_PASTE_LONG_LINE),
            warning = true
        ),
        HintSpec(
            id = HintId.DIALOG_PICK_FILE,
            target = HintTarget.DIALOG_START_FILE,
            title = "THE FILE THAT STARTS IT",
            text = "● is the file START A PROGRAM runs for this program. Tap another file to use that one instead.",
            gesture = HintGesture.TAP
        ),
        // PROGRAMS ON DISK
        HintSpec(
            id = HintId.PROGRAMS_ADD_FROM_DISK,
            target = HintTarget.PROGRAMS_DISK_ROW,
            title = "PUT THEM ON THE CARD",
            text = "These are the programs on the disk. Tap them to move them onto the card. " +
                "With two or more on it, START A PROGRAM can run each one.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.PROGRAMS_TAP_ICON,
            target = HintTarget.PROGRAMS_FIRST_ICON,
            title = "TAP AN ICON",
            text = "The ✓, ! or ? next to a program is a button: tap it to choose the file that starts the program.",
            gesture = HintGesture.TAP
        ),
        HintSpec(
            id = HintId.PROGRAMS_FILE_ICONS,
            target = HintTarget.PROGRAMS_FILE_ICON,
            title = "WHICH FILE STARTS IT?",
            text = "✓ : it has its file. ? : no file yet. ! : several files match, or its file is gone."
        ),
        HintSpec(
            id = HintId.PROGRAMS_SAVE,
            target = HintTarget.PROGRAMS_SAVE,
            title = "REMEMBER TO SAVE",
            text = "Nothing changes on the card until you tap SAVE. CANCEL leaves it as it was."
        )
    )
}
