package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.BootRoms
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomCheck
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId
import kotlinx.coroutines.Job
import java.io.File

/** SYS → ROMS as the screen shows it. */
data class RomUi(
    /** Every ROM's state, as the ROM screen lists them. */
    val statuses: List<RomStatus> = emptyList(),
    val showSetup: Boolean = false,
    /**
     * Reads of the ROM folder under way or waiting their turn: RESCAN, a
     * folder just chosen, a start's check, a GET's file arriving. More than
     * one when RESCAN waits behind a start's check.
     */
    val folderChecks: Int = 0,
    val message: String? = null,
    /** The ROM folder the user chose (a document tree URI), or null. */
    val folder: String? = null,
    /** ROM SETUP can fetch a file that says where it's from ([RomSpec.download]): a build with [RomDownloads]. */
    val canGet: Boolean = false,
    /**
     * The file GET will fetch once the ROM folder is chosen again, which
     * lets the app save in it: the screen asks for the folder. Null when
     * nothing waits.
     */
    val waitingForFolder: String? = null,
    /**
     * The ROMs the [message] says are missing for a start: the screen
     * scrolls to them and pulses them. Empty for any other message.
     */
    val missing: List<String> = emptyList(),
    /** The file GET is fetching, and how far it's come: its row shows a bar. Null when none is. */
    val fetching: RomFetching? = null
) {
    /** The ROM folder is being read ([folderChecks]): ROM SETUP says "Checking your ROM folder…". */
    val checking: Boolean get() = folderChecks > 0

    /** A check or a GET is under way: ROM SETUP's buttons wait, and it can't be closed. */
    val busy: Boolean get() = checking || fetching != null
}

/** A GET under way: [name]'s file ([RomSpec.canonicalName]), [progress] so far. */
data class RomFetching(val name: String, val progress: RomDownloadProgress)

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
     * rewrites ROM files while a boot reads them. Its job ends when the
     * import does, or when it's cancelled, even before its turn: what
     * ROM SETUP says is under way ends with it.
     */
    private val exclusive: (suspend () -> Unit) -> Job,
    /** Fetches what GET asks for; null in a build that can't (no GET). */
    private val downloads: RomDownloads? = null
) : BootRoms {
    private val setup = RomSetup(source)

    init {
        shown.update { it.copy(canGet = downloads != null) }
    }

    /** The ROMs [model] needs with media in [withMedia] that aren't there (see [BootRoms.ensure]). */
    fun missing(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        setup.missingFor(model, withMedia, choice)

    override fun ensure(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?, why: String): Boolean {
        val missing = missing(model, withMedia, choice)
        if (missing.isNotEmpty()) show(RomSetup.missingMessage(why, missing), missing.map { it.spec.canonicalName })
        return missing.isEmpty()
    }

    override fun needsFirmware(model: MachineModel, slot: SlotId): Boolean = slot in catalog.firmwareSlots(model)

    override fun choicesFor(model: MachineModel): List<RomChoice> = catalog.choicesFor(model)

    override fun autoChoice(model: MachineModel): RomChoice? = catalog.autoChoice(model, source.statuses())

    override fun directoryFor(model: MachineModel): String? =
        if (catalog.allBuiltIn(model, catalog.firmwareSlots(model), source.bundled)) null else files.directory

    override fun showSetup(message: String) = show(message)

    /** Opens the ROM screen, with [message] if there's something to say, about the ROMs [missing] if it's what a start lacks. */
    fun show(message: String? = null, missing: List<String> = emptyList()) {
        refresh()
        shown.update { it.copy(showSetup = true, message = message, missing = missing) }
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

    /**
     * ROM SETUP's folder picker chose [folder]: kept, then imported; a GET
     * that waited for it ([RomUi.waitingForFolder]) then goes on.
     */
    fun folderPicked(folder: String) {
        files.keep(folder)
        val waiting = shown.current.waitingForFolder?.let(catalog::find)
        shown.update { it.copy(waitingForFolder = null) }
        importFolder(folder)
        waiting?.let { get(it, folder) }
    }

    /**
     * Shows [name]'s progress on its row: as each whole percent comes in, or
     * each [UNSIZED_STEP] of a file of no known size, not once per piece.
     */
    private fun progressOf(name: String): (RomDownloadProgress) -> Unit {
        var shownStep = -1L
        return { progress ->
            val step = progress.fraction?.let { (it * 100).toLong() } ?: (progress.bytes / UNSIZED_STEP)
            if (step != shownStep) {
                shownStep = step
                shown.update { it.copy(fetching = RomFetching(name, progress)) }
            }
        }
    }

    /** The player didn't choose the folder (CANCEL, or the picker closed): a GET waiting for it doesn't happen. */
    fun folderPickCancelled() {
        shown.update { it.copy(waitingForFolder = null) }
    }

    /**
     * GET: fetches [spec]'s file from its site ([RomSpec.download]) into the
     * ROM folder, then reads the folder again, as though the player had put
     * it there. Without a ROM folder it asks for one; without leave to save
     * in it, it asks for the folder again ([RomUi.waitingForFolder]).
     */
    fun get(spec: RomSpec) = get(spec, shown.current.folder)

    /** GET into [folder], the ROM folder: the one kept, or the one just picked. */
    private fun get(spec: RomSpec, folder: String?) {
        val fetch = checkNotNull(downloads) { "this build can't fetch files" }
        val name = spec.canonicalName
        if (folder == null) {
            shown.update { it.copy(message = "Choose your ROM folder first. $name will be saved there.") }
            return
        }
        if (!files.canSave(folder)) {
            // The screen says why and opens the picker when the player taps for it.
            shown.update { it.copy(waitingForFolder = name, message = null) }
            return
        }
        shown.update { it.copy(fetching = RomFetching(name, RomDownloadProgress(0, null)), message = null) }
        exclusive {
            val outcome = fetchInto(spec, folder, fetch) ?: "$name is in your ROM folder."
            refresh()
            shown.update { it.copy(message = outcome) }
        }.invokeOnCompletion { shown.update { it.copy(fetching = null) } }
    }

    /** Fetches [spec] and saves it in [folder], then reads the folder again; null when it's in, else what went wrong. */
    private suspend fun fetchInto(spec: RomSpec, folder: String, fetch: RomDownloads): String? {
        val download = checkNotNull(spec.download) { "${spec.canonicalName} has nowhere to get it from" }
        val fetched = File(files.directory, ".${spec.canonicalName}.download")
        try {
            return when (val result = fetch.download(download, fetched, progressOf(spec.canonicalName))) {
                is RomDownloadResult.Failed -> "Couldn't get ${spec.canonicalName}. ${result.why}."
                RomDownloadResult.Done -> runCatching {
                    files.save(folder, spec.canonicalName, fetched)
                    checking { files.importFolder(folder) }
                }.exceptionOrNull()?.let { failure ->
                    "Couldn't save ${spec.canonicalName} in your ROM folder. ${failure.message ?: "Choose the folder again in ROMS."}"
                }
            }
        } finally {
            fetched.delete()
        }
    }

    /** Imports the ROMs in [folder] (chosen, or rescanned) and keeps the folder if that worked. */
    fun importFolder(folder: String) {
        // Checking at once, even while a boot holds the machine.
        checkStarts()
        shown.update { it.copy(message = null) }
        exclusive {
            runCatching { files.importFolder(folder) }
                .onSuccess { statuses ->
                    files.folder = folder
                    shown.update { it.copy(
                        folder = folder,
                        statuses = statuses,
                        message = null
                    ) }
                }.onFailure { failure ->
                    refresh()
                    shown.update { it.copy(
                        message = "ROM import failed: ${failure.message}"
                    ) }
                }
        }.invokeOnCompletion { checkEnds() }
    }

    /** Runs [read], a read of the ROM folder, with ROM SETUP saying it's checking until it ends. */
    private suspend fun <T> checking(read: suspend () -> T): T {
        checkStarts()
        try {
            return read()
        } finally {
            checkEnds()
        }
    }

    private fun checkStarts() = shown.update { it.copy(folderChecks = it.folderChecks + 1) }

    private fun checkEnds() = shown.update { it.copy(folderChecks = it.folderChecks - 1) }

    /**
     * Before a boot: reads the user's ROM folder again only when a ROM the
     * start needs is missing, and shows the outcome; whether booting [model]
     * can go ahead (see [RomSetup.beforeBoot]).
     */
    override suspend fun beforeBoot(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?): RomCheck {
        val reimport: (suspend () -> List<RomStatus>)? =
            shown.current.folder?.let { folder -> suspend { checking { files.importFolder(folder) } } }
        val check = setup.beforeBoot(model, withMedia, choice, reimport)
        shown.update { s -> s.copy(
            statuses = check.statuses ?: s.statuses,
            message = when {
                check.showSetup != null -> check.showSetup
                check.clearMessage -> null
                else -> s.message
            },
            showSetup = s.showSetup || check.showSetup != null
        ) }
        return RomCheck(check.canBoot)
    }

    private companion object {
        /** How often the row moves for a file of no known size. */
        const val UNSIZED_STEP = 64L * 1024
    }
}
