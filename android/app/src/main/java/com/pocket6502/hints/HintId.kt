package com.pocket6502.hints

/**
 * Every hint (HINTS_DESIGN.md). [key] is what's saved once the hint has been
 * seen: never change or reuse one, or hints already seen show again.
 * HintKeysTest holds every key ever used: a new hint's key goes there too.
 */
enum class HintId(val key: String) {
    // Game screen
    NO_CONTROLLER("no_controller"),
    CONTROLLER_MODE("controller_mode"),
    SPLIT_KEYS("split_keys"),
    SPLIT_LAYER_KEY("split_layer_key"),
    KEYBOARD_BUTTON("keyboard_button"),
    FULL_KEYS_HIDDEN("full_keys_hidden"),
    FULL_OPACITY("full_opacity"),
    VIEWPORT_RESIZE("viewport_resize"),
    WRITE_PROTECT("write_protect"),
    QUICK_SWAP("quick_swap"),
    SPEED_BADGE("speed_badge"),
    MOUSE_ON_PICTURE("mouse_on_picture"),
    IIGS_TOUCHPAD("iigs_touchpad"),
    STRIP_TOUCHPAD("strip_touchpad"),
    IIGS_KEYS("iigs_keys"),
    TOOLBAR_DRAG("toolbar_drag"),
    SAVE_REMINDER("save_reminder"),
    CONTINUE_PANEL("continue_panel"),

    // Disk library
    LIBRARY_AZ("library_az"),
    LIBRARY_FIND("library_find"),
    LIBRARY_BUILDING("library_building"),
    LIBRARY_UPDATE("library_update"),
    DRIVE_PADLOCK("drive_padlock"),

    // A game's title page
    PAGE_BOOT_MARK("page_boot_mark"),
    PAGE_BOOT_ASKS("page_boot_asks"),
    PAGE_DRIVES("page_drives"),
    PAGE_MOVE_TO_TITLE("page_move_to_title"),
    PAGE_NO_PICTURE("page_no_picture"),
    PAGE_START_PROGRAM("page_start_program"),
    PAGE_LOAD_SAVE("page_load_save"),
    PAGE_IIGS_ROM("page_iigs_rom"),
    ASIMOV_ZIP_KEPT("asimov_zip_kept"),

    // Save states
    SAVES_SELECT("saves_select"),
    SAVES_EXPORT("saves_export"),

    // Custom input editor
    EDITOR_ARRANGE("editor_arrange"),
    EDITOR_VIEW_SWITCH("editor_view_switch"),
    EDITOR_DRAG_ONTO_STRIP("editor_drag_onto_strip"),
    EDITOR_CHANGE_CONTROL("editor_change_control"),
    EDITOR_RENAME_KEY("editor_rename_key"),
    EDITOR_KEY_MODES("editor_key_modes"),
    EDITOR_SAVE("editor_save"),
    EDITOR_CONTROLLER_BUTTON("editor_controller_button"),
    EDITOR_CONTROLLER_GEAR("editor_controller_gear"),
    EDITOR_CONTROLLER_PRESS("editor_controller_press"),
    EDITOR_TOUCHPAD_GEAR("editor_touchpad_gear"),

    // Game screen, added later
    TOUCH_AND_CONTROLLER("touch_and_controller"),

    // Inside popups
    DIALOG_CHOOSE_DISK("dialog_choose_disk"),
    DIALOG_RENAME("dialog_rename"),
    DIALOG_START_PROGRAM("dialog_start_program"),
    DIALOG_PASTE_LONG_LINE("dialog_paste_long_line"),
    DIALOG_PICK_FILE("dialog_pick_file"),
    PROGRAMS_TAP_ICON("programs_tap_icon"),
    ASIMOV_DOWNLOAD("asimov_download"),

    // ROM setup
    ROM_PICK_FOLDER("rom_pick_folder"),
    ROM_NOT_USABLE("rom_not_usable"),
    ROM_IIGS_TWO("rom_iigs_two"),
    ROM_HELP("rom_help"),
    ROM_RESCAN("rom_rescan"),

    // PROGRAMS ON DISK
    PROGRAMS_ADD_FROM_DISK("programs_add_from_disk"),
    PROGRAMS_FILE_ICONS("programs_file_icons"),
    PROGRAMS_SAVE("programs_save"),

    // INPUT → WORDS
    WORDS_KEYS("words_keys"),
    WORDS_BAR_WORDS("words_bar_words"),
    WORDS_TAP_SCREEN("words_tap_screen"),
    WORDS_WHEEL("words_wheel"),
    WORDS_YOUR_WORD("words_your_word"),
    WORDS_LAYER_KEY("words_layer_key"),
    WORDS_LISTS("words_lists")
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
 */
enum class HintTarget(val layer: HintLayer) {
    // Game screen
    LEFT_STRIP(HintLayer.GAME),
    RIGHT_STRIP(HintLayer.GAME),
    /** The keyboard button by the drive lights. */
    KEYBOARD_BUTTON(HintLayer.GAME),
    VIEW_BUTTON(HintLayer.GAME),
    GAME_BUTTON(HintLayer.GAME),
    /** The D1 / D2 drive lights. */
    DRIVE_LIGHTS(HintLayer.GAME),
    SPEED_BADGE(HintLayer.GAME),
    /** The toolbar's command buttons, only while some are cut off. */
    TOOLBAR_COMMANDS(HintLayer.GAME),
    /** The Full keyboard's ◑ button. */
    FULL_OPACITY(HintLayer.GAME),
    /** The Apple II picture. */
    VIEWPORT(HintLayer.GAME),
    /** The IIgs picture's touchpad: only there while a IIgs runs. */
    IIGS_TOUCHPAD(HintLayer.GAME),
    /** The profile's first touchpad on a strip (INPUT → TOUCHSCREEN). */
    STRIP_TOUCHPAD(HintLayer.GAME),
    /** The Full keyboard's RESET key, with the IIgs's keys (OPTION for SA). */
    IIGS_RESET_KEY(HintLayer.GAME),
    CONTINUE_PANEL(HintLayer.GAME),
    /** The bar's wheel button, while it shows. */
    WORDS_WHEEL_BUTTON(HintLayer.GAME),
    /** The first word to tap in the bar. */
    WORDS_SUGGESTION(HintLayer.GAME),
    /** The first word of yours (dashed) in the bar. */
    WORDS_SAVED_WORD(HintLayer.GAME),
    /** The bar's book: the word lists. */
    WORDS_LISTS_BUTTON(HintLayer.GAME),
    /** The layer key (123 / KEYS / ABC) on the right strip, in WORDS and SPLIT. */
    LAYER_KEY(HintLayer.GAME),

    // Disk library
    LIBRARY_AZ(HintLayer.LIBRARY),
    LIBRARY_FIND(HintLayer.LIBRARY),
    /** The Asimov browser: the ⬇ of the first file not downloaded yet. */
    ASIMOV_DOWNLOAD(HintLayer.LIBRARY),
    /** The Asimov browser: the ZIP KEPT of the first zip kept whole (no disks in it). */
    ASIMOV_ZIP_KEPT(HintLayer.LIBRARY),

    // ROM setup
    /** SELECT FOLDER, while there's no folder and no bundled ROMs. */
    ROM_SELECT_FOLDER(HintLayer.ROM_SETUP),
    /** The first ROM that's MISSING, WRONG SIZE or WRONG HASH. */
    ROM_UNUSABLE_ROW(HintLayer.ROM_SETUP),
    /** The first IIgs ROM's row. */
    ROM_IIGS_ROW(HintLayer.ROM_SETUP),
    /** HELP › by the title: the online help's ROM section. */
    ROM_HELP_LINK(HintLayer.ROM_SETUP),
    /** RESCAN, once a folder is chosen. */
    ROM_RESCAN_BUTTON(HintLayer.ROM_SETUP),
    /** The "Reading your disks…" banner. */
    LIBRARY_BUILDING(HintLayer.LIBRARY),
    /** The "Folder changed. UPDATE" banner. */
    LIBRARY_UPDATE(HintLayer.LIBRARY),
    /** The write-protect padlock on the library's first drive row. */
    DRIVE_PADLOCK(HintLayer.LIBRARY),

    // A game's title page
    PAGE_BOOT(HintLayer.LIBRARY),
    /** The first ☆ BOOT on a disk row. */
    PAGE_BOOT_MARK(HintLayer.LIBRARY),
    /** The first disk row's first drive button. */
    PAGE_DRIVE(HintLayer.LIBRARY),
    /** The first MOVE TO TITLE. */
    PAGE_MOVE(HintLayer.LIBRARY),
    PAGE_PICTURE(HintLayer.LIBRARY),
    PAGE_START_PROGRAM(HintLayer.LIBRARY),
    PAGE_LOAD_SAVE(HintLayer.LIBRARY),
    /** A IIgs game's ROM row (AUTO / 03 / 01). */
    PAGE_IIGS_ROM(HintLayer.LIBRARY),

    // Save states
    SAVES_SELECT(HintLayer.SAVE_STATES),
    SAVES_EXPORT(HintLayer.SAVE_STATES),

    // Custom input editor
    EDITOR_ARRANGE(HintLayer.EDITOR),
    /** TOUCHSCREEN / CONTROLLER at the top of the palette. */
    EDITOR_VIEW_SWITCH(HintLayer.EDITOR),
    /** The palette's CONTROLS row (touchscreen view). */
    EDITOR_PALETTE_CONTROLS(HintLayer.EDITOR),
    /** The first control placed on a strip. */
    EDITOR_PLACED_CONTROL(HintLayer.EDITOR),
    /** A selected key's ✎. */
    EDITOR_PENCIL(HintLayer.EDITOR),
    /** NORMAL / ⇧ SHIFT / CTRL. */
    EDITOR_KEY_MODES(HintLayer.EDITOR),
    /** SAVE, once something has been changed. */
    EDITOR_SAVE(HintLayer.EDITOR),
    /** The controller view's A button. */
    EDITOR_CONTROLLER_BUTTON(HintLayer.EDITOR),
    /** The controller view's D-pad ⚙. */
    EDITOR_CONTROLLER_GEAR(HintLayer.EDITOR),
    /** The ⚙ of the profile's first touchpad on a strip. */
    EDITOR_TOUCHPAD_GEAR(HintLayer.EDITOR),

    // Inside popups
    /** The ▶ (likeliest) disk in BOOT's "which disk?" list. */
    DIALOG_LIKELY_DISK(HintLayer.DIALOG),
    DIALOG_ORIGINAL_NAME(HintLayer.DIALOG),
    DIALOG_PROGRAMS_ON_DISK(HintLayer.DIALOG),
    DIALOG_PASTE_WARNING(HintLayer.DIALOG),
    /** "Start … from which file?": the ● file, or the first when none is picked. */
    DIALOG_START_FILE(HintLayer.DIALOG),

    // PROGRAMS ON DISK (it covers the title page, so it counts as a popup)
    /** The first program in the disk's list (left pane). */
    PROGRAMS_DISK_ROW(HintLayer.DIALOG),
    /** The first ? or ! file icon on the card's list. */
    PROGRAMS_FILE_ICON(HintLayer.DIALOG),
    /** The first program's file icon, whatever it shows (✓, ! or ?). */
    PROGRAMS_FIRST_ICON(HintLayer.DIALOG),
    /** SAVE, once something has been changed. */
    PROGRAMS_SAVE(HintLayer.DIALOG)
}
