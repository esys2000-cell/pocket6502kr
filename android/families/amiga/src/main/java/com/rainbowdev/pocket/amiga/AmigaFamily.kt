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
            library = FamilyLibrary(games = AmigaLibrary.rules, programs = listOf(AmigaWhdloadPrograms), snapshotUpgrades = emptyList()),
            hints = AmigaHints.FAMILY,
            wordLists = AmigaWordLists.ALL,
            saveUpgrades = emptyList(),
            createOwners = { FamilyOwners(startSteps = emptyList(), screens = NoFamilyScreens) }
        )
    }
}
