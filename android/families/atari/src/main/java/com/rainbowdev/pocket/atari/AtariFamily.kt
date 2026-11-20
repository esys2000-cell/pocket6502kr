package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.family.FamilyLibrary
import com.rainbowdev.pocket.family.FamilyMachines
import com.rainbowdev.pocket.family.FamilyOwners
import com.rainbowdev.pocket.family.MachineFamily
import com.rainbowdev.pocket.family.NoFamilyScreens
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.LibretroEngine
import com.rainbowdev.pocket.roms.RomCatalog
import java.io.File

/**
 * The Atari 8-bit family (the 800XL, the 130XE and the 400/800) as a
 * [MachineFamily]: its parts, wired. Its OS and BASIC are built into the
 * core, so it has no ROMs to set up; nothing stored yet, so no upgrades; no
 * start steps and no screens of its own.
 */
object AtariFamily {
    /**
     * [filesDir]: the app's own files folder. [processes]: the app's one
     * [EngineProcesses], shared by its libretro families.
     */
    fun create(filesDir: File, processes: EngineProcesses): MachineFamily {
        val folder = File(filesDir, "atari8")
        val gameFolder = File(folder, "game")
        val saveFolder = File(folder, "saves")
        return MachineFamily(
            id = "atari",
            maker = "ATARI",
            machines = FamilyMachines(
                models = AtariModel.CATALOG,
                slots = AtariSlots.ALL,
                roms = RomCatalog(emptyList()),
                startFrame = AtariMachine().frameSize(AtariModel.DEFAULT),
                createEngine = { LibretroEngine(AtariMachine(), processes, gameFolder, saveFolder) },
                powerOnFronts = AtariFronts
            ),
            // It reads no disk system's programs yet (AtariModel.startsPrograms).
            library = FamilyLibrary(games = AtariLibrary.rules, programs = emptyList(), snapshotUpgrades = emptyList()),
            hints = AtariHints.FAMILY,
            wordLists = AtariWordLists.ALL,
            saveUpgrades = emptyList(),
            createOwners = { FamilyOwners(startSteps = emptyList(), screens = NoFamilyScreens) }
        )
    }
}
