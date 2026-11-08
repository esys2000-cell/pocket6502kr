package com.pocket6502.core

import com.pocket6502.roms.RomChoice
import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomFolderEmptyException
import com.pocket6502.roms.RomStatus

/** The slots as [RomCatalog] names them: by number. */
internal fun Set<SlotId>.numbers(): Set<Int> = mapTo(HashSet()) { it.number }

/** Where ROMs come from: [RomRepository][com.pocket6502.roms.RomRepository] in the app; a fake in tests. */
interface RomSource {
    /** A bundled build: the ROMs marked [RomSpec.bundled][com.pocket6502.roms.RomSpec.bundled] are built in. */
    val bundled: Boolean
    /**
     * The ROMs [modelId] needs with media in [withMedia] that aren't there;
     * [choice]: the one of its alternatives this start needs.
     */
    fun missingFor(modelId: Int, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus>
    fun statuses(): List<RomStatus>
}

/** The ROM side of a boot ([RomSetup] and the ROM screen in the app; a fake in tests). */
interface BootRoms {
    /**
     * Re-imports the ROMs from the user's ROM folder and shows the outcome;
     * whether booting [modelId] with media in [withMedia] can go ahead (see [RomSetup.beforeBoot]).
     */
    suspend fun beforeBoot(modelId: Int, withMedia: Set<SlotId>): RomSetup.BootCheck
    /**
     * The ROMs [modelId] needs with media in [withMedia] that aren't there.
     * Of its alternatives any one will do, unless [choice] says which one
     * this start needs.
     */
    fun missing(modelId: Int, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus>
    /** Media in [slot] makes [modelId] need firmware of its own ([RomCatalog.firmwareSlots]). */
    fun needsFirmware(modelId: Int, slot: SlotId): Boolean
    /** The alternatives [modelId] can start on ([RomCatalog.choicesFor]). */
    fun choicesFor(modelId: Int): List<RomChoice>
    /** The one [modelId] starts on when nothing chose ([RomCatalog.autoChoice]); null when it has none there. */
    fun autoChoice(modelId: Int): RomChoice?
    /** Opens the ROM screen with [message]. */
    fun showSetup(message: String)
    /** Where the engine reads [modelId]'s ROMs; null when they're built into the app. */
    fun directoryFor(modelId: Int): String?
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

    fun missingFor(modelId: Int, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        source.missingFor(modelId, withMedia, choice).filterNot { source.bundled && it.spec.bundled }

    /**
     * [reimport] reads the user's ROM folder again (null when no folder was
     * chosen); it throws when the folder can't be read.
     */
    suspend fun beforeBoot(modelId: Int, withMedia: Set<SlotId>, reimport: (suspend () -> List<RomStatus>)?): BootCheck {
        if (catalog.allBuiltIn(modelId, withMedia.numbers(), source.bundled)) return BootCheck(canBoot = true)
        if (reimport == null) return BootCheck(canBoot = true, statuses = source.statuses())
        val result = runCatching { reimport() }
        result.onSuccess { imported -> return BootCheck(canBoot = true, statuses = imported, clearMessage = true) }
        val failure = result.exceptionOrNull()
        val statuses = source.statuses()
        if (missingFor(modelId, withMedia).isEmpty()) {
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
