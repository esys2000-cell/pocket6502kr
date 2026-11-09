package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.BootRoms
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomCheck
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId

/** SYS → ROMS as the screen shows it. */
data class RomUi(
    /** Every ROM's state, as the ROM screen lists them. */
    val statuses: List<RomStatus> = emptyList(),
    val showSetup: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    /** The ROM folder the user chose (a document tree URI), or null. */
    val folder: String? = null
)

/**
 * SYS → ROMS: the ROM screen (the ROM list, choosing and rescanning the
 * ROM folder) and the ROM side of every boot ([BootRoms]), with the rules
 * in [RomSetup]. What it shows is [shown].
 */
class RomScreen(
    private val shown: ScreenPart<RomUi>,
    private val source: RomSource,
    private val files: RomFiles,
    private val catalog: RomCatalog,
    /**
     * Runs a ROM import in [MachineController.exclusive], so it never
     * rewrites ROM files while a boot reads them.
     */
    private val exclusive: (suspend () -> Unit) -> Unit
) : BootRoms {
    private val setup = RomSetup(source, catalog)

    /** The ROMs [model] needs with media in [withMedia] that aren't there (see [BootRoms.ensure]). */
    fun missing(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        setup.missingFor(model, withMedia, choice)

    override fun ensure(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?, why: String): Boolean {
        val missing = missing(model, withMedia, choice)
        if (missing.isNotEmpty()) show(RomSetup.missingMessage(why, missing))
        return missing.isEmpty()
    }

    override fun needsFirmware(model: MachineModel, slot: SlotId): Boolean = slot in catalog.firmwareSlots(model)

    override fun choicesFor(model: MachineModel): List<RomChoice> = catalog.choicesFor(model)

    override fun autoChoice(model: MachineModel): RomChoice? = catalog.autoChoice(model, source.statuses())

    override fun directoryFor(model: MachineModel): String? =
        if (catalog.allBuiltIn(model, catalog.firmwareSlots(model), source.bundled)) null else files.directory

    override fun showSetup(message: String) = show(message)

    /** Opens the ROM screen, with [message] if there's something to say. */
    fun show(message: String? = null) {
        refresh()
        shown.update { it.copy(showSetup = true, message = message) }
    }

    fun dismiss() {
        shown.update { it.copy(showSetup = false) }
    }

    fun refresh() {
        shown.update { it.copy(statuses = source.statuses()) }
    }

    /** At app start: opens the ROM screen if [model] can't boot without ROMs set up. */
    fun showIfMissing(model: MachineModel) {
        if (missing(model, withMedia = emptySet()).isEmpty()) return
        shown.update { it.copy(
            message = "ROM setup is required before this model can boot.",
            showSetup = true
        ) }
    }

    /** ROM SETUP's folder picker chose [folder]: kept readable, then imported. */
    fun folderPicked(folder: String) {
        files.keepReadable(folder)
        importFolder(folder)
    }

    /** Imports the ROMs in [folder] (chosen, or rescanned) and keeps the folder if that worked. */
    fun importFolder(folder: String) {
        // Busy at once, even while a boot holds the machine.
        shown.update { it.copy(busy = true, message = null) }
        exclusive {
            runCatching { files.importFolder(folder) }
                .onSuccess { statuses ->
                    files.folder = folder
                    shown.update { it.copy(
                        folder = folder,
                        statuses = statuses,
                        message = null,
                        busy = false
                    ) }
                }.onFailure { failure ->
                    refresh()
                    shown.update { it.copy(
                        message = "ROM import failed: ${failure.message}",
                        busy = false
                    ) }
                }
        }
    }

    /**
     * Re-imports the ROMs from the user's ROM folder before a boot and shows
     * the outcome; whether booting [model] can go ahead (see [RomSetup.beforeBoot]).
     */
    override suspend fun beforeBoot(model: MachineModel, withMedia: Set<SlotId>): RomCheck {
        val reimport: (suspend () -> List<RomStatus>)? =
            shown.current.folder?.let { folder -> suspend { files.importFolder(folder) } }
        val rescanning = reimport != null && !catalog.allBuiltIn(model, withMedia, source.bundled)
        if (rescanning) shown.update { it.copy(busy = true) }
        val check = setup.beforeBoot(model, withMedia, reimport)
        shown.update { s -> s.copy(
            statuses = check.statuses ?: s.statuses,
            message = when {
                check.showSetup != null -> check.showSetup
                check.clearMessage -> null
                else -> s.message
            },
            showSetup = s.showSetup || check.showSetup != null,
            busy = if (rescanning) false else s.busy
        ) }
        return RomCheck(check.canBoot, check.warning)
    }
}
