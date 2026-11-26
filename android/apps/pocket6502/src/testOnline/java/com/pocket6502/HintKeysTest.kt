package com.pocket6502

import com.rainbowdev.pocket.design.hints.HintCatalogs
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.ProcessLauncher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Hint keys are saved on the phone (hints_seen), so they must never change:
 * a changed key shows that hint again to everyone who has seen it, and a
 * reused one hides a new hint from everyone who saw the old one.
 *
 * - New hint: add its key to [EVER].
 * - Hint removed: move its key from [EVER]'s live part to [RETIRED] (it stays
 *   in [EVER]). Never delete a key from either list.
 *
 * Over each of the app's machines' catalogues, shared, family and online
 * library hints together, as the application builds them; in the asimov
 * flavour, whose catalogues have every hint.
 */
class HintKeysTest {
    @get:Rule val folder = TemporaryFolder()

    private val catalogs by lazy {
        val families = Pocket6502Families.create(folder.root, EngineProcesses(ProcessLauncher { null }))
        HintCatalogs(families.map { HintCatalogs.Family(it.machines.models, it.hints) }, OnlineFeature.hints).all
    }
    private val current by lazy { catalogs.flatMap { catalog -> catalog.map { it.seenKey } }.toSet() }

    @Test
    fun noTwoHintsShareAKey() {
        val shared = catalogs.flatMap { catalog -> catalog.groupBy { it.seenKey }.filterValues { it.size > 1 }.keys }.toSet()
        assertEquals("Hint keys used by more than one hint", emptySet<String>(), shared)
    }

    @Test
    fun everyKeyIsOneThatWasAddedOnPurpose() {
        val unknown = current - EVER
        assertTrue(
            "New or changed hint keys $unknown. A new hint: add its key to HintKeysTest.EVER. " +
                "A renamed one: put the old key back; changing it shows the hint again to everyone.",
            unknown.isEmpty()
        )
    }

    @Test
    fun noRetiredKeyIsUsedAgain() {
        val reused = current intersect RETIRED
        assertTrue(
            "Retired hint keys $reused are used again: anyone who saw the old hint would never see the new one. " +
                "Give it a new key.",
            reused.isEmpty()
        )
    }

    @Test
    fun aRemovedHintsKeyIsRetired() {
        val dropped = EVER - current - RETIRED
        assertTrue(
            "Hint keys $dropped are no longer used: move them to HintKeysTest.RETIRED so they're never reused.",
            dropped.isEmpty()
        )
    }

    private companion object {
        /** Every hint key there has ever been, in use or retired. Only ever added to. */
        val EVER = setOf(
            // 2026-10 (feat/hint-mode): the first hints
            "no_controller", "controller_mode", "split_padlock", "keyboard_button", "full_keys_hidden",
            "full_opacity", "viewport_resize", "write_protect", "quick_swap", "speed_badge",
            "save_reminder", "continue_panel",
            "library_az", "library_find", "library_building", "library_update", "drive_padlock",
            "page_boot_mark", "page_boot_asks", "page_drives", "page_move_to_title", "page_no_picture", "page_rom_choice", "rom_choices",
            "page_start_program", "page_load_save",
            "saves_select", "saves_export", "editor_arrange",
            "dialog_choose_disk", "dialog_rename", "dialog_start_program", "dialog_paste_long_line",
            "programs_add_from_disk", "programs_file_icons", "programs_save",
            "editor_view_switch", "editor_drag_onto_strip", "editor_change_control", "editor_rename_key",
            "editor_key_modes", "editor_save", "editor_controller_button", "editor_controller_gear",
            "editor_controller_press", "touch_and_controller", "dialog_pick_file", "programs_tap_icon", "asimov_download", "toolbar_drag",
            "rom_pick_folder", "rom_not_usable", "rom_help", "rom_rescan",
            // 2026-11 (feat/voice-input): INPUT → WORDS
            "words_keys", "words_tap_screen", "words_spell", "words_hold_key", "words_wheel",
            "words_your_word", "words_bar_words",
            // 2026-11 (SPLIT v2): SPLIT's strips became layers of keys
            "split_keys", "split_layer_key",
            // 2026-11: WORDS's layer key (123 / KEYS / ABC)
            "words_layer_key",
            // 2026-11 (feat/iigs-kegs): a real mouse over the IIgs picture
            "mouse_on_picture",
            // 2026-11 (feat/iigs-kegs): the IIgs touchpad, keys and ROM row; a zip kept whole
            "iigs_touchpad", "iigs_keys", "page_iigs_rom", "asimov_zip_kept",
            // 2026-11 (feat/iigs-kegs): strip touchpads, their ⚙, the two IIgs ROMs
            "strip_touchpad", "editor_touchpad_gear", "rom_iigs_two",
            // 2026-11 (feat/iigs-kegs): WORDS's word lists (the bar's book)
            "words_lists",
            // 2026-11 (feat/shared-modules): the file list's RENAME and DELETE
            "library_list", "list_hold_to_select", "list_selected",
            // 2026-11 (feat/sound-and-profile-hint): the grid's DELETE, as the list's
            "grid_hold_to_select", "grid_selected",
            // 2026-11 (feat/commodore-family): the C64's texts for shared hints, seen apart from the Apple's
            "words_layer_key.c64", "words_lists.c64", "mouse_on_picture.c64", "rom_help.c64",
            "dialog_paste_long_line.c64",
            // 2026-11 (feat/commodore-family): the C64's strip touchpad, which paddles drive too
            "strip_touchpad.c64",
            // 2026-11 (feat/commodore-family): the strips' DIAL, which turns the C64's paddles
            "strip_dial",
            // 2026-11 (feat/c64-game-profiles): the tape deck in its light's menu, a fire button's ⚙ (TURBO)
            "c64_tape_deck", "c64_tape_keys", "editor_fire_gear",
            // 2026-11: SPLIT's and WORDS's letter layouts (the layer key held)
            "letter_layouts",
            // 2026-11 (feat/c64-petscii): a modifier held to lock, on SPLIT and the Full keyboard
            "hold_to_lock",
            // 2026-11: TOUCHSCREEN and CONTROLLER play INPUT → PROFILES' profile
            "profile_choice",
            // 2026-11 (feat/c64-game-profiles): a strip control whose stick, mouse or paddles aren't plugged in
            "c64_joystick_unplugged", "c64_mouse_unplugged", "c64_paddles_unplugged",
            // 2026-11 (feat/atari-family): the Atari's texts for the shared hints, and its unplugged joystick
            "words_layer_key.atari", "words_lists.atari", "strip_touchpad.atari", "mouse_on_picture.atari",
            "rom_help.atari", "dialog_paste_long_line.atari", "atari_joystick_unplugged",
            // 2026-11 (feat/atari-family): the Atari's tape recorder in its light's menu
            "atari_tape_deck", "atari_tape_keys",
            // 2026-11 (feat/atari-family): the strips' DIAL when no joystick port has the Atari's paddles
            "atari_paddles_unplugged",
            // 2026-11 (feat/atari-family): the game page's MODEL/ROM line, for every machine
            "page_starts_on",
            // 2026-11 (feat/atarimania-library): a strip joystick's ⚙
            "editor_joystick_gear",
            // 2026-11-24 (feat/apple-catalog-models): the game page's box, SYS and AUTO explained, ROM in it
            "page_starts_on_sys_auto",
            // 2026-11-24 (feat/amiga-family): the Amiga's texts for the shared hints, and its unplugged joystick
            "words_layer_key.amiga", "words_lists.amiga", "strip_touchpad.amiga", "mouse_on_picture.amiga",
            "dialog_paste_long_line.amiga", "amiga_joystick_unplugged",
            // 2026-11-25 (feat/next-release): the line under ▶ BOOT, AUTO explained without SYS
            "page_boot_starts_on",
            // 2026-11-27 (feat/next-release): SELECT's hint says holding a save ticks it too
            "saves_select_hold"
        )

        /** Keys of hints that were removed: never to be used again. Only ever added to. */
        val RETIRED = setOf(
            // 2026-11: WORDS got a key per letter, so no NEXT and no holding a big key
            "words_spell", "words_hold_key",
            // 2026-11: SPLIT's strips have no camera, so nothing to unlock, scroll or zoom
            "split_padlock",
            // 2026-11-20 (feat/atari-family): the Atari has no mouse, so its catalogue has no mouse hints
            "strip_touchpad.atari", "mouse_on_picture.atari",
            // 2026-11-22: ROM SETUP's HELP hint is one text for every machine, under the bare key
            "rom_help.c64", "rom_help.atari",
            // 2026-11-22: the ROM choice hints are shared, for any machine with ROMs to choose from
            "page_iigs_rom", "rom_iigs_two",
            // 2026-11-24 (feat/apple-catalog-models): the box's two hints are one, which explains SYS and AUTO
            "page_starts_on", "page_rom_choice",
            // 2026-11-25: MORE THAN ONE MACHINE (on test builds only): the STARTS ON box keeps one hint
            "page_machine_choice",
            // 2026-11-25 (feat/next-release): the box's SYS and AUTO hint, now the line under ▶ BOOT's
            "page_starts_on_sys_auto",
            // 2026-11-27: SELECT's hint, reworded to say holding a save ticks it (saves_select_hold)
            "saves_select"
        )
    }
}
