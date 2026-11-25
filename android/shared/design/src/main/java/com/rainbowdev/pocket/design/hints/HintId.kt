package com.rainbowdev.pocket.design.hints

/**
 * A hint (HINTS_DESIGN.md). [key] is what's saved once the hint has been
 * seen: never change or reuse one, or hints already seen show again.
 * HintKeysTest holds every key ever used: a new hint's key goes there too.
 * The shared hints are here; a family's or a feature's are declared with
 * its hints ([PlacedHint]).
 */
@JvmInline
value class HintId(val key: String) {
    companion object {
        // Game screen
        val NO_CONTROLLER = HintId("no_controller")
        val CONTROLLER_MODE = HintId("controller_mode")
        val SPLIT_KEYS = HintId("split_keys")
        val SPLIT_LAYER_KEY = HintId("split_layer_key")
        val LETTER_LAYOUTS = HintId("letter_layouts")
        val KEYBOARD_BUTTON = HintId("keyboard_button")
        val FULL_KEYS_HIDDEN = HintId("full_keys_hidden")
        val FULL_OPACITY = HintId("full_opacity")
        val VIEWPORT_RESIZE = HintId("viewport_resize")
        val WRITE_PROTECT = HintId("write_protect")
        val QUICK_SWAP = HintId("quick_swap")
        val SPEED_BADGE = HintId("speed_badge")
        val MOUSE_ON_PICTURE = HintId("mouse_on_picture")
        val STRIP_TOUCHPAD = HintId("strip_touchpad")
        val STRIP_DIAL = HintId("strip_dial")
        val TOOLBAR_DRAG = HintId("toolbar_drag")
        val SAVE_REMINDER = HintId("save_reminder")
        val CONTINUE_PANEL = HintId("continue_panel")

        // Library
        val LIBRARY_AZ = HintId("library_az")
        val LIBRARY_FIND = HintId("library_find")
        val LIBRARY_BUILDING = HintId("library_building")
        val LIBRARY_UPDATE = HintId("library_update")
        val DRIVE_PADLOCK = HintId("drive_padlock")

        // The disk library's file list
        val LIBRARY_LIST = HintId("library_list")
        val LIST_HOLD_TO_SELECT = HintId("list_hold_to_select")
        val LIST_SELECTED = HintId("list_selected")
        val GRID_HOLD_TO_SELECT = HintId("grid_hold_to_select")
        val GRID_SELECTED = HintId("grid_selected")

        // A game's title page
        val PAGE_BOOT_MARK = HintId("page_boot_mark")
        val PAGE_BOOT_ASKS = HintId("page_boot_asks")
        val PAGE_DRIVES = HintId("page_drives")
        val PAGE_MOVE_TO_TITLE = HintId("page_move_to_title")
        val PAGE_NO_PICTURE = HintId("page_no_picture")
        val PAGE_START_PROGRAM = HintId("page_start_program")
        val PAGE_LOAD_SAVE = HintId("page_load_save")
        val PAGE_STARTS_ON = HintId("page_starts_on")
        val PAGE_MACHINE_CHOICE = HintId("page_machine_choice")
        val PAGE_ROM_CHOICE = HintId("page_rom_choice")

        // Save states
        val SAVES_SELECT = HintId("saves_select")
        val SAVES_EXPORT = HintId("saves_export")

        // Custom input editor
        val EDITOR_ARRANGE = HintId("editor_arrange")
        val EDITOR_VIEW_SWITCH = HintId("editor_view_switch")
        val EDITOR_DRAG_ONTO_STRIP = HintId("editor_drag_onto_strip")
        val EDITOR_CHANGE_CONTROL = HintId("editor_change_control")
        val EDITOR_RENAME_KEY = HintId("editor_rename_key")
        val EDITOR_KEY_MODES = HintId("editor_key_modes")
        val EDITOR_SAVE = HintId("editor_save")
        val EDITOR_CONTROLLER_BUTTON = HintId("editor_controller_button")
        val EDITOR_CONTROLLER_GEAR = HintId("editor_controller_gear")
        val EDITOR_CONTROLLER_PRESS = HintId("editor_controller_press")
        val EDITOR_TOUCHPAD_GEAR = HintId("editor_touchpad_gear")
        val EDITOR_FIRE_GEAR = HintId("editor_fire_gear")
        val EDITOR_JOYSTICK_GEAR = HintId("editor_joystick_gear")

        // Game screen, added later
        val TOUCH_AND_CONTROLLER = HintId("touch_and_controller")
        val HOLD_TO_LOCK = HintId("hold_to_lock")
        val PROFILE_CHOICE = HintId("profile_choice")

        // Inside popups
        val DIALOG_CHOOSE_DISK = HintId("dialog_choose_disk")
        val DIALOG_RENAME = HintId("dialog_rename")
        val DIALOG_START_PROGRAM = HintId("dialog_start_program")
        val DIALOG_PASTE_LONG_LINE = HintId("dialog_paste_long_line")
        val DIALOG_PICK_FILE = HintId("dialog_pick_file")
        val PROGRAMS_TAP_ICON = HintId("programs_tap_icon")

        // ROM setup
        val ROM_PICK_FOLDER = HintId("rom_pick_folder")
        val ROM_NOT_USABLE = HintId("rom_not_usable")
        val ROM_HELP = HintId("rom_help")
        val ROM_CHOICES = HintId("rom_choices")
        val ROM_RESCAN = HintId("rom_rescan")

        // PROGRAMS ON DISK
        val PROGRAMS_ADD_FROM_DISK = HintId("programs_add_from_disk")
        val PROGRAMS_FILE_ICONS = HintId("programs_file_icons")
        val PROGRAMS_SAVE = HintId("programs_save")

        // INPUT → WORDS
        val WORDS_KEYS = HintId("words_keys")
        val WORDS_BAR_WORDS = HintId("words_bar_words")
        val WORDS_TAP_SCREEN = HintId("words_tap_screen")
        val WORDS_WHEEL = HintId("words_wheel")
        val WORDS_YOUR_WORD = HintId("words_your_word")
        val WORDS_LAYER_KEY = HintId("words_layer_key")
        val WORDS_LISTS = HintId("words_lists")
    }
}

/**
 * Which screen is in front. A hint shows only when its target's layer is
 * the one in front: the game screen's hints never show over the library.
 * LIBRARY covers a game's title page too (its targets only exist while it's
 * open); DIALOG is in front while any popup with a hint host is open.
 */
enum class HintLayer { GAME, LIBRARY, SAVE_STATES, EDITOR, DIALOG, ROM_SETUP }

/**
 * What a hint can point at, and the [layer] it's on. Each is tagged on
 * screen with [hintTarget]; a hint shows only while its target is on screen.
 * Each target is one instance, equal only to itself: the shared ones are
 * here, a feature's are declared with its hints. [name] is for logs.
 */
class HintTarget(val name: String, val layer: HintLayer) {
    override fun toString() = name

    companion object {
        // Game screen
        val LEFT_STRIP = HintTarget("LEFT_STRIP", HintLayer.GAME)
        val RIGHT_STRIP = HintTarget("RIGHT_STRIP", HintLayer.GAME)
        /** The keyboard button by the drive lights. */
        val KEYBOARD_BUTTON = HintTarget("KEYBOARD_BUTTON", HintLayer.GAME)
        val VIEW_BUTTON = HintTarget("VIEW_BUTTON", HintLayer.GAME)
        val SAVES_BUTTON = HintTarget("SAVES_BUTTON", HintLayer.GAME)
        /** The D1 / D2 drive lights. */
        val DRIVE_LIGHTS = HintTarget("DRIVE_LIGHTS", HintLayer.GAME)
        val SPEED_BADGE = HintTarget("SPEED_BADGE", HintLayer.GAME)
        /** The toolbar's command buttons, only while some are cut off. */
        val TOOLBAR_COMMANDS = HintTarget("TOOLBAR_COMMANDS", HintLayer.GAME)
        /** The Full keyboard's ◑ button. */
        val FULL_OPACITY = HintTarget("FULL_OPACITY", HintLayer.GAME)
        /** The machine's picture. */
        val VIEWPORT = HintTarget("VIEWPORT", HintLayer.GAME)
        /** The picture's touchpad: only there while a machine with a mouse runs. */
        val PICTURE_TOUCHPAD = HintTarget("PICTURE_TOUCHPAD", HintLayer.GAME)
        /** The profile's first joystick on a strip (INPUT → TOUCHSCREEN). */
        val STRIP_JOYSTICK = HintTarget("STRIP_JOYSTICK", HintLayer.GAME)
        /** The profile's first touchpad on a strip (INPUT → TOUCHSCREEN). */
        val STRIP_TOUCHPAD = HintTarget("STRIP_TOUCHPAD", HintLayer.GAME)
        /** The profile's first DIAL on a strip (INPUT → TOUCHSCREEN). */
        val STRIP_DIAL = HintTarget("STRIP_DIAL", HintLayer.GAME)
        /** The Full keyboard's key its family points out (KeyboardFamily.hintedKey). */
        val KEYBOARD_HINTED_KEY = HintTarget("KEYBOARD_HINTED_KEY", HintLayer.GAME)
        val CONTINUE_PANEL = HintTarget("CONTINUE_PANEL", HintLayer.GAME)
        /** The bar's wheel button, while it shows. */
        val WORDS_WHEEL_BUTTON = HintTarget("WORDS_WHEEL_BUTTON", HintLayer.GAME)
        /** The first word to tap in the bar. */
        val WORDS_SUGGESTION = HintTarget("WORDS_SUGGESTION", HintLayer.GAME)
        /** The first word of yours (dashed) in the bar. */
        val WORDS_SAVED_WORD = HintTarget("WORDS_SAVED_WORD", HintLayer.GAME)
        /** The bar's book: the word lists. */
        val WORDS_LISTS_BUTTON = HintTarget("WORDS_LISTS_BUTTON", HintLayer.GAME)
        /** The layer key (123 / KEYS / ABC) on the right strip, in WORDS and SPLIT. */
        val LAYER_KEY = HintTarget("LAYER_KEY", HintLayer.GAME)
        /** A modifier (CTRL, ⇧, C=) tapped to wait for the next key again, on SPLIT or the Full keyboard. */
        val WAITING_MODIFIER = HintTarget("WAITING_MODIFIER", HintLayer.GAME)

        // Library
        val LIBRARY_AZ = HintTarget("LIBRARY_AZ", HintLayer.LIBRARY)
        val LIBRARY_FIND = HintTarget("LIBRARY_FIND", HintLayer.LIBRARY)

        // ROM setup
        /** SELECT FOLDER, while there's no folder and no bundled ROMs. */
        val ROM_SELECT_FOLDER = HintTarget("ROM_SELECT_FOLDER", HintLayer.ROM_SETUP)
        /** The first ROM that's MISSING, WRONG SIZE or WRONG HASH. */
        val ROM_UNUSABLE_ROW = HintTarget("ROM_UNUSABLE_ROW", HintLayer.ROM_SETUP)
        /** The first ROM's row that is one of a model's choices. */
        val ROM_CHOICE_ROW = HintTarget("ROM_CHOICE_ROW", HintLayer.ROM_SETUP)
        /** HELP › by the title: the online help's ROM section. */
        val ROM_HELP_LINK = HintTarget("ROM_HELP_LINK", HintLayer.ROM_SETUP)
        /** RESCAN, once a folder is chosen. */
        val ROM_RESCAN_BUTTON = HintTarget("ROM_RESCAN_BUTTON", HintLayer.ROM_SETUP)
        /** The "Reading your disks…" banner. */
        val LIBRARY_BUILDING = HintTarget("LIBRARY_BUILDING", HintLayer.LIBRARY)
        /** The "Folder changed. UPDATE" banner. */
        val LIBRARY_UPDATE = HintTarget("LIBRARY_UPDATE", HintLayer.LIBRARY)
        /** The write-protect padlock on the library's first drive row. */
        val DRIVE_PADLOCK = HintTarget("DRIVE_PADLOCK", HintLayer.LIBRARY)
        /** The card view's ☰ LIST. */
        val LIBRARY_LIST = HintTarget("LIBRARY_LIST", HintLayer.LIBRARY)
        /** The file list's rows, all of them, while rows can be selected and none is: hold to select. */
        val LIST_ROWS = HintTarget("LIST_ROWS", HintLayer.LIBRARY)
        /** The file list's top bar while rows are selected. */
        val LIST_SELECTION_BAR = HintTarget("LIST_SELECTION_BAR", HintLayer.LIBRARY)
        /** The grid's cards, all of them, while nothing is selected: hold to select. */
        val GRID_CARDS = HintTarget("GRID_CARDS", HintLayer.LIBRARY)
        /** The grid's bar while cards are selected. */
        val GRID_SELECTION_BAR = HintTarget("GRID_SELECTION_BAR", HintLayer.LIBRARY)

        // A game's title page
        val PAGE_BOOT = HintTarget("PAGE_BOOT", HintLayer.LIBRARY)
        /** The first ☆ BOOT on a disk row. */
        val PAGE_BOOT_MARK = HintTarget("PAGE_BOOT_MARK", HintLayer.LIBRARY)
        /** The first disk row's first drive button. */
        val PAGE_DRIVE = HintTarget("PAGE_DRIVE", HintLayer.LIBRARY)
        /** The first MOVE TO TITLE. */
        val PAGE_MOVE = HintTarget("PAGE_MOVE", HintLayer.LIBRARY)
        val PAGE_PICTURE = HintTarget("PAGE_PICTURE", HintLayer.LIBRARY)
        val PAGE_START_PROGRAM = HintTarget("PAGE_START_PROGRAM", HintLayer.LIBRARY)
        val PAGE_LOAD_SAVE = HintTarget("PAGE_LOAD_SAVE", HintLayer.LIBRARY)
        /** The box on a game's page saying what BOOT starts it on (MACHINE, MODEL, ROM), which opens its drums. */
        val PAGE_STARTS_ON = HintTarget("PAGE_STARTS_ON", HintLayer.LIBRARY)
        /**
         * The same box, only for a game whose files could be another machine's
         * and were recognised by less than a signature (not the user's choice,
         * nor its catalog's, nor unknown).
         */
        val PAGE_MACHINE_CHOICE = HintTarget("PAGE_MACHINE_CHOICE", HintLayer.LIBRARY)
        /** The same box, only for a game that has a ROM drum. */
        val PAGE_ROM_CHOICE = HintTarget("PAGE_ROM_CHOICE", HintLayer.LIBRARY)

        // Save states
        val SAVES_SELECT = HintTarget("SAVES_SELECT", HintLayer.SAVE_STATES)
        val SAVES_EXPORT = HintTarget("SAVES_EXPORT", HintLayer.SAVE_STATES)

        // Custom input editor
        val EDITOR_ARRANGE = HintTarget("EDITOR_ARRANGE", HintLayer.EDITOR)
        /** TOUCHSCREEN / CONTROLLER at the top of the palette. */
        val EDITOR_VIEW_SWITCH = HintTarget("EDITOR_VIEW_SWITCH", HintLayer.EDITOR)
        /** The palette's CONTROLS row (touchscreen view). */
        val EDITOR_PALETTE_CONTROLS = HintTarget("EDITOR_PALETTE_CONTROLS", HintLayer.EDITOR)
        /** The first control placed on a strip. */
        val EDITOR_PLACED_CONTROL = HintTarget("EDITOR_PLACED_CONTROL", HintLayer.EDITOR)
        /** A selected key's ✎. */
        val EDITOR_PENCIL = HintTarget("EDITOR_PENCIL", HintLayer.EDITOR)
        /** NORMAL / ⇧ SHIFT / CTRL. */
        val EDITOR_KEY_MODES = HintTarget("EDITOR_KEY_MODES", HintLayer.EDITOR)
        /** SAVE, once something has been changed. */
        val EDITOR_SAVE = HintTarget("EDITOR_SAVE", HintLayer.EDITOR)
        /** The controller view's A button. */
        val EDITOR_CONTROLLER_BUTTON = HintTarget("EDITOR_CONTROLLER_BUTTON", HintLayer.EDITOR)
        /** The controller view's D-pad ⚙. */
        val EDITOR_CONTROLLER_GEAR = HintTarget("EDITOR_CONTROLLER_GEAR", HintLayer.EDITOR)
        /** The ⚙ of the profile's first touchpad on a strip. */
        val EDITOR_TOUCHPAD_GEAR = HintTarget("EDITOR_TOUCHPAD_GEAR", HintLayer.EDITOR)
        /** The ⚙ of the profile's first fire button on a strip. */
        val EDITOR_FIRE_GEAR = HintTarget("EDITOR_FIRE_GEAR", HintLayer.EDITOR)
        /** The ⚙ of the profile's first joystick on a strip. */
        val EDITOR_JOYSTICK_GEAR = HintTarget("EDITOR_JOYSTICK_GEAR", HintLayer.EDITOR)

        // Inside popups
        /** The ▶ (likeliest) disk in BOOT's "which disk?" list. */
        val DIALOG_LIKELY_DISK = HintTarget("DIALOG_LIKELY_DISK", HintLayer.DIALOG)
        /** The tape deck's row of keys, in its light's menu. */
        val TAPE_DECK_KEYS = HintTarget("TAPE_DECK_KEYS", HintLayer.DIALOG)
        val DIALOG_ORIGINAL_NAME = HintTarget("DIALOG_ORIGINAL_NAME", HintLayer.DIALOG)
        val DIALOG_PROGRAMS_ON_DISK = HintTarget("DIALOG_PROGRAMS_ON_DISK", HintLayer.DIALOG)
        val DIALOG_PASTE_WARNING = HintTarget("DIALOG_PASTE_WARNING", HintLayer.DIALOG)
        /** "Start … from which file?": the ● file, or the first when none is picked. */
        val DIALOG_START_FILE = HintTarget("DIALOG_START_FILE", HintLayer.DIALOG)

        // PROGRAMS ON DISK (it covers the title page, so it counts as a popup)
        /** The first program in the disk's list (left pane). */
        val PROGRAMS_DISK_ROW = HintTarget("PROGRAMS_DISK_ROW", HintLayer.DIALOG)
        /** The first ? or ! file icon on the card's list. */
        val PROGRAMS_FILE_ICON = HintTarget("PROGRAMS_FILE_ICON", HintLayer.DIALOG)
        /** The first program's file icon, whatever it shows (✓, ! or ?). */
        val PROGRAMS_FIRST_ICON = HintTarget("PROGRAMS_FIRST_ICON", HintLayer.DIALOG)
        /** SAVE, once something has been changed. */
        val PROGRAMS_SAVE = HintTarget("PROGRAMS_SAVE", HintLayer.DIALOG)
    }
}
