package com.pocket6502.core

import com.pocket6502.roms.IigsRom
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
    /**
     * Runs a ROM import in [MachineController.exclusive], so it never
     * rewrites ROM files while a boot reads them.
     */
    private val exclusive: (suspend () -> Unit) -> Unit
) : BootRoms {
    private val setup = RomSetup(source)

    override fun missing(modelId: Int, hardDisk: Boolean, iigsRom: IigsRom?): List<RomStatus> =
        setup.missingFor(modelId, hardDisk, iigsRom)

    override fun iigsRoms(): Set<IigsRom> = IigsRom.availableIn(source.statuses())

    override fun directoryFor(modelId: Int): String? =
        if (RomCatalog.allBuiltIn(modelId, hardDisk = true, source.bundled)) null else files.directory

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

    /** At app start: opens the ROM screen if [modelId] can't boot without ROMs set up. */
    fun showIfMissing(modelId: Int) {
        if (missing(modelId, hardDisk = false).isEmpty()) return
        ui.update { it.copy(
            romSetupMessage = "ROM setup is required before this model can boot.",
            showRomSetup = true
        ) }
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
     * the outcome; whether booting [modelId] can go ahead (see [RomSetup.beforeBoot]).
     */
    override suspend fun beforeBoot(modelId: Int, hardDisk: Boolean): RomSetup.BootCheck {
        val reimport: (suspend () -> List<RomStatus>)? =
            ui.current.romFolder?.let { folder -> suspend { files.importFolder(folder) } }
        val rescanning = reimport != null && !RomCatalog.allBuiltIn(modelId, hardDisk, source.bundled)
        if (rescanning) ui.update { it.copy(romSetupBusy = true) }
        val check = setup.beforeBoot(modelId, hardDisk, reimport)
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
        return check
    }

    companion object {
        /**
         * What the ROM screen lists of [statuses] (every ROM): a ROM made for
         * particular models only while one of them is on offer
         * ([AppleModel.offered]), so the IIgs ROMs stay off it while the IIgs is.
         */
        fun listed(statuses: List<RomStatus>): List<RomStatus> = statuses.filter { status ->
            val models = status.spec.models
            models.isEmpty() || models.any { AppleModel.fromNativeId(it)?.offered == true }
        }
    }
}
