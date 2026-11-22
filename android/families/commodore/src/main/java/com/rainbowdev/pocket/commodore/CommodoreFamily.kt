package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.family.FamilyLibrary
import com.rainbowdev.pocket.family.FamilyMachines
import com.rainbowdev.pocket.family.FamilyOwners
import com.rainbowdev.pocket.family.MachineFamily
import com.rainbowdev.pocket.family.NoFamilyScreens
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.LibretroEngine
import java.io.File

/**
 * The Commodore family (C64, C64 NTSC, C64C) as a [MachineFamily]: its
 * parts, wired. Nothing stored yet, so no upgrades; no start steps and no
 * screens of its own.
 */
object CommodoreFamily {
    /**
     * [filesDir]: the app's own files folder. [processes]: the app's one
     * [EngineProcesses], shared by its libretro families.
     */
    fun create(filesDir: File, processes: EngineProcesses): MachineFamily {
        val folder = File(filesDir, "c64")
        val gameFolder = File(folder, "game")
        val saveFolder = File(folder, "saves")
        return MachineFamily(
            id = "commodore",
            maker = "COMMODORE",
            machines = FamilyMachines(
                models = C64Model.CATALOG,
                slots = C64Slots.ALL,
                roms = C64Roms.catalog,
                startFrame = C64Machine().frameSize(C64Model.DEFAULT),
                createEngine = { LibretroEngine(C64Machine(), processes, gameFolder, saveFolder) },
                powerOnFronts = C64PowerOnFronts
            ),
            library = FamilyLibrary(games = C64Library.rules, programs = listOf(C64Programs), snapshotUpgrades = emptyList()),
            hints = C64Hints.FAMILY,
            wordLists = C64WordLists.ALL,
            saveUpgrades = emptyList(),
            createOwners = { FamilyOwners(startSteps = emptyList(), screens = NoFamilyScreens) }
        )
    }
}
