package com.pocket6502.apple

import com.pocket6502.apple.core.APPLEWIN_FRAME
import com.pocket6502.apple.core.AppSystemDiskStore
import com.pocket6502.apple.core.AppleEngines
import com.pocket6502.apple.core.AppleLibrary
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleProgramStartStep
import com.pocket6502.apple.core.AppleRoms
import com.pocket6502.apple.core.AppleSaves
import com.pocket6502.apple.core.AppleSlots
import com.pocket6502.apple.core.IigsSystemDiskStarter
import com.pocket6502.apple.core.IigsSystemDiskStep
import com.pocket6502.apple.core.KegsBridge
import com.pocket6502.apple.core.SystemDiskScreen
import com.pocket6502.apple.ui.AppleScreens
import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.family.FamilyLibrary
import com.rainbowdev.pocket.family.FamilyMachines
import com.rainbowdev.pocket.family.FamilyOwners
import com.rainbowdev.pocket.family.FamilyWiring
import com.rainbowdev.pocket.family.MachineFamily
import java.io.File

/** The Apple II family (II, II Plus, IIe, IIe Enhanced, IIgs) as a [MachineFamily]: its parts, wired. */
object AppleFamily {
    /** [filesDir]: the app's own files folder. */
    fun create(filesDir: File): MachineFamily {
        // The app's one IIgs engine, with its own files (config.kegs with battery
        // RAM, kegs.log). libkegs.so isn't loaded until the IIgs first starts.
        val engines = AppleEngines(KegsBridge(File(filesDir, "kegs")))
        return MachineFamily(
            id = "apple",
            maker = "APPLE",
            machines = FamilyMachines(
                models = AppleModel.CATALOG,
                slots = AppleSlots.ALL,
                roms = AppleRoms.catalog,
                startFrame = APPLEWIN_FRAME,
                createEngine = engines::switch
            ),
            library = FamilyLibrary(
                games = AppleLibrary.rules,
                programs = listOf(AppleLibrary.programs),
                snapshotUpgrades = AppleLibrary.snapshotUpgrades
            ),
            hints = AppleHints.FAMILY,
            wordLists = AppleWordLists.ALL,
            saveUpgrades = AppleSaves.upgrades,
            settings = FamilySettings(soundCardVolumeKey = "mockingboard_volume_percent"),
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
