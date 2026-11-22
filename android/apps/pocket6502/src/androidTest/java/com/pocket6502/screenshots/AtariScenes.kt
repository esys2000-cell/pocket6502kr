package com.pocket6502.screenshots

import com.rainbowdev.pocket.atari.AtariModel
import com.rainbowdev.pocket.atari.AtariPortDevice
import com.rainbowdev.pocket.atari.AtariPorts
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.ui.AppSettings

/**
 * The Atari's shots (docs/help/atari-8-bit.md), from the games in the disk
 * folder's [FOLDER] subfolder. Their names all start `atari-`, so
 * `screenshots.bat atari` takes them alone. The game shots are for the
 * Atari's Play store listing too, so they show a game playing.
 */
internal object AtariScenes {
    val scenes = listOf(
        // Bruce Lee playing, with the Joystick profile: the digital stick's compass arrows.
        scene("atari-01-joystick") {
            launch {
                onTheAtari()
                machine.fastLoading = true
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AtariModel.DEFAULT.keyboard, JOYSTICK_PROFILE)
            }
            boot("Bruce", waitMs = GAME_START_MS, folder = FOLDER)
            shot("atari-01-joystick")
        },
        // The Full keyboard over BASIC's READY prompt, see-through enough to show it.
        scene("atari-02-keyboard") {
            launch {
                onTheAtari()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseFull()
                input.fullKeyboardOpacityPercent = KEYBOARD_OPACITY_PERCENT
            }
            startEmpty()
            shot("atari-02-keyboard")
        },
        // SYS over BASIC's READY prompt (FAST LOADING, CONTROLLER PORTS, ROMS BUILT IN),
        // its CONTROLLER PORTS page, then ROM SETUP at the ATARI 8-BIT section.
        scene("atari-03-sys-menu", "atari-04-controller-ports", "atari-05-rom-setup") {
            launch { onTheAtari() }
            startEmpty()
            tap("SYS")
            shot("atari-03-sys-menu")
            tap(AtariPorts.XL.title)
            shot("atari-04-controller-ports")
            back()
            tap("SYS")
            tap("ROMS")
            scrollTo(LAST_ROM, listHolding("APPLE II")) ?: throw TourError("no $LAST_ROM in ROM SETUP")
            shot("atari-05-rom-setup")
            back()
        },
        // Super Breakout with PADDLES in PORT 1 and the Paddles profile's DIAL.
        scene("atari-06-paddles") {
            launch {
                onTheAtari()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AtariModel.DEFAULT.keyboard, PADDLES_PROFILE)
                machine.setControlPorts(AtariPorts.XL.default.with(0, PortOccupant.Device(AtariPortDevice.PADDLES)))
            }
            boot("Super Breakout", waitMs = GAME_START_MS, folder = FOLDER)
            shot("atari-06-paddles")
        },
        // Tass Times in Tonetown's page: its two sides, and the box saying what BOOT starts it on.
        scene("atari-07-title-page") {
            launch { onTheAtari() }
            ejectAll()
            openTitle("Tass Times", folder = FOLDER)
            shot("atari-07-title-page")
        },
        // START A PROGRAM on the DOS 2 test disk, whose card is named after its two programs.
        scene("atari-08-start-program") {
            launch { onTheAtari() }
            ejectAll()
            openTitle("DOSPACK", shown = "First · Reader", folder = FOLDER)
            tap("▶ START A PROGRAM")
            shot("atari-08-start-program")
            tap("CANCEL")
        },
        // The Atarimania library at the letter H, Hacker in its first rows: each game's title, year and publisher.
        scene("atari-09-atarimania") {
            launch { onTheAtari() }
            openLibrary()
            tap(ATARIMANIA)
            waitFor("ATARIMANIA")
            tap(ATARIMANIA_LETTER)
            waitFor(ATARIMANIA_GAME)
            shot("atari-09-atarimania")
            back()
        }
    )

    /** The 130XE, the Atari's first model, the one the help's shots show. */
    private fun AppSettings.onTheAtari() = machine.setModel(AtariModel.DEFAULT)

    /** The Atari started with nothing in, at BASIC's READY prompt. */
    private fun TourDriver.startEmpty() {
        ejectAll()
        // A cartridge, program or tape goes out only at the next start.
        tap("SYS")
        tap("RESET")
        waitForScreenText("READY", READY_MS)
    }

    /** The disk folder's subfolder with the phone's Atari games. */
    private const val FOLDER = "ATARI"
    private const val JOYSTICK_PROFILE = "game-joystick-atari"
    private const val PADDLES_PROFILE = "game-paddles-atari"
    /** ROM SETUP's last Atari ROM: scrolled to, the Atari's section shows whole. */
    private const val LAST_ROM = "ATARIBAS.ROM"
    /**
     * The online library's button, and a letter in view when it opens (A to J)
     * whose list has a game Atari players know near its top.
     */
    private const val ATARIMANIA = "Atarimania (Atari)"
    private const val ATARIMANIA_LETTER = "H"
    private const val ATARIMANIA_GAME = "Hacker"
    private const val GAME_START_MS = 20_000L
    private const val KEYBOARD_OPACITY_PERCENT = 45
    private const val READY_MS = 15_000L
}
