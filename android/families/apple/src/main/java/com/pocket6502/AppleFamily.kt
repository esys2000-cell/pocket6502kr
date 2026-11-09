package com.pocket6502

import android.content.Context
import com.pocket6502.core.AppSystemDiskStore
import com.pocket6502.core.AppleEngines
import com.pocket6502.core.AppleLibrary
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleProgramStartStep
import com.pocket6502.core.AppleRoms
import com.pocket6502.core.AppleSaves
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.AppleWinBridge
import com.pocket6502.core.IigsSystemDiskStarter
import com.pocket6502.core.IigsSystemDiskStep
import com.pocket6502.core.KegsBridge
import com.pocket6502.core.SystemDiskScreen
import com.pocket6502.core.VideoMode
import com.pocket6502.ui.AppleScreens
import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.FamilyTerms
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.ui.FamilyOwners
import com.rainbowdev.pocket.ui.FamilyWiring
import com.rainbowdev.pocket.ui.MachineFamily
import java.io.File

/** The Apple II family (II, II Plus, IIe, IIe Enhanced, IIgs) as a [MachineFamily]: its parts, wired. */
object AppleFamily {
    /** How the shared texts name it. */
    val TERMS = FamilyTerms(machine = "Apple", machineInFull = "Apple II")

    fun create(context: Context): MachineFamily {
        // The IIgs's own files (config.kegs with battery RAM, kegs.log).
        // Only a path: libkegs.so isn't loaded until the IIgs first starts.
        KegsBridge.dataDirectory = File(context.filesDir, "kegs").absolutePath
        return MachineFamily(
            id = "apple",
            models = AppleModel.CATALOG,
            slots = AppleSlots.ALL,
            createEngine = AppleEngines::switch,
            terms = TERMS,
            settings = FamilySettings(
                modelKey = "apple_model",
                soundCardVolumeKey = "mockingboard_volume_percent",
                defaultVideoMode = VideoMode.DEFAULT
            ),
            startFrame = AppleWinBridge.FRAME,
            roms = AppleRoms.catalog,
            saves = AppleSaves.codec,
            games = AppleLibrary.rules,
            programs = AppleLibrary.programs,
            wordLists = AppleWordLists.ALL,
            librarySnapshots = AppleLibrary.snapshots,
            createOwners = ::owners
        )
    }

    /**
     * The IIgs System disk (IIGS_DESIGN.md section 7): put in D1 before a
     * start when a game needs it, asked for, and the GS/OS row; then
     * START A PROGRAM's step.
     */
    private fun owners(wiring: FamilyWiring): FamilyOwners = with(wiring) {
        val starter = IigsSystemDiskStarter(drives, AppSystemDiskStore(context), AppLog.android("IigsSystemDisk"))
        val screen = SystemDiskScreen(ui, currentModel, starter, machine, startAgain)
        FamilyOwners(
            startSteps = listOf(IigsSystemDiskStep(starter, screen, ui, display), AppleProgramStartStep(drives)),
            screens = AppleScreens(screen, machine, scope)
        )
    }
}
