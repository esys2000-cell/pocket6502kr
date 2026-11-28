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
 * What a boot does about ROMs: uses the ROMs copied from the user's ROM
 * folder when they're enough, reads the folder again when one is missing,
 * and decides whether the boot can go ahead.
 */
class RomSetup(private val source: RomSource) {

    /**
     * Before a boot. [canBoot]: go ahead. [statuses]: the ROM list to
     * show now. [clearMessage]: the ROM screen's message is out of date.
     * [showSetup]: open the ROM screen with this message.
     */
    data class BootCheck(
        val canBoot: Boolean,
        val statuses: List<RomStatus>? = null,
        val clearMessage: Boolean = false,
        val showSetup: String? = null
    )

    fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        source.missingFor(model, withMedia, choice).filterNot { source.bundled && it.spec.bundled }

    /**
     * Before a start of [model] with media in [withMedia] ([choice]: the
     * alternative it needs; null: any): with the ROMs it needs copied, it goes
     * ahead without reading the folder. With one missing, [reimport] reads
     * the user's ROM folder again (null when no folder was chosen; it throws
     * when the folder can't be read), in case it's there now; what's still
     * missing after is the start's to say ([BootRoms.ensure]).
     */
    suspend fun beforeBoot(
        model: MachineModel,
        withMedia: Set<SlotId>,
        choice: RomChoice?,
        reimport: (suspend () -> List<RomStatus>)?
    ): BootCheck {
        if (missingFor(model, withMedia, choice).isEmpty()) return BootCheck(canBoot = true)
        if (reimport == null) return BootCheck(canBoot = true, statuses = source.statuses())
        return runCatching { reimport() }.fold(
            onSuccess = { imported -> BootCheck(canBoot = true, statuses = imported, clearMessage = true) },
            onFailure = { failure ->
                BootCheck(
                    canBoot = false,
                    statuses = source.statuses(),
                    showSetup = "Could not rescan the ROM folder: ${failure.message ?: "unknown error"}"
                )
            }
        )
    }

    companion object {
        /** "Missing required ROMs: a, b" for the ROM screen. */
        fun missingMessage(prefix: String, missing: List<RomStatus>): String =
            prefix + missing.joinToString { it.spec.canonicalName }
    }
}
