package com.pocket6502.screenshots

import com.rainbowdev.pocket.commodore.C64Model
import com.rainbowdev.pocket.commodore.C64PortDevice
import com.rainbowdev.pocket.commodore.C64Slots
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.ui.AppSettings

/**
 * The C64's shots (docs/help/commodore-64.md), from the games in the disk
 * folder's [FOLDER] subfolder. Their names all start `c64-`, so
 * `screenshots.bat c64` takes them alone.
 */
internal object C64Scenes {
    val scenes = listOf(
        // Old Tower with the Joystick profile on the strips; FAST LOADING so its load is quick.
        scene("c64-01-joystick") {
            launch {
                onTheC64()
                machine.fastLoading = true
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(C64Model.C64.keyboard, JOYSTICK_PROFILE)
            }
            boot("Old Tower", waitMs = GAME_START_MS, folder = FOLDER)
            shot("c64-01-joystick")
        },
        // The Full keyboard over BASIC's READY prompt, see-through enough to show it.
        scene("c64-02-keyboard") {
            launch {
                onTheC64()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseFull()
                input.fullKeyboardOpacityPercent = KEYBOARD_OPACITY_PERCENT
            }
            startEmpty()
            shot("c64-02-keyboard")
        },
        // Edge of Disgrace loading from drive 8 at the C64's own speed: the pill's 8 lit.
        scene("c64-03-drive-lights") {
            launch { onTheC64() }
            boot("Edge of Disgrace", waitMs = DISK_LOADING_MS, folder = FOLDER)
            shot("c64-03-drive-lights", crop = toolbarBounds())
        },
        // SYS over BASIC's READY prompt (FAST LOADING among its rows), its MODEL and
        // CONTROL PORTS pages, then ROM SETUP at the COMMODORE 64 section.
        scene("c64-04-sys-menu", "c64-05-model", "c64-06-control-ports", "c64-07-rom-setup") {
            launch { onTheC64() }
            startEmpty()
            tap("SYS")
            shot("c64-04-sys-menu")
            tap("MODEL")
            shot("c64-05-model")
            tap("<  SYSTEM")
            tap(C64Model.PORTS.title)
            shot("c64-06-control-ports")
            back()
            tap("SYS")
            tap("ROMS")
            scrollTo(LAST_ROM, listHolding("APPLE II")) ?: throw TourError("no $LAST_ROM in ROM SETUP")
            shot("c64-07-rom-setup")
            back()
        },
        // Arkanoid with PADDLES in CONTROL PORT 1 and the Paddles profile's DIAL.
        scene("c64-08-paddles") {
            launch {
                onTheC64()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(C64Model.C64.keyboard, PADDLES_PROFILE)
                machine.setControlPorts(C64Model.PORTS.default.with(0, PortOccupant.Device(C64PortDevice.PADDLES)))
            }
            // A save puts back the ports it was made with; PADDLES above is for a BOOT.
            resumeOrBoot("ARKANOI", bootWaitMs = ARKANOID_START_MS, group = C64Model.GROUP, folder = FOLDER)
            shot("c64-08-paddles")
        },
        // Split at BASIC's READY prompt (docs/help/input.md#modifiers): CTRL held
        // alone until it locks (its bar), then SHF tapped, waiting for a key (its dot).
        scene("c64-09-modifier-lock") {
            launch { onTheC64() }
            startEmpty()
            hold("CTRL")
            tap("SHF")
            shot("c64-09-modifier-lock")
        },
        // The test tape loaded (docs/help/commodore-64.md#tape-deck): PLAY still down,
        // the counter where the load left it, the tapes in the folder below.
        scene("c64-10-tape-deck") {
            launch {
                onTheC64()
                machine.fastLoading = true
            }
            boot(TAPE, waitMs = TAPE_LOADED_MS, folder = FOLDER)
            waitForScreenText("PART ONE", READY_MS)
            tap(C64Slots.TAPE.label)
            waitForDesc("PLAY, down")
            shot("c64-10-tape-deck")
        },
        // The Joystick profile in the editor, FIRE's ⚙ tapped and TURBO switched on.
        scene("45-fire-settings") {
            launch {
                onTheC64()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(C64Model.C64.keyboard, JOYSTICK_PROFILE)
            }
            editActiveBuiltIn()
            tapDesc("Fire button settings")
            tap("TURBO")
            waitFor("RATE")
            shot("45-fire-settings")
        }
    )

    /** The PAL C64, the model the help's shots show. */
    private fun AppSettings.onTheC64() = machine.setModel(C64Model.C64)

    /** The C64 started with its drives empty, at BASIC's READY prompt. */
    private fun TourDriver.startEmpty() {
        ejectAll()
        // A tape, cartridge or program goes out only at the next start.
        tap("SYS")
        tap("RESET")
        waitForScreenText("READY.", READY_MS)
    }

    /** The disk folder's subfolder with the phone's C64 games. */
    private const val FOLDER = "C64GAMES"
    private const val JOYSTICK_PROFILE = "game-joystick-c64"
    /**
     * TAPE-DECK-TEST.tap, a two-program test tape (`TestMedia.tap`) in the C64
     * games' folder, found by a word its card's title keeps however the
     * library tidies the file name.
     */
    private const val TAPE = "DECK"
    /** With FAST LOADING, the first program is in well inside this. */
    private const val TAPE_LOADED_MS = 20_000L
    private const val PADDLES_PROFILE = "game-paddles-c64"
    /** ROM SETUP's last C64 ROM: scrolled to, the C64's section shows whole. */
    private const val LAST_ROM = "dos1541ii-251968-03.bin"
    private const val GAME_START_MS = 25_000L
    /** Without a save: Arkanoid shows only colour bars at 25 s (2026-11-12). */
    private const val ARKANOID_START_MS = 60_000L
    private const val KEYBOARD_OPACITY_PERCENT = 45
    /** Long enough for the load to start, short of its end. */
    private const val DISK_LOADING_MS = 5_000L
    private const val READY_MS = 15_000L
}
