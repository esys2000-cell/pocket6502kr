package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.family.FamilyLibrary
import com.rainbowdev.pocket.family.FamilyMachines
import com.rainbowdev.pocket.family.FamilyOwners
import com.rainbowdev.pocket.family.MachineFamily
import com.rainbowdev.pocket.family.NoFamilyScreens
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.LibretroEngine
import java.io.File

/**
 * The Amiga family (the A500 and the A1200) as a [MachineFamily]: its
 * parts, wired. Each model needs its Kickstart ([AmigaRoms]); nothing
 * stored yet, so no upgrades; no start steps and no screens of its own.
 */
object AmigaFamily {
    /**
     * The oldest Android it runs on: Android 9 (API 28). Amiberry's core
     * needs bionic's `iconv` and `forkpty`, which came then (AM-d); an app
     * leaves the family out on older phones.
     */
    const val MINIMUM_ANDROID = 28

    /**
     * [filesDir]: the app's own files folder. [processes]: the app's one
     * [EngineProcesses], shared by its libretro families.
     */
    fun create(filesDir: File, processes: EngineProcesses): MachineFamily {
        val folder = File(filesDir, "amiga")
        val gameFolder = File(folder, "game")
        val saveFolder = File(folder, "saves")
        return MachineFamily(
            id = "amiga",
            // Its own heading in SYS → MODEL, apart from the C64's COMMODORE.
            maker = "AMIGA",
            machines = FamilyMachines(
                models = AmigaModel.CATALOG,
                slots = AmigaSlots.ALL,
                roms = AmigaRoms.catalog,
                startFrame = AmigaMachine().frameSize(AmigaModel.DEFAULT),
                createEngine = { LibretroEngine(AmigaMachine(), processes, gameFolder, saveFolder) },
                powerOnFronts = AmigaStartKeyboard
            ),
            library = FamilyLibrary(games = AmigaLibrary.rules, programs = emptyList(), snapshotUpgrades = emptyList()),
            hints = AmigaHints.FAMILY,
            wordLists = emptyList(),
            saveUpgrades = emptyList(),
            createOwners = { FamilyOwners(startSteps = emptyList(), screens = NoFamilyScreens) }
        )
    }
}
