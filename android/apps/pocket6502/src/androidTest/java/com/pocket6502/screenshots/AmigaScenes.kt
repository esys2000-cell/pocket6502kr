package com.pocket6502.screenshots

import com.rainbowdev.pocket.amiga.AmigaKeyboard
import com.rainbowdev.pocket.amiga.AmigaModel
import com.rainbowdev.pocket.amiga.AmigaPorts
import com.rainbowdev.pocket.amiga.AmigaRoms
import com.rainbowdev.pocket.amiga.AmigaWordLists
import com.rainbowdev.pocket.input.InputSelection
import com.rainbowdev.pocket.ui.AppSettings

/**
 * The Amiga's shots (docs/help/amiga.md), from the games in the disk
 * folder's [FOLDER] subfolder (Speedball 2; PacmanTwins.lha, a WHDLoad
 * game with two icons, made from jotd666's Pacman 500). Their names all
 * start `amiga-`, so `screenshots.bat amiga` takes them alone. The Amiga has no text screen
 * to wait on, so a start waits its time.
 */
internal object AmigaScenes {
    val scenes = listOf(
        // Speedball 2, with the Joystick profile: the digital stick's compass arrows.
        // A click (a tap on the picture, the mouse in PORT 1) gets past the disk's intro, which loops until one, to the game's own screens.
        scene("amiga-01-joystick") {
            launch {
                onTheAmiga()
                machine.fastLoading = true
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseTouchscreen()
                controls.setActiveCustomProfileId(AmigaKeyboard, JOYSTICK_PROFILE)
            }
            boot(GAME, waitMs = GAME_START_MS, folder = FOLDER)
            tapPicture(settleMs = PAST_INTRO_MS)
            shot("amiga-01-joystick")
        },
        // The Full keyboard over Kickstart's insert-disk picture, see-through enough to show it.
        scene("amiga-02-keyboard") {
            launch {
                onTheAmiga()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseFull()
                input.fullKeyboardOpacityPercent = KEYBOARD_OPACITY_PERCENT
            }
            startEmpty()
            shot("amiga-02-keyboard")
        },
        // SYS over Kickstart's picture (FAST LOADING, CONTROL PORTS MOUSE · JOY, ROMS),
        // its CONTROL PORTS page, then ROM SETUP at the Amiga's section.
        scene("amiga-03-sys-menu", "amiga-04-control-ports", "amiga-05-rom-setup") {
            launch { onTheAmiga() }
            startEmpty()
            tap("SYS")
            shot("amiga-03-sys-menu")
            tap(AmigaPorts.PORTS.title)
            shot("amiga-04-control-ports")
            back()
            tap("SYS")
            tap("ROMS")
            scrollTo(LAST_ROM, listHolding("APPLE II")) ?: throw TourError("no $LAST_ROM in ROM SETUP")
            shot("amiga-05-rom-setup")
            back()
        },
        // WORDS' book over Kickstart's picture, AMIGADOS switched on beside English.
        scene("amiga-06-word-lists") {
            launch {
                onTheAmiga()
                input.inputSelection = InputSelection.FIRST_LAUNCH.chooseWords()
            }
            startEmpty()
            tapDesc("Word lists")
            tap(AmigaWordLists.AMIGADOS.label)
            shot("amiga-06-word-lists")
        },
        // A WHDLoad game with two icons (PacmanTwins.lha, its card Pacman Twins): BOOT asks which program, by the icons' names.
        scene("amiga-07-boot-asks") {
            launch { onTheAmiga() }
            ejectAll()
            openTitle(WHDLOAD_TWINS, folder = FOLDER)
            tap("▶ BOOT")
            waitFor(BOOT_ASKS)
            shot("amiga-07-boot-asks")
            tap("CANCEL")
        }
    )

    /** The A500, the Amiga's first model, the one the help's shots show. */
    private fun AppSettings.onTheAmiga() = machine.setModel(AmigaModel.DEFAULT)

    /** The Amiga started with no disk in: Kickstart's insert-disk picture. */
    private fun TourDriver.startEmpty() {
        ejectAll()
        tap("SYS")
        tap("RESET", settleMs = KICKSTART_MS)
    }

    /** The disk folder's subfolder with the phone's Amiga games. */
    private const val FOLDER = "AMIGA"
    /** Speedball 2's card, as the library names speedball2.adf. */
    private const val GAME = "Speedball"
    private const val JOYSTICK_PROFILE = "game-joystick-amiga"
    /** ROM SETUP's last Amiga file, its Kickstart tables: scrolled to, the Kickstarts and SUPPORT FILES show. */
    private val LAST_ROM = AmigaRoms.KICKSTART_TABLES.canonicalName
    /** A WHDLoad game with two WHDLoad icons (Pacman 500, its icon and a second): BOOT asks between them. */
    private const val WHDLOAD_TWINS = "Pacman Twins"
    private const val BOOT_ASKS = "Which program do you want to start?"
    private const val GAME_START_MS = 30_000L
    /**
     * From the click to Speedball 2's own screens, FAST LOADING on: timed on
     * the PC's PUAE at 50 frames a second (the click at 30 s, the loading to
     * 48 s, the makers' names to 66 s, the title 68 to 72 s, then the arena's
     * story). On the phone it lands a little later, on the arena.
     */
    private const val PAST_INTRO_MS = 40_000L
    private const val KEYBOARD_OPACITY_PERCENT = 45
    /** Kickstart 1.3's checks and its insert-disk picture. */
    private const val KICKSTART_MS = 6_000L
}
