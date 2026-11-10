package com.rainbowdev.pocket.core

/**
 * The ROM side of a boot, as the machine code sees it (the ROM module's
 * screen in the app; a fake in tests). Only core types cross it: the ROM code depends on
 * core, not the other way round.
 */
interface BootRoms {
    /**
     * Re-imports the ROMs from the user's ROM folder and shows the outcome;
     * whether booting [model] with media in [withMedia] can go ahead.
     */
    suspend fun beforeBoot(model: MachineModel, withMedia: Set<SlotId>): RomCheck

    /**
     * The ROMs [model] needs with media in [withMedia] are there: of its
     * alternatives any one, unless [choice] says which. If not, ROM setup
     * opens with [why] followed by the missing ROMs.
     */
    fun ensure(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?, why: String): Boolean

    /** Media in [slot] makes [model] need firmware of its own. */
    fun needsFirmware(model: MachineModel, slot: SlotId): Boolean
    /** The alternatives [model] can start on. */
    fun choicesFor(model: MachineModel): List<RomChoice>
    /** The one [model] starts on when nothing chose; null when it has none there. */
    fun autoChoice(model: MachineModel): RomChoice?
    /** Opens the ROM screen with [message]. */
    fun showSetup(message: String)
    /** Where the engine reads [model]'s ROMs; null when they're built into the app. */
    fun directoryFor(model: MachineModel): String?
}

/** What a boot may do about ROMs ([BootRoms.beforeBoot]): go ahead or not, and a warning to show after the boot's own messages. */
data class RomCheck(val canBoot: Boolean, val warning: String? = null)
