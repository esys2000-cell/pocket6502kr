package com.rainbowdev.pocket.commodore

import android.content.Context
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.LibretroEngine
import com.rainbowdev.pocket.ui.FamilyOwners
import com.rainbowdev.pocket.ui.MachineFamily
import com.rainbowdev.pocket.ui.NoFamilyScreens
import java.io.File

/**
 * The Commodore family (C64, C64 NTSC, C64C) as a [MachineFamily]: its
 * parts, wired. Nothing stored yet, so no upgrades; no start steps and no
 * screens of its own.
 */
object CommodoreFamily {
    /** [processes]: the app's one [EngineProcesses], shared by its libretro families. */
    fun create(context: Context, processes: EngineProcesses): MachineFamily {
        val folder = File(context.filesDir, "c64")
        return family(processes, gameFolder = File(folder, "game"), saveFolder = File(folder, "saves"))
    }

    internal fun family(processes: EngineProcesses, gameFolder: File, saveFolder: File) = MachineFamily(
        id = "commodore",
        models = C64Model.CATALOG,
        slots = C64Slots.ALL,
        createEngine = { LibretroEngine(C64Machine(), processes, gameFolder, saveFolder) },
        settings = FamilySettings(modelKey = "c64_model"),
        startFrame = C64Machine().frameSize(C64Model.DEFAULT, showBorder = true),
        roms = C64Roms.catalog,
        saveUpgrades = emptyList(),
        games = C64Library.rules,
        programs = C64Library.readers,
        wordLists = C64WordLists.ALL,
        hints = C64Hints.FAMILY,
        librarySnapshotUpgrades = emptyList(),
        createOwners = { FamilyOwners(startSteps = emptyList(), screens = NoFamilyScreens) }
    )
}
