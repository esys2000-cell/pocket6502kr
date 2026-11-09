package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId

/** Where ROMs come from: [RomRepository][com.rainbowdev.pocket.roms.RomRepository] in the app; a fake in tests. */
interface RomSource {
    /** A bundled build: the ROMs marked [RomSpec.bundled][com.rainbowdev.pocket.roms.RomSpec.bundled] are built in. */
    val bundled: Boolean
    /**
     * The ROMs [model] needs with media in [withMedia] that aren't there;
     * [choice]: the one of its alternatives this start needs.
     */
    fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus>
    fun statuses(): List<RomStatus>
}

/**
 * What a boot does about ROMs: re-imports from the user's ROM folder, and
 * decides whether the boot can go ahead. If the folder can't be read, the
 * ROMs imported earlier are used when they're enough.
 */
class RomSetup(private val source: RomSource, private val catalog: RomCatalog) {

    /**
     * Before a boot. [canBoot]: go ahead. [warning]: show it after the boot's
     * own messages (anything sooner is replaced). [statuses]: the ROM list to
     * show now. [clearMessage]: the ROM screen's message is out of date.
     * [showSetup]: open the ROM screen with this message.
     */
    data class BootCheck(
        val canBoot: Boolean,
        val warning: String? = null,
        val statuses: List<RomStatus>? = null,
        val clearMessage: Boolean = false,
        val showSetup: String? = null
    )

    fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        source.missingFor(model, withMedia, choice).filterNot { source.bundled && it.spec.bundled }

    /**
     * [reimport] reads the user's ROM folder again (null when no folder was
     * chosen); it throws when the folder can't be read.
     */
    suspend fun beforeBoot(model: MachineModel, withMedia: Set<SlotId>, reimport: (suspend () -> List<RomStatus>)?): BootCheck {
        if (catalog.allBuiltIn(model, withMedia, source.bundled)) return BootCheck(canBoot = true)
        if (reimport == null) return BootCheck(canBoot = true, statuses = source.statuses())
        val result = runCatching { reimport() }
        result.onSuccess { imported -> return BootCheck(canBoot = true, statuses = imported, clearMessage = true) }
        val failure = result.exceptionOrNull()
        val statuses = source.statuses()
        if (missingFor(model, withMedia).isEmpty()) {
            val why = if (failure is RomFolderEmptyException) "has no ROM files in it" else "can't be opened"
            return BootCheck(
                canBoot = true,
                statuses = statuses,
                warning = "Your ROM folder $why. The emulator is using the ROMs " +
                    "copied earlier. To fix this, choose the folder again in SYS → ROMS."
            )
        }
        return BootCheck(
            canBoot = false,
            statuses = statuses,
            showSetup = "Could not rescan the ROM folder: ${failure?.message ?: "unknown error"}"
        )
    }

    companion object {
        /** "Missing required ROMs: a, b" for the ROM screen. */
        fun missingMessage(prefix: String, missing: List<RomStatus>): String =
            prefix + missing.joinToString { it.spec.canonicalName }
    }
}
