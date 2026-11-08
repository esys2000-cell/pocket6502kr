package com.pocket6502.core

import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomStatus

/**
 * SYS → ROMS: the ROM screen (the ROM list, choosing and rescanning the
 * ROM folder) and the ROM side of every boot ([BootRoms]), with the rules
 * in [RomSetup]. What it shows is in [EmulatorUiState] (`romStatuses`,
 * `showRomSetup`, `romSetupBusy`, `romSetupMessage`, `romFolder`).
 */
class RomScreen(
    private val ui: UiFeedback,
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
        ui.update { it.copy(showRomSetup = true, romSetupMessage = message) }
    }

    fun dismiss() {
        ui.update { it.copy(showRomSetup = false) }
    }

    fun refresh() {
        ui.update { it.copy(romStatuses = source.statuses()) }
    }

    /** At app start: opens the ROM screen if [model] can't boot without ROMs set up. */
    fun showIfMissing(model: MachineModel) {
        if (missing(model, withMedia = emptySet()).isEmpty()) return
        ui.update { it.copy(
            romSetupMessage = "ROM setup is required before this model can boot.",
            showRomSetup = true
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
        ui.update { it.copy(romSetupBusy = true, romSetupMessage = null) }
        exclusive {
            runCatching { files.importFolder(folder) }
                .onSuccess { statuses ->
                    files.folder = folder
                    ui.update { it.copy(
                        romFolder = folder,
                        romStatuses = statuses,
                        romSetupMessage = null,
                        romSetupBusy = false
                    ) }
                }.onFailure { failure ->
                    refresh()
                    ui.update { it.copy(
                        romSetupMessage = "ROM import failed: ${failure.message}",
                        romSetupBusy = false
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
            ui.current.romFolder?.let { folder -> suspend { files.importFolder(folder) } }
        val rescanning = reimport != null && !catalog.allBuiltIn(model, withMedia, source.bundled)
        if (rescanning) ui.update { it.copy(romSetupBusy = true) }
        val check = setup.beforeBoot(model, withMedia, reimport)
        ui.update { s -> s.copy(
            romStatuses = check.statuses ?: s.romStatuses,
            romSetupMessage = when {
                check.showSetup != null -> check.showSetup
                check.clearMessage -> null
                else -> s.romSetupMessage
            },
            showRomSetup = s.showRomSetup || check.showSetup != null,
            romSetupBusy = if (rescanning) false else s.romSetupBusy
        ) }
        return RomCheck(check.canBoot, check.warning)
    }
}
